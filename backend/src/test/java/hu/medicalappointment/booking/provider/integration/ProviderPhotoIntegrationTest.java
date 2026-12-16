package hu.medicalappointment.booking.provider.integration;

import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

import static hu.medicalappointment.booking.identity.domain.User.Role.PROVIDER;
import static hu.medicalappointment.booking.support.AuthenticatedTestUser.versionedUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class ProviderPhotoIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @TempDir static Path uploads;
 @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
  registry.add("booking.uploads.dir", () -> uploads.toString());
 }
 static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0};
 static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};
 static final byte[] WEBP = {'R', 'I', 'F', 'F', 0x24, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};

 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate jdbc;
 @MockitoBean OutboxPublisher outbox;
 UUID owner, profile;
 String email;

 @BeforeEach
 void provider() {
  owner = UUID.randomUUID();
  profile = UUID.randomUUID();
  email = owner + "@example.test";
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, email);
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status,display_name,address) VALUES (?,?,'DRAFT','Fotós rendelő','Budapest')", profile, owner);
 }

 void upload(byte[] content, String filename, String declaredType, String caption, String expectedFlash) throws Exception {
  mvc.perform(multipart("/provider/photos").file(new MockMultipartFile("file", filename, declaredType, content))
          .param("caption", caption).with(versionedUser(email, PROVIDER)).with(csrf()))
      .andExpect(status().is3xxRedirection())
      .andExpect(flash().attribute(expectedFlash.startsWith("!") ? "errorMessage" : "successMessage",
          containsString(expectedFlash.replaceFirst("^!", ""))));
 }

 UUID photo(String caption) {
  return jdbc.queryForObject("SELECT id FROM provider_photo WHERE provider_profile_id=? AND caption=?", UUID.class, profile, caption);
 }

 @Test
 void providerUploadsOrdersAndDeletesPhotosThatAreServedOnlyWhenPublished() throws Exception {
  upload(JPEG, "varo.jpg", "image/jpeg", "Váróterem <b>", "sikerült");
  upload(PNG, "../../etc/passwd", "text/plain", "Rendelő", "sikerült");
  upload(WEBP, "x.webp", "image/webp", "Bejárat", "sikerült");
  assertThat(jdbc.queryForList("SELECT content_type FROM provider_photo WHERE provider_profile_id=? ORDER BY sort_order", String.class, profile))
      .containsExactly("image/jpeg", "image/png", "image/webp");
  UUID first = photo("Váróterem <b>"), second = photo("Rendelő");
  assertThat(Files.list(uploads.resolve(profile.toString())).map(p -> p.getFileName().toString()))
      .contains(first + ".jpg", second + ".png");

  // Nem közzétett profil: nyilvánosan nem érhető el, a tulajdonos látja.
  mvc.perform(get("/providers/{p}/photos/{id}", profile, first)).andExpect(status().isNotFound());
  mvc.perform(get("/provider/photos/{id}/image", first).with(versionedUser(email, PROVIDER)))
      .andExpect(status().isOk()).andExpect(header().string("Content-Type", "image/jpeg"));

  jdbc.update("UPDATE provider_profile SET status='PUBLISHED' WHERE id=?", profile);
  var served = mvc.perform(get("/providers/{p}/photos/{id}", profile, first))
      .andExpect(status().isOk()).andExpect(header().string("Content-Type", "image/jpeg"))
      .andExpect(header().string("X-Content-Type-Options", "nosniff")).andReturn();
  assertThat(Arrays.equals(served.getResponse().getContentAsByteArray(), JPEG)).isTrue();
  mvc.perform(get("/providers/{p}", profile))
      .andExpect(content().string(containsString("/providers/" + profile + "/photos/" + first)))
      .andExpect(content().string(containsString("Váróterem &lt;b&gt;")));

  mvc.perform(post("/provider/photos/{id}/move", second).param("direction", "up").with(versionedUser(email, PROVIDER)).with(csrf()))
      .andExpect(status().is3xxRedirection());
  assertThat(jdbc.queryForList("SELECT caption FROM provider_photo WHERE provider_profile_id=? ORDER BY sort_order", String.class, profile))
      .containsExactly("Rendelő", "Váróterem <b>", "Bejárat");

  mvc.perform(post("/provider/photos/{id}/delete", first).with(versionedUser(email, PROVIDER)).with(csrf()))
      .andExpect(status().is3xxRedirection());
  assertThat(jdbc.queryForObject("SELECT count(*) FROM provider_photo WHERE id=?", Integer.class, first)).isZero();
  assertThat(Files.exists(uploads.resolve(profile.toString()).resolve(first + ".jpg"))).isFalse();
 }

 @Test
 void invalidContentLimitsAndForeignPhotosAreRejected() throws Exception {
  upload("<svg onload=alert(1)>".getBytes(), "kep.jpg", "image/jpeg", "Hamis", "!Csak JPEG, PNG vagy WebP");
  upload(new byte[0], "ures.jpg", "image/jpeg", "Üres", "!Válasszon ki");
  assertThat(jdbc.queryForObject("SELECT count(*) FROM provider_photo WHERE provider_profile_id=?", Integer.class, profile)).isZero();

  for (int i = 0; i < 10; i++) upload(JPEG, "k.jpg", "image/jpeg", "Kép " + i, "sikerült");
  upload(JPEG, "k.jpg", "image/jpeg", "Tizenegyedik", "!legfeljebb 10 kép");

  byte[] large = new byte[6 * 1024 * 1024];
  System.arraycopy(JPEG, 0, large, 0, JPEG.length);
  upload(large, "nagy.jpg", "image/jpeg", "Nagy", "!legfeljebb 5 MB");

  UUID otherOwner = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", otherOwner, otherOwner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'DRAFT')", UUID.randomUUID(), otherOwner);
  UUID mine = photo("Kép 0");
  mvc.perform(post("/provider/photos/{id}/delete", mine).with(versionedUser(otherOwner + "@example.test", PROVIDER)).with(csrf()))
      .andExpect(status().isNotFound());
  mvc.perform(get("/provider/photos/{id}/image", mine).with(versionedUser(otherOwner + "@example.test", PROVIDER)))
      .andExpect(status().isNotFound());
  assertThat(jdbc.queryForObject("SELECT count(*) FROM provider_photo WHERE id=?", Integer.class, mine)).isEqualTo(1);
 }
}
