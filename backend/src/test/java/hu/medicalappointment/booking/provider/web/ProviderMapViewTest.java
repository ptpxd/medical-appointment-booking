package hu.medicalappointment.booking.provider.web;

import hu.medicalappointment.booking.identity.infrastructure.SecurityConfiguration;
import hu.medicalappointment.booking.provider.domain.ProviderProfile;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProviderMapViewController.class)
@Import(SecurityConfiguration.class)
class ProviderMapViewTest {
 @Autowired MockMvc mvc;
 @MockitoBean ProviderProfileJpaRepository profiles;

 @Test
 void mapEscapesUserProvidedAddressAndProvidesVisibleErrorTarget() throws Exception {
  UUID id = UUID.randomUUID();
  var profile = new ProviderProfile(id, UUID.randomUUID());
  profile.update("Test", null, null, "<img src=x onerror=alert(1)>", 47.5, 19.0, "Europe/Budapest");
  profile.publish();
  when(profiles.findById(id)).thenReturn(Optional.of(profile));

  mvc.perform(get("/providers/{id}/map", id))
      .andExpect(status().isOk())
      .andExpect(content().string(containsString("&lt;img src=x onerror=alert(1)&gt;")))
      .andExpect(content().string(not(containsString("<img src=x onerror=alert(1)>"))))
      .andExpect(content().string(containsString("id=\"provider-map-error\"")));
 }

 @Test
 void mapTellsWhetherTheLocationIsPinnedOrOnlyTheSettlement() throws Exception {
  UUID id = UUID.randomUUID();
  var profile = new ProviderProfile(id, UUID.randomUUID());
  profile.locate(7, "Kossuth utca 49.", "4024 Debrecen, Kossuth utca 49.", 47.5333, 21.6333);
  profile.publish();
  when(profiles.findById(id)).thenReturn(Optional.of(profile));
  mvc.perform(get("/providers/{id}/map", id))
      .andExpect(content().string(containsString("data-precise=\"false\"")))
      .andExpect(content().string(containsString("pontos helye nincs megjelölve")));

  profile.pinpoint(47.5289, 21.6254);
  mvc.perform(get("/providers/{id}/map", id))
      .andExpect(content().string(containsString("data-precise=\"true\"")))
      .andExpect(content().string(not(containsString("pontos helye nincs megjelölve"))));
 }
}
