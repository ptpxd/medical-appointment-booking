package hu.medicalappointment.booking.catalog.integration;

import hu.medicalappointment.booking.catalog.application.ManageServiceCatalog;
import hu.medicalappointment.booking.catalog.domain.ServiceCategory;
import hu.medicalappointment.booking.catalog.domain.ServiceOffering;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceCategoryJpaRepository;
import hu.medicalappointment.booking.common.infrastructure.OutboxPublisher;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "spring.rabbitmq.dynamic=false")
@Testcontainers(disabledWithoutDocker = true)
class ServiceCategoryIntegrationTest {
 @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
 @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry) {
  registry.add("spring.datasource.url", postgres::getJdbcUrl);
  registry.add("spring.datasource.username", postgres::getUsername);
  registry.add("spring.datasource.password", postgres::getPassword);
 }
 @Autowired ManageServiceCatalog catalog;
 @Autowired ServiceCategoryJpaRepository categories;
 @Autowired JdbcTemplate jdbc;
 @MockitoBean OutboxPublisher outbox;

 @Test
 void newServicesRequireAPredefinedCategoryAndShareIt() {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'DRAFT')", profile, owner);
  var predefined = categories.findByPredefinedTrueOrderByNameAsc();
  assertThat(predefined).extracting(ServiceCategory::getName).contains("Fogászat", "Háziorvosi rendelés");
  UUID dentistry = predefined.stream().filter(c -> c.getName().equals("Fogászat")).findFirst().orElseThrow().getId();
  var first = catalog.create(owner, profile, "Fogkőeltávolítás", null, 30, dentistry);
  var second = catalog.create(owner, profile, "Tömés", null, 45, dentistry);
  assertThat(first.getCategoryId()).isEqualTo(dentistry).isEqualTo(second.getCategoryId());
  long before = categories.count();
  assertThatThrownBy(() -> catalog.create(owner, profile, "Kategória nélkül", null, 30, null))
      .isInstanceOf(IllegalArgumentException.class);
  assertThatThrownBy(() -> catalog.create(owner, profile, "Hibás", null, 30, UUID.randomUUID()))
      .isInstanceOf(IllegalArgumentException.class);
  UUID legacy = UUID.randomUUID();
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?, 'Régi önálló kategória')", legacy);
  assertThatThrownBy(() -> catalog.create(owner, profile, "Régi", null, 30, legacy))
      .isInstanceOf(IllegalArgumentException.class);
  assertThat(categories.count()).isEqualTo(before + 1);
  assertThatThrownBy(() -> catalog.create(UUID.randomUUID(), profile, "Idegen", null, 30, dentistry))
      .isInstanceOf(SecurityException.class);
 }

 @Test
 void existingServiceMayKeepItsLegacyCategory() {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID(), legacy = UUID.randomUUID(), service = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'DRAFT')", profile, owner);
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?, 'Régi')", legacy);
  jdbc.update("INSERT INTO service_offering(id,provider_profile_id,name,duration_minutes,status,category_id) VALUES (?,?,'Régi',30,'ACTIVE',?)",
      service, profile, legacy);
  catalog.update(owner, profile, service, "Régi, átnevezve", null, 30, legacy, ServiceOffering.Status.ACTIVE);
  UUID otherLegacy = UUID.randomUUID();
  jdbc.update("INSERT INTO service_category(id,name) VALUES (?, 'Másik régi')", otherLegacy);
  assertThatThrownBy(() -> catalog.update(owner, profile, service, "Régi", null, 30, otherLegacy, ServiceOffering.Status.ACTIVE))
      .isInstanceOf(IllegalArgumentException.class);
 }

 @Test
 void migrationKeepsIdenticalLegacyNamesInSeparateCategories() {
  String schema = "category_migration_test";
  jdbc.execute("CREATE SCHEMA " + schema);
  try {
   Flyway oldVersion = Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
       .schemas(schema).defaultSchema(schema).target("7").load();
   oldVersion.migrate();
   UUID owner = UUID.randomUUID(), profile = UUID.randomUUID();
   jdbc.update("INSERT INTO " + schema + ".app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')",
       owner, owner + "@example.test");
   jdbc.update("INSERT INTO " + schema + ".provider_profile(id,owner_user_id,status) VALUES (?,?,'DRAFT')", profile, owner);
   jdbc.update("INSERT INTO " + schema + ".service_offering(id,provider_profile_id,name,duration_minutes,status) VALUES "
       + "(?,?,'Vizsgálat',30,'ACTIVE'),(?,?,'Vizsgálat',30,'ACTIVE')", UUID.randomUUID(), profile, UUID.randomUUID(), profile);
   Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
       .schemas(schema).defaultSchema(schema).load().migrate();
   assertThat(jdbc.queryForObject("SELECT count(DISTINCT category_id) FROM " + schema + ".service_offering", Integer.class)).isEqualTo(2);
   assertThat(jdbc.queryForObject("SELECT count(*) FROM " + schema + ".service_offering WHERE category_id IS NULL", Integer.class)).isZero();
  } finally {
   jdbc.execute("DROP SCHEMA " + schema + " CASCADE");
  }
 }
}
