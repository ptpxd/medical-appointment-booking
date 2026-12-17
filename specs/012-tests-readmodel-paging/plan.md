# Implementation Plan: Valódi tesztek, ajánlási olvasómodell, lapozott foglaláslista és felderített hibák javítása

**Branch**: `012-tests-readmodel-paging` | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

## Summary

Az ajánlás a meglévő, eddig használatlan vetületből (`recommendation_projection` + `recommendation_slot`) választ jelölteket, és az élő táblákon végzett egyetlen ellenőrző lekérdezéssel szűri a ténylegesen foglalható időpontokat (CQRS-szerű olvasómodell, végső konzisztenciával, de hamis találat nélkül). A vetületet három forrás frissíti: alkalmazáson belüli esemény a szolgáltatói műveletek véglegesítése után, a RabbitMQ-n érkező foglalási események és egy 30 másodperces teljes újraépítés. A rangsor egy helyre kerül (`AppointmentRanker`), determinisztikus holtverseny-feloldással. A szolgáltatói foglaláslista adatbázisban szűr és lapoz. A gépi profilvégpont a portállal közös alkalmazásszolgáltatáson keresztül ment. A három típuslétezés-teszt valódi integrációs tesztté válik.

## Technical Context

**Language/Version**: Java 21, Spring Boot 3.4.5
**Primary Dependencies**: Spring MVC, Spring Data JPA, Thymeleaf, Spring AMQP, JdbcTemplate (a vetület SQL-je már JdbcTemplate-tel készül)
**Storage**: PostgreSQL 17, Flyway (új: `V19__recommendation_projection_cascade.sql`)
**Testing**: JUnit 5, AssertJ, MockMvc, Testcontainers (Docker kötelező, kihagyás nem fogadható el)
**Target Platform**: Linux/Windows szerver
**Project Type**: moduláris monolit webalkalmazás + REST
**Performance Goals**: a keresési p95 ≤ 1 s cél (SearchPerformanceCheck) nem romlik; foglaláslista-oldal lekérdezésszáma állandó
**Constraints**: a meglévő mobil-szerződés (rendezés: távolság, majd idő) változatlan; meglévő migráció nem módosul
**Scale/Scope**: backend (recommendation, availability, catalog, provider, booking, common modulok), sablonok, tesztek, dokumentáció; a mobilalkalmazás nem változik

## Constitution Check

| Elv | Megfelelés |
|---|---|
| I. Olvasható kód | Az egysoros `AppointmentRanker` olvasható formára kerül, a rangsor szabálya dokumentált |
| II. Egyértelmű felelősség | Vetület karbantartása: `RecommendationProjection` (recommendation/application); profilmentés szabálya: `ManageProviderProfileService`; távolság: `location/domain/GeoDistance` |
| III. Egyszerűség | Nincs új táblastruktúra, csak FK-kaszkád és index; egyetlen közös alkalmazásesemény (`ProviderOfferChanged`); a lapozás Spring Data `Pageable` |
| IV. Következetesség | JdbcTemplate a vetületre (meglévő minta), `@ConditionalOnProperty` a fogyasztókra (meglévő minta), magyar UI-szöveg |
| V. Tesztelhetőség | Minden US-hez integrációs teszt Testcontainers-szel; a rangsor egységtesztje |
| Hibák láthatósága | A vetületfrissítés hibája naplózódik (nem nyelődik el csendben), a szolgáltatói műveletet nem hiúsítja meg; ha egy eseménynek nincs fogyasztója, az outbox hibaként jelzi (meglévő viselkedés) |

Eredmény: PASS, indokolt összetettség nincs.

## Project Structure

### Documentation (this feature)

```text
specs/012-tests-readmodel-paging/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md
├── contracts/provider-api-changes.md
└── checklists/requirements.md
```

### Source Code (érintett fájlok)

```text
backend/src/main/java/hu/medicalappointment/booking/
├── common/application/ProviderOfferChanged.java            (új: alkalmazáson belüli esemény)
├── common/infrastructure/AmqpConfiguration.java            (sorok a fogyasztó kapcsolójához kötve)
├── location/domain/GeoDistance.java                        (új: haversine-távolság)
├── recommendation/domain/AppointmentRanker.java            (olvasható, determinisztikus)
├── recommendation/application/RecommendationProjection.java (új: refresh/rebuild/olvasás; a régi handler logikája)
├── recommendation/application/RecommendAppointmentsService.java (vetületből olvas + élő ellenőrzés)
├── recommendation/application/NearbyRecommendations.java   (egy lekérdezés a kategória összes szolgáltatására)
├── recommendation/infrastructure/RecommendationEventHandler.java (esemény → RecommendationProjection, idempotens)
├── recommendation/infrastructure/RecommendationEventListener.java (csak RabbitMQ-fogyasztó)
├── recommendation/infrastructure/RecommendationProjectionScheduler.java (új: 30 s-os újraépítés, mindig fut)
├── recommendation/infrastructure/ProviderOfferChangedListener.java (új: AFTER_COMMIT → refresh)
├── recommendation/infrastructure/RecommendationProjectionEntity/Repository.java (törlés: halott kód)
├── availability/application/ManageAvailabilityService.java (esemény közzététele)
├── catalog/application/ManageServiceCatalog.java           (esemény közzététele)
├── provider/application/ManageProviderProfileService.java  (saveDetails + esemény)
├── provider/web/ProviderPortalViewController.java          (saveDetails használata; lapozott foglaláslista)
├── provider/web/ProviderProfileController.java             (településes bemenet)
├── booking/infrastructure/BookingJpaRepository.java        (lapozó és időszakos lekérdezések)
└── booking/web/ProviderBookingController.java              (adatbázis-szűrés)
backend/src/main/resources/
├── db/migration/V19__recommendation_projection_cascade.sql
├── application.yml, application-dev.yml                    (booking.recommendations.events-enabled, rebuild-delay-ms)
└── templates/provider/bookings.html                        (közelgő/korábbi nézet, lapozó)
backend/src/test/resources/config/application.yml           (tesztekben: nincs ütemezett újraépítés, nincs RabbitMQ-fogyasztó)
backend/src/test/java/...                                   (ld. tasks.md)
scripts/remove-dev-providers.sql                            (a kaszkád miatt nem kell módosítani; ellenőrzés)
README.md, CLAUDE.md, KODFELDERITES_ES_HIANYLISTA.md         (dokumentáció)
```

**Structure Decision**: meglévő moduláris szerkezet; új fájlok a modulok `application`/`infrastructure`/`domain` rétegében.

## Tervezési döntések

1. **Olvasás**: `RecommendationProjection.candidates(serviceIds, lower, upper)` a vetületből adja a jelölt időpont-azonosítókat (szolgáltatás + időablak: `starts_at >= lower AND ends_at <= upper AND starts_at > now()`, a meglévő `findAvailableInWindow` szemantikája). Ezután egy lekérdezés az élő táblákon (`availability_slot` ⨝ `provider_profile` ⨝ `service_offering`, `id = ANY(?)`, OPEN, jövőbeli, PUBLISHED, ACTIVE, koordinátával) adja a végleges adatokat **élő koordinátával**; ebből számol távolságot és sugárszűrést, majd rangsorol.
2. **Frissítés**: `ProviderOfferChanged(providerProfileId)` alkalmazásesemény a szolgáltató időpont-, szolgáltatás- és profilműveleteiből; `@TransactionalEventListener(AFTER_COMMIT)` + `REQUIRES_NEW` tranzakció → `refresh(providerId)`; hiba esetén naplózás. Foglalási események: a meglévő idempotens kezelő (RabbitMQ). Teljes újraépítés: `booking.recommendations.rebuild-delay-ms` (alap 30000), mindig fut.
3. **Üzenetsorok (H1)**: a `booking.events` gyűjtősor és kötése csak `booking.recommendations.events-enabled=true` esetén jön létre (alap: `true`; ekkor a fogyasztó fut), a `booking.notifications` sor és kötései csak `booking.notifications.enabled=true` esetén. Ha egyik sem fut, az outbox nem tud kézbesíteni, és ezt hibaként jelzi (meglévő, látható viselkedés) – dokumentálva.
4. **Tesztkonfiguráció**: `src/test/resources/config/application.yml`: `events-enabled: false`, `rebuild-delay-ms`/`initial-delay-ms` nagy érték, hogy a tesztek determinisztikusak legyenek és ne fogyasszanak egy helyben futó fejlesztői RabbitMQ-ból; a vetületet igénylő tesztek `rebuild()`-et hívnak vagy a szolgáltatói műveleten keresztül frissítenek.
5. **FK-kaszkád (V19)**: a vetület származtatott adat; `recommendation_slot` FK-i `ON DELETE CASCADE`, és `recommendation_projection.provider_profile_id` is kaszkádoló FK-t kap; index `(service_id, starts_at)`. Így a tesztrendelők törlése és a tesztek takarítása nem akad el a vetületen.
6. **Rangsor**: `AppointmentRanker.ORDER = distanceKm ↑, startsAt ↑, slotId ↑`; a `Candidate` rekord (és így a `/api/recommendations` JSON-alakja) változatlan; a távolságot a `GeoDistance` számolja, az `AppointmentRanker.distanceKm` hozzá delegál.
7. **Lapozás**: `GET /provider/bookings?view=upcoming|past&page=N`; 20/oldal; `Page<Booking>` a `providerProfileId IN (...)` és `startsAt` szerint; a szolgáltatásnevek egy `findAllById`-val.
8. **Gépi profilvégpont (H3)**: bemenet `{displayName, description, publicContact, settlement, streetAddress, latitude?, longitude?}`; a `ManageProviderProfileService.saveDetails(owner, ProfileDetails)` végzi a település feloldását, a 25 km-es ellenőrzést és a mentést (a portál is ezt hívja). Hibás bemenet → 400.

## Complexity Tracking

Nincs alkotmánysértés.

## Megvalósítási eltérések (2026-12-17)

- `RecommendationProjection` a `recommendation/infrastructure` csomagba került (nem az application-be): SQL-t futtat (`NamedParameterJdbcTemplate`), így az infrastruktúra rétegbe tartozik; az alkalmazásszolgáltatások ezt hívják.
- Új migráció a V19 mellett: `V20__booking_provider_list_index.sql` – index `booking (provider_profile_id, starts_at)` a lapozott szolgáltatói foglaláslistához.
- A foglaláslista `Page` helyett `Slice`-ot használ: a felület csak „Előző/Következő oldal” lapozást mutat, összes darabszám nem kell, így elmarad a külön `count` lekérdezés.
- `ManageServiceCatalog.create` nem tesz közzé `ProviderOfferChanged`-et: az új szolgáltatásnak még nincs időpontja, így a vetület nem változik; az első időpont felvétele frissít.
- A szolgáltatói műveletek utáni frissítés `TransactionTemplate` (REQUIRES_NEW) segítségével fut az AFTER_COMMIT figyelőben, mert a lezárt tranzakcióhoz csatlakozó írás nem kerülne véglegesítésre.
