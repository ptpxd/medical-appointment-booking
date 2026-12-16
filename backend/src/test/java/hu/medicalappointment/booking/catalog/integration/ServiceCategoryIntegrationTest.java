package hu.medicalappointment.booking.catalog.integration;

import hu.medicalappointment.booking.catalog.application.ManageServiceCatalog;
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
 @Autowired JdbcTemplate jdbc;
 @MockitoBean OutboxPublisher outbox;

 @Test
 void explicitCategoryCanBeSharedWithoutMergingUnrelatedServices() {
  UUID owner = UUID.randomUUID(), profile = UUID.randomUUID();
  jdbc.update("INSERT INTO app_user(id,email,password_hash,role,status) VALUES (?,?,'hash','PROVIDER','ACTIVE')", owner, owner + "@example.test");
  jdbc.update("INSERT INTO provider_profile(id,owner_user_id,status) VALUES (?,?,'DRAFT')", profile, owner);
  var first = catalog.create(owner, profile, "Vizsgálat", null, 30);
  var separate = catalog.create(owner, profile, "Vizsgálat", null, 30);
  var shared = catalog.create(owner, profile, "Kontroll", null, 30, first.getCategoryId());
  assertThat(first.getCategoryId()).isNotNull().isNotEqualTo(separate.getCategoryId()).isEqualTo(shared.getCategoryId());
  assertThatThrownBy(() -> catalog.create(owner, profile, "Hibás", null, 30, UUID.randomUUID()))
      .isInstanceOf(IllegalArgumentException.class);
  assertThatThrownBy(() -> catalog.create(UUID.randomUUID(), profile, "Idegen", null, 30, first.getCategoryId()))
      .isInstanceOf(SecurityException.class);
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
