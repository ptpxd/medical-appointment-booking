# Implementation Plan: Vendégfoglalás e-mailes megerősítéssel

**Branch**: main (nem jött létre új ág) | **Date**: 2026-12-16 | **Spec**: [spec.md](spec.md)

## Summary

A HTML-es foglalás fiók nélkül, név + e-mail címmel történik. A kérés `PENDING_CONFIRMATION` állapotú foglalást hoz létre, amely 30 percig foglalja a slotot. A megerősítő és kezelő hivatkozás a foglalás azonosítójából és titkos kulcsból számolt HMAC, ezért nem kell tárolni. A leveleket egy új, általános `email_outbox` tábla és ütemezett küldő kézbesíti; a levél szövege és hivatkozása küldéskor áll elő, így az adatbázisban nincs érvényes hivatkozás. Megerősítéskor indul a meglévő `BookingConfirmed` outbox-esemény. A lejárt függő foglalásokat ütemezett feladat zárja le. A páciensfiókos HTML-oldalak megszűnnek; a REST API átmenetileg marad.

## Technical Context

**Language/Version**: Java 21, Thymeleaf HTML, kevés JavaScript.
**Primary Dependencies**: meglévő Spring Boot 3.4.5 (MVC, Security, Data JPA, JDBC, Scheduling), `jakarta.mail` (meglévő `SmtpMailSender`); új függőség nincs.
**Storage**: PostgreSQL; új migráció: V14 (foglalás bővítése, értesítési címzett, `email_outbox`).
**Testing**: JUnit 5, MockMvc, Testcontainers PostgreSQL; a levélküldőt a tesztek mockolják vagy a sort ellenőrzik.
**Target Platform**: Java-szerver, böngésző.
**Project Type**: moduláris monolit webalkalmazás.
**Performance Goals**: a foglalási kérés a meglévő foglalással azonos sorzárolással fut; 100 egyidejű kérés → legfeljebb 1 aktív foglalás.
**Constraints**: nincs fiókfelderítés (semleges válaszok); a hivatkozás nem kitalálható és nem tárolt; a megerősítés POST (a levelezők előnézete ne erősítsen meg); konfiguráció hiányában a foglalás nem indítható.
**Scale/Scope**: foglalás, értesítés, biztonsági konfiguráció, navigáció, regisztrációs szöveg, szolgáltatói lista; a jelszó-visszaállítás változatlan.

## Constitution Check

- **I. Olvasható kód**: új, kis felelősségű osztályok: `EmailLinkSigner`, `GuestBookingService`, `EmailOutbox`, `PendingBookingExpiry`, `GuestBookingViewController`.
- **II. Felelősségi körök**: a foglalási állapotváltások a `booking` modulban; a levélsor és az aláírás a `common` modulban, mert a foglalás, az értesítés és később a vélemények is használják.
- **III. Egyszerűség**: HMAC-hivatkozás token-tábla nélkül; a jelszó-visszaállítás nem költözik át (kockázat, nincs igény).
- **IV. Minták**: a meglévő `FOR UPDATE SKIP LOCKED` + backoff kézbesítési minta, a meglévő outbox-esemény és a sorzárolásos foglalás követése.
- **V. Tesztelhetőség**: valós PostgreSQL-es tesztek a teljes útvonalra, lejáratra, párhuzamosságra és hamis hivatkozásra.
- Hibák láthatók: hiányzó levelezési konfiguráció esetén a foglalás nem indul, a felület jelzi.
- **Tervezés utáni kapu**: nincs alkotmánysértés, nincs nyitott technikai kérdés (lásd research.md).

## Project Structure

### Documentation (this feature)

```text
specs/006-guest-booking/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/guest-booking-web.md
├── checklists/requirements.md
└── tasks.md
```

### Source Code

```text
backend/src/main/java/hu/medicalappointment/booking/
├── common/application/EmailLinkSigner.java            # HMAC-hivatkozások (cél + azonosító)
├── common/infrastructure/EmailOutbox.java             # levél sorba állítása
├── common/infrastructure/EmailOutboxDispatcher.java   # ütemezett kézbesítés, szöveg előállítása küldéskor
├── common/infrastructure/EmailMessageRenderer.java    # levéltípusonkénti tárgy és szöveg (interfész, modulonként)
├── booking/application/GuestBookingService.java       # kérés, megerősítés, lemondás, listakérés
├── booking/application/PendingBookingExpiry.java      # lejárt függő foglalások lezárása
├── booking/infrastructure/BookingEmailRenderer.java   # foglalási levelek szövege
├── booking/web/GuestBookingViewController.java        # /bookings, /bookings/confirm, /bookings/manage, /bookings/manage-request
├── booking/domain/Booking.java                        # vendégmezők, új állapotok
├── notification/application/NotificationInbox.java    # vendég címzett
└── notification/infrastructure/NotificationDispatcher.java
backend/src/main/resources/
├── db/migration/V14__guest_booking.sql
├── templates/bookings/{request-sent,confirm,manage,manage-request}.html
└── templates/providers/detail.html, provider/bookings.html, layout.html, identity/register.html
backend/src/test/java/hu/medicalappointment/booking/booking/integration/GuestBookingIntegrationTest.java
compose.yaml (mailpit), application.yml, application-dev.yml
```

**Structure Decision**: a meglévő moduláris csomagszerkezet; új modul nem kell.

## Complexity Tracking

Nincs indokolandó eltérés.
