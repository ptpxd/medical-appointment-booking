---
description: "Task list: Mobilkliens-képes publikus felület és időpont-módosítás"
---

# Tasks: Mobilkliens-képes publikus felület és időpont-módosítás

**Input**: `specs/009-mobile-api-reschedule/` (plan, spec, research, data-model, contracts, quickstart)

**Tests**: Az alkotmány V. elve szerint kockázattal arányos tesztek kellenek (párhuzamosság, adatszivárgás, oszthatatlanság), ezért az alábbi tesztfeladatok kötelezők.

Útvonal-rövidítés: `M/` = `backend/src/main/java/hu/medicalappointment/booking/`, `R/` = `backend/src/main/resources/`, `T/` = `backend/src/test/java/hu/medicalappointment/booking/`.

## Phase 1: Setup

- [X] T001 Konfiguráció: `booking.api.cors.allowed-origins` (vesszővel elválasztott lista, alapból üres) az `R/application.yml`-ben; dev érték `http://localhost:8081,http://localhost:19006` az `R/application-dev.yml`-ben
- [X] T002 V17 migráció: `R/db/migration/V17__booking_reschedule.sql` – `booking.previous_starts_at timestamptz NULL`, `booking.rescheduled_at timestamptz NULL`, `CHECK ((previous_starts_at IS NULL) = (rescheduled_at IS NULL))`

## Phase 2: Foundational (minden történet előfeltétele)

- [X] T003 [P] `M/common/application/FieldError.java` (az application réteg is használja, ezért nem a web csomagban) (record `field`, `message`) és `M/common/web/ProblemResponses.java`: típus-URN konstansok (`urn:idopontfoglalo:problem:{validation,not-found,conflict,too-many-requests,unavailable,unauthorized,forbidden,internal}`), `ProblemDetail` gyártó (magyar `title`/`detail`), valamint `write(HttpServletResponse, status, type, title, detail)` a szűrőkhöz (`application/problem+json`, UTF-8)
- [X] T004 `M/common/web/ApiProblemHandler.java`: `@RestControllerAdvice(annotations = RestController.class)`, `@Order(Ordered.HIGHEST_PRECEDENCE)`, `ResponseEntityExceptionHandler` leszármazott (a beépített MVC-hibák – hiányzó fejléc/paraméter, rossz típus, olvashatatlan törzs – `validation` típust kapnak magyar szöveggel); leképezések: `GuestBookingService.InvalidRequestException`/`ReviewService.InvalidReviewException` → 400 `validation` + `errors`; `IllegalArgumentException` → 400; `CreateBookingService.ConflictException` → 409 `conflict` + `alternatives` (`id, serviceId, startsAt, endsAt`); `ManageAvailabilityService.ConflictException`, `IncompleteProfileException` → 409; `DataIntegrityViolationException` → 409 `conflict` („Az adat közben megváltozott…”); `InvalidLinkException`-ök, `BookingNotFoundException`, `EntityNotFoundException`, `ResponseStatusException(404)` → 404 `not-found`; `SecurityException`/`AccessDeniedException` → 403; `UnavailableException`-ök → 503 `unavailable`; `ResponseStatusException` egyéb → saját státusz; minden más `Exception` → 500 `internal` belső részlet nélkül (naplózva)
- [X] T005 `M/booking/application/GuestBookingService.java`: a `request` validációja minden mezőhibát gyűjtsön (`guestName`, `guestEmail`, `privacyAccepted`, `availabilitySlotId`), és `InvalidRequestException(List<FieldError>)` dobódjon; a `getMessage()` az első hiba szövege maradjon (a HTML-nézet változatlan); meglévő együzenetes konstruktor megmarad (`field = null`)
- [X] T006 [P] `M/review/application/ReviewService.java`: a `submit` ugyanígy gyűjti a hibákat (`nickname` 2–40, `rating` 1–5, `body` 1–2000, `email`), `InvalidReviewException(List<FieldError>)`; a `getMessage()` az első hiba
- [X] T007 `M/identity/infrastructure/SecurityConfiguration.java`: (a) permitAll: `/api/guest-bookings/**`, `/api/reviews/**`, `/api/providers/**` (a meglévővel együtt); (b) CSRF-kivétel CSAK `/api/guest-bookings/**`, `/api/providers/*/reviews`, `/api/reviews/**` (a `/h2-console/**` mellett); (c) CORS `CorsConfigurationSource` a `booking.api.cors.allowed-origins` listával, `allowCredentials=false`, metódusok GET/POST/DELETE/OPTIONS, fejlécek `Content-Type, Idempotency-Key, X-Link-Token`, csak `/api/providers/**`, `/api/guest-bookings/**`, `/api/reviews/**`, `/api/settlements`, `/api/recommendations` útvonalakra; (d) `/api/**` 401 és 403 problem+json (`ProblemResponses.write`) belépési ponttal és `accessDeniedHandler`-rel (más útvonal változatlan)

**Checkpoint**: a meglévő tesztek zöldek; REST-hibák problem+json formájúak.

## Phase 3: US1 – Foglalás mobilalkalmazásból fiók nélkül (P1) 🎯 MVP

**Goal**: a teljes vendégfoglalási út gépi felületen. **Independent test**: szolgáltatások → szabad időpontok → kérés (202, idempotens) → megerősítés jelsorral (200 + `manageToken`) → lekérés → lemondás; a szolgáltató ugyanazt látja.

- [X] T008 [P] [US1] `M/catalog/web/PublicServiceController.java`: `GET /api/providers/{providerId}/services` – közzétett szakember `ACTIVE` szolgáltatásai DTO-ban (`id, name, description, durationMinutes, categoryName`); nem közzétett/ismeretlen szakember → 404 (a `PublicServiceCatalog` / repók újrahasznosításával)
- [X] T009 [P] [US1] `M/booking/web/GuestBookingView.java`: DTO a data-model szerint (`id, status, statusLabel, provider{id,name,address}, service{id,name,durationMinutes}, startsAt, endsAt, previousStartsAt, confirmationExpiresAt (csak függőnél), guestName, guestEmail, cancellable, reschedulable`); időpontok a szolgáltató zónájában (`OffsetDateTime`); `cancellable = reschedulable = CONFIRMED && startsAt > now`
- [X] T010 [US1] `M/booking/web/GuestBookingApiController.java`: `POST /api/guest-bookings` (`Idempotency-Key` fejléc kötelező; törzs `availabilitySlotId, guestName, guestEmail, privacyAccepted`) → 202 `{bookingId, status, confirmationExpiresAt, holdMinutes}`; `POST /api/guest-bookings/{id}/confirm` (`X-Link-Token`, megerősítő jelsor) → 200 `{booking, manageToken}`, `ConfirmationFailedException` → 409; `GET /api/guest-bookings/{id}` (kezelő jelsor) → 200; `DELETE /api/guest-bookings/{id}` (kezelő jelsor, `CancelProviderBookingService.cancelForGuest`) → 200; `POST /api/guest-bookings/manage-links` `{email}` → 202 mindig (kivéve 503)
- [X] T011 [US1] `M/identity/infrastructure/IdentityRateLimiter.java`: védett útvonalak bővítése `/api/guest-bookings` (POST), `/api/guest-bookings/manage-links`, `/api/providers/{id}/reviews` (POST), `/api/guest-bookings/{id}/reschedule`, `/bookings/manage/reschedule`; JSON-kérésnél a törzs (≤16 KB) gyorsítótárazása egy `HttpServletRequestWrapper`-ben, az azonosító a `guestEmail`/`email` JSON-mezőből; túllépésnél `/api/**` alatt problem+json 429 (`too-many-requests`, `Retry-After: 900`), máshol a meglévő szöveges válasz
- [X] T012 [US1] `T/booking/integration/GuestBookingApiIntegrationTest.java`: teljes út (szolgáltatások, szabad időpontok, kérés 202, ismételt kérés ugyanazzal a kulccsal → ugyanaz a `bookingId`, eltérő törzs ugyanazzal a kulccsal → 409, megerősítés a levélből kinyert jelsorral, lekérés, lemondás → slot OPEN, `BookingCancelled` esemény); hamis/idegen/megerősítő-célú jelsor a kezeléshez → 404 adat nélkül; a válaszokban nincs más páciens adata; CSRF-token nélkül is működik; CORS-fejléc engedélyezett eredetre van, ismeretlenre nincs; a munkamenetes `/api/bookings` CSRF nélkül továbbra is 403

**Checkpoint**: US1 önállóan bemutatható curl-lel (quickstart 1–6, 9–11).

## Phase 4: US2 – Időpont módosítása (P1)

**Goal**: oszthatatlan módosítás weben és API-n. **Independent test**: módosítás után a régi slot OPEN, az új BOOKED, a foglalás az új slotra mutat, `BookingRescheduled` esemény és `BOOKING_RESCHEDULED` levél keletkezik; párhuzamosan pontosan egy nyer.

- [X] T013 [US2] `M/booking/domain/Booking.java`: mezők `previousStartsAt` (`previous_starts_at`), `rescheduledAt` (`rescheduled_at`), `@JsonIgnore` getterek; `reschedule(UUID slotId, OffsetDateTime startsAt, OffsetDateTime endsAt, OffsetDateTime at)` – csak `CONFIRMED` állapotban (különben `IllegalStateException`), elmenti a régi kezdést `previousStartsAt`-ba
- [X] T014 [US2] `M/booking/application/RescheduleBookingService.java`: `@Transactional reschedule(UUID bookingId, UUID newSlotId)` (a hívó már ellenőrizte a kezelő jelsort): régi slot-azonosító kiolvasása (`findSlotId`) → a két slot zárolása UUID szerint növekvő sorrendben (`findForUpdate`) → profil zárolása (`profiles.findForUpdate`) → foglalás zárolása → ha a foglalás slotja közben megváltozott: `ConflictException`; feltételek: vendégfoglalás, `CONFIRMED`, jövőbeli (különben `NotReschedulableException` → 409 „Ez a foglalás már nem módosítható.”); `newSlotId == régi` → `InvalidRequestException` (`availabilitySlotId`: „Ez a foglalás már ezen az időponton van.”); más szolgáltató/szolgáltatás → `InvalidRequestException`; új slot nem `OPEN` vagy nem foglalható (`BookingSlotRelease.isBookable`) → `ConflictException` legfeljebb 5 alternatívával (ugyanaz a szolgáltató és szolgáltatás, `OPEN`, jövőbeli, időrendben, a régi slot nélkül); siker: `slotRelease.release(régi)`, új slot `BOOKED`, `booking.reschedule(...)`, `saveAndFlush`, outbox `BookingRescheduled` `{bookingId, previousSlotId, previousStartsAt}` (ObjectMapper), `emails.enqueue(GuestBookingService.RESCHEDULED_EMAIL, id, guestEmail)`; ütközésnél a `bookingConflictMeter` nő; a zárolási sorrend indoklása a javadocban
- [X] T015 [P] [US2] `M/booking/infrastructure/BookingEmailRenderer.java`: `BOOKING_RESCHEDULED` – tárgy „Időpontja módosult”, törzs: megszólítás, „Korábbi időpont: …”, `describe(booking)`, kezelő hivatkozás; csak `CONFIRMED` foglalásnál; `kinds()` bővítése; `GuestBookingService.RESCHEDULED_EMAIL = "BOOKING_RESCHEDULED"`
- [X] T016 [P] [US2] Események: `M/common/infrastructure/AmqpConfiguration.java` – `booking.BookingRescheduled` kötés a `booking.notifications` sorra; `M/notification/application/NotificationInbox.java` – `BookingRescheduled` elfogadása, vendégnek nem (levélsorból kapja), szolgáltatónak igen; `M/notification/infrastructure/NotificationDispatcher.java` – tárgy „Időpont módosítása”, szöveg „Egy foglalás időpontja módosult:” + korábbi időpont; `M/recommendation/infrastructure/RecommendationEventHandler.java` – `BookingRescheduled` elfogadása (vetületfrissítés)
- [X] T017 [US2] API: `POST /api/guest-bookings/{id}/reschedule` (`X-Link-Token` kezelő jelsor, törzs `{availabilitySlotId}`) → 200 `GuestBookingView` a `GuestBookingApiController`-ben; hiányzó `availabilitySlotId` → 400 `errors[availabilitySlotId]`
- [X] T018 [US2] Web: `M/booking/web/GuestBookingViewController.java` – `GET /bookings/manage` modell bővítése: `reschedulable`, `rescheduleOptions` (következő legfeljebb 20 szabad jövőbeli slot ugyanannál a szolgáltatónál/szolgáltatásnál, a jelenlegi nélkül, a szolgáltató zónájában); `POST /bookings/manage/reschedule` (`id, token, availabilitySlotId`) a `contracts/reschedule-web.md` üzeneteivel; sablon `R/templates/bookings/manage.html` (űrlap rádiógombokkal, üres állapot), `R/templates/bookings/summary.html` („Korábbi időpont” sor, ha volt módosítás)
- [X] T019 [US2] `T/booking/integration/BookingRescheduleIntegrationTest.java`: sikeres módosítás (slotállapotok, foglalás új időpontja és `previous_starts_at`, esemény, levél a korábbi és az új időponttal, a kezelő hivatkozás érvényes marad); elutasítások változatlan állapottal (foglalt új slot + alternatívák, múltbeli, más szolgáltatás, más szolgáltató, lezárt slot, azonos slot, függő/lemondott foglalás); 50 egyidejű kérés ugyanarra a slotra (módosítások és új vendégfoglalások vegyesen) → pontosan egy aktív foglalás a sloton, a vesztes módosítások eredeti slotja BOOKED és a foglalásuk változatlan; két foglalás egyidejű cseréje egymás slotjára → nincs holtpont, legfeljebb egy sikerül, invariáns: minden aktív foglalás slotja BOOKED, és minden BOOKED slothoz pontosan egy aktív foglalás tartozik; egyidejű módosítás + lemondás ugyanarra a foglalásra → az invariáns teljesül; webes űrlap: siker és foglalt slot üzenete
- [X] T020 [US2] `NotificationInbox` teszt: `BookingRescheduled` eseményre csak a szolgáltatói értesítés jön létre (a `T/booking/integration/BookingRescheduleIntegrationTest.java` része, a vendégfoglalás tesztmintáját követve)

**Checkpoint**: US1 + US2 – a témabejelentő „lemondás és módosítás” pontja teljesül.

## Phase 5: US3 – Egységes, érthető hibaválaszok (P2)

**Goal**: minden ismert hibahelyzet egységes problem+json. **Independent test**: szándékosan hibás kérések mind a megfelelő `type`-ot és magyar szöveget adják; egyik sem 500.

- [X] T021 [US3] `T/common/web/ApiProblemIntegrationTest.java`: 400 mezőhibák (üres név + rossz e-mail → két elem), hiányzó `Idempotency-Key` → 400 `validation`, rossz UUID az útvonalban → 400, 404 ismeretlen szakember szolgáltatásai, 409 foglalt slot `alternatives`-szel, `DataIntegrityViolationException` → 409 (egy tesztkontrolleren, amely ilyet dob), váratlan `RuntimeException` → 500 `internal` belső részlet nélkül, 503 kikapcsolt vendégfoglalásnál (a `GuestBookingService.isAvailable` hamis), `/api/bookings` belépés nélkül → 401 problem+json, `Content-Type: application/problem+json`; HTML-regresszió: egy HTML-útvonal hibája nem problem+json
- [X] T022 [US3] Meglévő tesztek igazítása, ha a meglévő REST-hibatestekre (`{message}`, sima szöveg, üres törzs) támaszkodnak: `T/booking/web/BookingControllerIntegrationTest.java`, `T/availability/integration/ProviderAvailabilityIntegrationTest.java`, `T/booking/integration/BookingConcurrencyIntegrationTest.java` stb. (csak a hibatest-ellenőrzés változik, a státuszkód nem)

## Phase 6: US4 – Vélemények olvasása és beküldése mobilról (P3)

**Goal**: vélemények listája és beküldése API-n. **Independent test**: lista átlaggal, e-mail nélkül; beküldés semleges 202; megerősítés jelsorral.

- [X] T023 [US4] `M/review/web/ReviewApiController.java`: `GET /api/providers/{providerId}/reviews` → `{average (egy tizedesre kerekítve, null ha nincs), total, reviews[{nickname, rating, body, publishedAt}]}` (legutóbbi 20, csak `PUBLISHED`), nem közzétett szakember → 404; `POST /api/providers/{providerId}/reviews` `{nickname, rating, body, email}` → 202 (semleges), `InvalidReviewException` → 400 `errors`; `POST /api/reviews/{reviewId}/confirm` (`X-Link-Token`) → 200 `{providerId, status}`, `ConfirmationFailedException` → 409, hamis jelsor → 404
- [X] T024 [US4] `T/review/ReviewApiIntegrationTest.java`: lista átlaggal és darabszámmal, rejtett vélemény nincs benne, e-mail cím nincs a válaszban; beküldés jogosult és nem jogosult címmel azonos 202 válasz, levél csak jogosultnak; megerősítés a levélből kinyert jelsorral → a listában megjelenik; mezőhibák 400

## Phase 7: Polish & Cross-Cutting

- [X] T025 [P] `specs/001-medical-appointment-booking/contracts/openapi.yaml` mellé hivatkozás vagy a `T/contract/OpenApiContractTest.java` bővítése: a `contracts/public-api.yaml` `GuestBooking` sémája egyezzen a `GuestBookingView` szerializált mezőivel
- [X] T026 [P] Dokumentáció: `README.md` (Gépi API: publikus végpontok, `X-Link-Token`, problem+json, CORS-beállítás; Vendégfoglalás: időpont-módosítás), `CLAUDE.md` (booking modul: módosítás; buktató: a publikus API CSRF-kivétele csak a munkamenet nélküli útvonalakra), `KODFELDERITES_ES_HIANYLISTA.md` (DataIntegrityViolation → 409 kész; egységes hibatest kész a REST-en; új „Szakdolgozati megfelelés” sor: módosítás kész)
- [X] T027 Teljes tesztfutás Dockerrel: `cd backend; .\mvnw.cmd test` és `node --test backend/src/test/js/provider-map.test.js`; ha a Testcontainers-tesztek kimaradnak, ezt jelezni kell
- [X] T028 Kézi ellenőrzés a `quickstart.md` szerint (ha a környezet engedi: dev profil + Mailpit)

## Dependencies & Execution Order

- Phase 1 → Phase 2 → (US1, US2, US3, US4). A T004-et a T005 és a T006 előzi meg (a kivételek mezőlistája).
- US1 előfeltétele az US2 API-részének (T017 a T010 kontrollerét bővíti) és az US3 tesztjeinek (T021 a T010 végpontjait használja).
- US2 domain és szolgáltatás (T013–T016) független az US1-től; a webes rész (T018) csak a T014-től függ.
- US4 csak a Phase 2-től függ.
- Polish: minden történet után.

## Parallel Opportunities

- Phase 2: T003 ∥ T006 (különböző fájlok); T005 a T003 után.
- US1: T008 ∥ T009, utána T010.
- US2: T015 ∥ T016 a T013 után; T014 a T013 után.
- US4 teljesen párhuzamos az US2-vel.

## Implementation Strategy

1. **MVP**: Phase 1–2 + US1 → a mobilkliens foglalni tud (spec 010 elkezdhető).
2. **US2** → teljesül a témabejelentő „módosítás” pontja.
3. **US3** tesztek → a hibaforma rögzítése.
4. **US4** → vélemények mobilon.
5. Polish → dokumentáció, teljes tesztfutás.
