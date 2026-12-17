# Implementation Plan: Mobilkliens-képes publikus felület és időpont-módosítás

**Branch**: main (nem jött létre új ág) | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/009-mobile-api-reschedule/spec.md`

## Summary

Bejelentkezés nélküli REST-végpontok a mobilkliensnek: szolgáltatások, vendégfoglalás (kérés, megerősítés, lekérés, lemondás, hivatkozás-újrakérés), vélemények, valamint új művelet, az **időpont-módosítás**. A végpontok a meglévő alkalmazásszolgáltatásokat (`GuestBookingService`, `CancelProviderBookingService`, `ReviewService`) hívják, a levélben kapott HMAC-jelsort az `X-Link-Token` fejlécben fogadják, és DTO-kat adnak vissza. A módosítást egy új `RescheduleBookingService` végzi egyetlen tranzakcióban, determinisztikus (UUID-rendezett) slotzárolással. Ugyanez a tranzakció `BookingRescheduled` outbox-eseményt és `BOOKING_RESCHEDULED` levelet is rögzít. A REST-kontrollerek minden hibája egységes RFC 9457 problem+json választ ad (`ApiProblemHandler`); az egyediségi ütközés 409 lesz. A CSRF-kivétel csak az új, munkamenet nélküli útvonalakra vonatkozik; a CORS beállítható eredetlistával működik. A kérésszám-korlát a JSON-végpontokra is kiterjed. A webes kezelőoldal módosítási űrlapot kap.

## Technical Context

**Language/Version**: Java 21; Thymeleaf HTML.

**Primary Dependencies**: a meglévő Spring Boot 3.4.5 (Web MVC, Security, Data JPA, JDBC, AMQP); új függőség nincs.

**Storage**: PostgreSQL 17; új migráció: `V17__booking_reschedule.sql` (`previous_starts_at`, `rescheduled_at`).

**Testing**: JUnit 5, MockMvc, Testcontainers PostgreSQL (`disabledWithoutDocker`), Mockito a levélküldőre és az outbox-publikálóra; párhuzamosság `ExecutorService`-szel.

**Target Platform**: Java-szerver; kliens: Expo mobil/web (spec 010), böngésző.

**Project Type**: moduláris monolit webalkalmazás + REST API.

**Performance Goals**: a módosítás a foglaláséval azonos nagyságrendű (két slot- és egy sorzárolás); 50 egyidejű kérés ugyanarra a slotra pontosan egy nyertest ad.

**Constraints**: nincs fiókfelderítés (semleges válaszok); jelsor csak fejlécben; más páciens adata soha nem kerül ki; a HTML-viselkedés nem változik (FR-020); a munkamenetes API-k CSRF-védelme megmarad.

**Scale/Scope**: `booking` (web, application, domain, infrastructure), `review/web`, `catalog/web`, `common/web`, `identity/infrastructure` (CSRF, CORS, kérésszám-korlát), `notification`, `recommendation` eseménykezelés, egy migráció, egy sablon.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

- **I. Olvasható kód**: kis felelősségű új osztályok: `RescheduleBookingService`, `GuestBookingApiController`, `ReviewApiController`, `ApiProblemHandler`, `ProblemResponses`, `GuestBookingView` DTO. A zárolási sorrendet a kódban rövid megjegyzés indokolja.
- **II. Felelősségi körök**: az állapotváltás a `booking/application` része, a HTTP-leképezés a `web` rétegé. A hibaforma a `common/web` csomagban van, a CSRF/CORS/kérésszám-korlát a meglévő `identity/infrastructure` biztonsági konfigurációban.
- **III. Egyszerűség**: nincs új függőség, nincs token-tábla, nincs új modul. A validáció egy forrásból jön (szolgáltatás), nem duplikálódik Bean Validationnel.
- **IV. Minták**: a meglévő slot → profil → foglalás zárolás, outbox-esemény, `email_outbox` + renderer, `GuestBookingIntegrationTest` tesztminta követése. Eltérés: új, REST-re szűkített advice; az indoklás a research 2. pontjában van.
- **V. Tesztelhetőség**: integrációs tesztek a teljes API-útvonalra, a módosítás oszthatatlanságára és párhuzamosságára, a hibaformára, az adatszivárgásra és a HTML-regresszióra.
- **Hibák láthatók**: a nem elérhető funkció 503 `unavailable` választ ad, nem csendes sikert; a semleges válaszok csak a fiókfelderítés elleni, specifikált helyeken vannak.
- **Tervezés utáni kapu**: nincs alkotmánysértés, nincs nyitott technikai kérdés (research.md).

## Project Structure

### Documentation (this feature)

```text
specs/009-mobile-api-reschedule/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/public-api.yaml
├── contracts/reschedule-web.md
├── checklists/requirements.md
└── tasks.md
```

### Source Code (repository root)

```text
backend/src/main/java/hu/medicalappointment/booking/
├── booking/application/RescheduleBookingService.java    # ÚJ: oszthatatlan módosítás, rendezett zárolás, esemény + levél
├── booking/application/GuestBookingService.java         # mezőnkénti hibák összegyűjtése; RESCHEDULED_EMAIL konstans
├── booking/domain/Booking.java                          # reschedule(...), previousStartsAt, rescheduledAt
├── booking/infrastructure/BookingJpaRepository.java     # (szükség esetén) célzott lekérdezés
├── booking/infrastructure/BookingEmailRenderer.java     # BOOKING_RESCHEDULED levél
├── booking/web/GuestBookingApiController.java           # ÚJ: /api/guest-bookings/**
├── booking/web/GuestBookingView.java                    # ÚJ: API-DTO
├── booking/web/GuestBookingViewController.java          # POST /bookings/manage/reschedule, alternatívák a kezelőoldalon
├── catalog/web/PublicServiceController.java             # ÚJ: GET /api/providers/{id}/services
├── review/application/ReviewService.java                # mezőnkénti hibák
├── review/web/ReviewApiController.java                  # ÚJ: /api/providers/{id}/reviews, /api/reviews/{id}/confirm
├── common/web/ApiProblemHandler.java                    # ÚJ: problem+json a REST-kontrollereknek
├── common/web/ProblemResponses.java                     # ÚJ: közös típus-URN-ek, szűrőből írható válasz
├── common/web/FieldError.java                           # ÚJ: {field, message}
├── common/infrastructure/AmqpConfiguration.java         # BookingRescheduled kötés
├── identity/infrastructure/SecurityConfiguration.java   # CSRF-kivétel, CORS, permitAll, problem+json 401/403
├── identity/infrastructure/IdentityRateLimiter.java     # API-útvonalak, JSON-törzs, problem+json 429
├── notification/application/NotificationInbox.java      # BookingRescheduled (csak szolgáltató)
├── notification/infrastructure/NotificationDispatcher.java # módosítási szöveg
└── recommendation/infrastructure/RecommendationEventHandler.java # BookingRescheduled
backend/src/main/resources/
├── db/migration/V17__booking_reschedule.sql
├── templates/bookings/manage.html, bookings/summary.html
├── application.yml (booking.api.cors.allowed-origins), application-dev.yml (Expo eredetek)
backend/src/test/java/hu/medicalappointment/booking/
├── booking/integration/GuestBookingApiIntegrationTest.java
├── booking/integration/BookingRescheduleIntegrationTest.java
├── common/web/ApiProblemIntegrationTest.java
└── review/ReviewApiIntegrationTest.java
```

**Structure Decision**: a meglévő moduláris csomagszerkezet (`<modul>/{domain,application,infrastructure,web}`); új modul nincs.

## Complexity Tracking

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| Két `@RestControllerAdvice` (régi globális + új REST-re szűkített) | a HTML-viselkedés (FR-020) változatlan marad, a REST egységes lesz | a globális advice átírása a HTML-hibaoldalakat is megváltoztatná |
| Gyorsítótárazott kéréstörzs a kérésszám-korlát szűrőjében | a JSON-végpontok e-mail szerinti korlátja ugyanott legyen, mint a webes űrlapoké | a kontrollerben való korlátozás két helyre osztaná a szabályt |
