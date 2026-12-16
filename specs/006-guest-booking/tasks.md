---
description: "Task list: Vendégfoglalás e-mailes megerősítéssel"
---

# Tasks: Vendégfoglalás e-mailes megerősítéssel

**Input**: `specs/006-guest-booking/` (plan, spec, research, data-model, contracts, quickstart)

**Tests**: A constitution V. elve szerint kockázattal arányos tesztek kellenek; az alábbi tesztfeladatok kötelezők.

Útvonal-rövidítés: `M/` = `backend/src/main/java/hu/medicalappointment/booking/`, `R/` = `backend/src/main/resources/`, `T/` = `backend/src/test/java/hu/medicalappointment/booking/`.

## Phase 1: Setup

- [X] T001 Mailpit szolgáltatás a `compose.yaml`-ba (SMTP 1025, web 8025, csak 127.0.0.1)
- [X] T002 Konfiguráció: `booking.guest-bookings.*`, `booking.email-links.*` az `R/application.yml`-ben; dev értékek (bekapcsolva, Mailpit, fix dev kulcs, `http://localhost:8080`, értesítések be) az `R/application-dev.yml`-ben

## Phase 2: Foundational

- [X] T003 V14 migráció a data-model szerint: `R/db/migration/V14__guest_booking.sql`
- [X] T004 [P] `M/common/application/EmailLinkSigner.java` (cél + azonosító HMAC, ellenőrzés, link, konfigurációellenőrzés) és `T/common/application/EmailLinkSignerTest.java`
- [X] T005 [P] `M/common/infrastructure/EmailOutbox.java` (sorba állítás), `EmailMessageRenderer.java` (interfész), `EmailOutboxDispatcher.java` (ütemezett küldés, backoff, DISCARDED)
- [X] T006 `M/booking/domain/Booking.java`: vendégmezők, `PENDING_CONFIRMATION`/`EXPIRED`, `confirm()`, `expire()`, vendég gyártófüggvény; `BookingJpaRepository` új lekérdezések

## Phase 3: US1 – Foglalás fiók nélkül, megerősítéssel (P1) 🎯 MVP

**Independent test**: bejelentkezés nélkül kérés → levél sorban → megerősítés → CONFIRMED + `BookingConfirmed` esemény; lejárat → slot OPEN.

- [X] T007 [US1] `M/booking/application/GuestBookingService.java`: `request` (validáció, idempotencia, sorzárolás, ≤3 függő/e-mail, slot BOOKED, levél sorba) és `confirm`
- [X] T008 [US1] `M/booking/application/PendingBookingExpiry.java` ütemezett lejárató
- [X] T009 [US1] `M/booking/infrastructure/BookingEmailRenderer.java`: BOOKING_CONFIRM, BOOKING_MANAGE, BOOKING_LIST szövegek
- [X] T010 [US1] `M/booking/web/GuestBookingViewController.java`: `POST /bookings`, `/bookings/requested`, `GET/POST /bookings/confirm`; sablonok `R/templates/bookings/requested.html`, `confirm.html`
- [X] T011 [US1] `R/templates/providers/detail.html`: név, e-mail, hozzájárulás mezők; kikapcsolt funkciónál tájékoztatás
- [X] T012 [US1] `SecurityConfiguration`: vendég-útvonalak permitAll; `IdentityRateLimiter`: `/bookings`, `/bookings/manage-request`
- [X] T013 [US1] `T/booking/integration/GuestBookingIntegrationTest.java`: teljes út, idempotencia, eltérő payload 409, ≤3 függő, lejárat, hamis token, 100 párhuzamos kérés

## Phase 4: US2 – Kezelés és lemondás hivatkozással (P1)

- [X] T014 [US2] `GuestBookingService.cancel` és `requestManageLinks` (semleges)
- [X] T015 [US2] Kezelő oldalak: `GET /bookings/manage`, `POST /bookings/manage/cancel`, `GET/POST /bookings/manage-request`; sablonok `manage.html`, `manage-request.html`
- [X] T016 [US2] Értesítések vendégnek: `NotificationInbox`, `NotificationDispatcher` (részletes szöveg, kezelő hivatkozás)
- [X] T017 [US2] Tesztek: lemondás → slot OPEN + `BookingCancelled`; listakérés semleges és csak ismert címre küld; értesítés vendégcímre

## Phase 5: US3 – Páciensfiók megszűnése a felületen (P2)

- [X] T018 [US3] `PatientBookingViewController` és sablonjai (`mine.html`, `confirmation.html`) eltávolítása; navigáció „Foglalásaim” nélkül, „Foglalásom kezelése” hivatkozással
- [X] T019 [US3] Regisztrációs oldal szövege: szolgáltatói regisztráció jóváhagyással
- [X] T020 [US3] Tesztek frissítése: `/bookings/mine` mintaoldal helyett `/provider-approval`; `PatientBookingViewControllerTest` helyett `GuestBookingViewControllerTest`

## Phase 6: US4 – A szolgáltató látja, ki foglalt (P2)

- [X] T021 [US4] `R/templates/provider/bookings.html`: név, e-mail, magyar állapot; lemondás függő foglalásnál is
- [X] T022 [US4] Szolgáltatói lemondás függő foglalásra is működjön (`CancelProviderBookingService`)

## Phase 7: Polish

- [X] T023 README, CLAUDE.md, hiánylista frissítése; spec 001 elavult jelölései
- [X] T024 Teljes tesztcsomag Dockerrel + kézi végigjátszás a quickstart szerint

## Dependencies

- T003 → T006 → T007…; T004, T005 párhuzamosan T003 után.
- US1 → US2 (a kezelő hivatkozás a megerősítés után keletkezik); US3, US4 az US1 után.

## Implementation Strategy

MVP: Phase 1–3. Utána US2 (lemondás nélkül nem élesíthető), majd US3–US4, végül Polish. Mindegyik fázis után a releváns tesztek futnak.

## Phase 8: Convergence

- [X] T025 Bekapcsolt vendégfoglalásnál hiányzó SMTP-host/feladó esetén az alkalmazás ne induljon el per FR-012 (partial)
- [X] T026 A párhuzamossági teszt 100 egyidejű kéréssel fusson per SC-002 (partial)
- [X] T027 Elavult jelölések javítása a spec 001 feladatlistában és a hiánylistában per T023 (partial)
