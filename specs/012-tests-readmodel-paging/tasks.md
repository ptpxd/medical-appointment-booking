# Tasks: Valódi tesztek, ajánlási olvasómodell, lapozott foglaláslista

**Input**: `specs/012-tests-readmodel-paging/` (spec, plan, research, data-model, contracts)
**Tests**: a spec maga kéri (US4, SC-004) – minden történethez tartozik teszt.

## Phase 1: Setup

- [X] T001 Tesztkonfiguráció: `backend/src/test/resources/config/application.yml` – `booking.recommendations.events-enabled: false`, `booking.recommendations.initial-delay-ms`/`rebuild-delay-ms`: 3600000; a `dev` profilos tesztekben (`DevelopmentLoginIntegrationTest`, `DevelopmentSecurityConfigurationTest`) is `events-enabled=false`
- [X] T002 Konfiguráció: `backend/src/main/resources/application.yml` – `booking.recommendations.projection-enabled` helyett `events-enabled: ${BOOKING_RECOMMENDATION_EVENTS_ENABLED:true}`, `rebuild-delay-ms: ${BOOKING_RECOMMENDATION_REBUILD_DELAY_MS:30000}`; a `NotificationDeliveryIntegrationTest` tulajdonságnevének frissítése

## Phase 2: Foundational

- [X] T003 Migráció `backend/src/main/resources/db/migration/V19__recommendation_projection_cascade.sql`: árva vetületsorok törlése; `recommendation_slot` FK-k újra `ON DELETE CASCADE`-del; `recommendation_projection.provider_profile_id` FK `ON DELETE CASCADE`; index `recommendation_slot(service_id, starts_at)`
- [X] T004 [P] `location/domain/GeoDistance.java` (haversine, R = 6371 km, dokumentálva); `AppointmentRanker.distanceKm` delegál; a `ProviderPortalViewController` közvetlenül a `GeoDistance`-t használja
- [X] T005 [P] `common/application/ProviderOfferChanged.java` rekord (providerProfileId), magyar Javadoc

## Phase 3: US2 – Determinisztikus rangsor (P1)

- [X] T006 [US2] `recommendation/domain/AppointmentRanker.java` olvasható formára: `Candidate` rekord változatlan alakkal, `ORDER` komparátor (távolság ↑, kezdés ↑, slotId ↑), `rank(candidates, lat, lon)`
- [X] T007 [US2] `AppointmentRankerTest`: közelebbi előbb; azonos távolságnál korábbi előbb; teljes holtverseny slotId szerint, a bemeneti sorrendtől függetlenül; üres lista; Budapest–Debrecen ≈ 194,3 km és Budapest–Szeged ≈ 161,8 km (±1 km); szimmetria; nulla távolság

## Phase 4: US1 – Ajánlás az olvasómodellből (P1)

- [X] T008 [US1] `recommendation/application/RecommendationProjection.java`: `refresh(providerId)`, `rebuild()` (a régi kezelő SQL-je, tanácsadó zárral), `candidateSlotIds(serviceIds, lower, upper)`; a `RecommendationEventHandler` ezt hívja (idempotencia marad)
- [X] T009 [US1] `RecommendAppointmentsService`: jelöltek a vetületből, élő ellenőrzés egy lekérdezéssel (OPEN, jövőbeli, PUBLISHED, ACTIVE, koordinátával, élő koordinátával), sugárszűrés, rangsor `AppointmentRanker`-rel; új `recommend(Collection<UUID> serviceIds, …)` a több szolgáltatásos kereséshez; a meglévő paraméterellenőrzés marad
- [X] T010 [US1] `NearbyRecommendations`: egyetlen `recommend(serviceIds…)` hívás, a profilok egy `findAllById`-val, a sorrend a rangsorolótól (nincs külön rendezés)
- [X] T011 [US1] Infrastruktúra: `RecommendationProjectionScheduler` (mindig fut, `rebuild-delay-ms`), `RecommendationEventListener` csak RabbitMQ-fogyasztó (`events-enabled`), `ProviderOfferChangedListener` (AFTER_COMMIT + REQUIRES_NEW, hiba naplózva); a halott `RecommendationProjectionEntity`/`Repository` törlése
- [X] T012 [US1] Események közzététele: `ManageAvailabilityService.create/reschedule/close`, `ManageServiceCatalog.create/update`, `ManageProviderProfileService.save/publish/suspend`
- [X] T013 [US1] `AmqpConfiguration` (H1): `booking.events` sor+kötés csak `events-enabled=true`, `booking.notifications` sor+kötések csak `notifications.enabled=true` esetén
- [X] T014 [US1] Meglévő tesztek igazítása a vetülethez: `RecommendAppointmentsIntegrationTest`, `PatientAppApiIntegrationTest`, `ProviderAvailabilityIntegrationTest`, `BrowserJourneyCheck`, `SearchPerformanceCheck` (JDBC-beszúrás után `rebuild()`)
- [X] T015 [US1] Új esetek a `RecommendAppointmentsIntegrationTest`-ben: a vetületben még szabad, de élőben foglalt/lezárt időpont nem jelenik meg; szolgáltatói időpont-létrehozás után azonnal ajánlható (rebuild nélkül); lezárás után azonnal eltűnik; profil törlése nem akad el a vetületen (kaszkád)

## Phase 5: US3 – Lapozott szolgáltatói foglaláslista (P2)

- [X] T016 [US3] `BookingJpaRepository`: `Page<Booking> findByProviderProfileIdInAndStartsAtGreaterThanEqual(…, Pageable)`, `…StartsAtLessThan(…, Pageable)`, és időszakos lista `findByProviderProfileIdInAndStartsAtGreaterThanEqualAndEndsAtLessThanEqualOrderByStartsAtAsc`
- [X] T017 [US3] `ProviderPortalViewController.providerBookings`: `view`, `page` paraméter, 20/oldal, szolgáltatások egy lekérdezéssel; modell: `bookings`, `view`, `page`, `hasNext`, `hasPrevious`
- [X] T018 [US3] `templates/provider/bookings.html`: „Közelgő” / „Korábbi foglalások” váltó, „Előző oldal” / „Következő oldal”, üres oldal szövege és visszahivatkozás
- [X] T019 [US3] `ProviderBookingController.mine`: adatbázis-szűrés és rendezés
- [X] T020 [US3] Teszt `provider/integration/ProviderBookingListIntegrationTest.java`: 25 közelgő → 20 + 5, sorrend; korábbi nézet csökkenő; más szolgáltató foglalása nem látszik; érvénytelen/túl nagy oldalszám; REST időszakszűrés és rendezés

## Phase 6: US5 – Gépi profilvégpont a településlistával (P2)

- [X] T021 [US5] `ManageProviderProfileService.saveDetails(User, ProfileDetails)`: település feloldása, cím képzése, 25 km-es ellenőrzés, mentés; `ProviderPortalViewController.saveProfile` ezt hívja
- [X] T022 [US5] `ProviderProfileController.update`: új bemenet (`settlement`, `streetAddress`, `latitude`, `longitude`), `saveDetails`; olvasható formára

## Phase 7: US4 – Valódi tesztek (P2)

- [X] T023 [P] [US4] `provider/web/ProviderWorkflowIntegrationTest` → valódi: gépi profilmentés (település, utca, pontos hely) → közzététel → nyilvános listában és térképoldalon → túl távoli jelölő 400 → felfüggesztés után nincs a listában
- [X] T024 [P] [US4] `recommendation/integration/RecommendationEventHandlerIntegrationTest` → valódi: idempotencia, ismeretlen típus, frissítés foglalás után, teljes újraépítés, nem közzétett profil kimarad
- [X] T025 [P] [US4] `recommendation/web/RecommendationControllerIntegrationTest` → valódi: `/api/recommendations` rendezett eredmény; `/api/recommendations/nearby` hibás paraméterre 400 problem+json magyar üzenettel, érvényesre rendezett lista

## Phase 8: Polish

- [X] T026 Dokumentáció: README (ajánlás olvasómodellje, kapcsolók, lapozás, gépi profilvégpont), CLAUDE.md (vetület, kapcsolók, tesztkonfiguráció), `KODFELDERITES_ES_HIANYLISTA.md` (elavult pontok rendezése, a spec 012 által lezártak)
- [X] T027 Teljes ellenőrzés: `mvnw test` Dockerrel (0 kihagyás), JS-tesztek, mobil typecheck/lint/test; kézi próba a dev szerveren (időpont létrehozása → ajánlás; foglaláslista lapozása)

## Dependencies

T001–T005 → US2 (T006–T007) → US1 (T008–T015) → US3, US5 (függetlenek) → US4 (T023 a T022-re, T024 a T008-ra épül) → Polish.

## Implementation Strategy

MVP: US2 + US1 (a dolgozat szempontjából legfontosabb). Utána US3, US5, US4, végül a dokumentáció és a teljes ellenőrzés.
