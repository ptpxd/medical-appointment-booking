# Implementation Plan: Vélemények a szakemberekről

**Branch**: main (nem jött létre új ág) | **Date**: 2026-12-16 | **Spec**: [spec.md](spec.md)

## Summary

Új `review` modul. A beküldés `PENDING_EMAIL` állapotú véleményt hoz létre; megerősítő levél csak jogosult e-mail címre megy ki (megerősített, lezajlott foglalás a szakembernél), a válasz mindig azonos. A megerősítés a 006-ban bevezetett `EmailLinkSigner` (`REVIEW_CONFIRM` cél) és `email_outbox` infrastruktúrát használja. Megerősítéskor az ugyanattól az e-mail címtől származó korábbi vélemény törlődik, az új `PUBLISHED`. A szakember jelent, a kezelő elrejt/visszaállít. A részletoldal és a keresési kártya összesítést mutat.

## Technical Context

**Language/Version**: Java 21, Thymeleaf.
**Primary Dependencies**: meglévő Spring Boot; új függőség nincs.
**Storage**: PostgreSQL, V15 migráció (`review` tábla).
**Testing**: JUnit 5, MockMvc, Testcontainers PostgreSQL.
**Target Platform**: Java-szerver, böngésző.
**Project Type**: moduláris monolit.
**Performance Goals**: az összesítés egyetlen csoportosító lekérdezés a keresési listára.
**Constraints**: e-mail cím soha nem nyilvános; semleges válasz; megerősítés POST; a funkció a vendégfoglalás kapcsolójához kötött.
**Scale/Scope**: új modul, részletoldal, keresési kártya, szolgáltatói és kezelői oldal, rate limit.

## Constitution Check

- I–II: külön `review` modul (domain/application/infrastructure/web), egyértelmű felelősségek.
- III: a meglévő aláírás- és levélsor-infrastruktúra újrahasználata; nincs új tokenkezelés.
- IV: a kezelői oldal a `/operator/provider-approvals` mintáját követi; a rate limit a meglévő szűrőt bővíti.
- V: integrációs tesztek a jogosultságra, a megerősítésre, a cserére, a moderálásra és a XSS-escape-re.
- **Tervezés utáni kapu**: megfelel.

## Project Structure

### Documentation (this feature)

```text
specs/007-provider-reviews/ (spec, plan, research, data-model, contracts/review-web.md, quickstart, checklists, tasks)
```

### Source Code

```text
backend/src/main/java/hu/medicalappointment/booking/review/
├── domain/Review.java
├── infrastructure/ReviewJpaRepository.java, ReviewEmailRenderer.java
├── application/ReviewService.java, ReviewCleanup.java
└── web/ReviewController.java, ProviderReviewController.java, OperatorReviewController.java
backend/src/main/resources/db/migration/V15__reviews.sql
backend/src/main/resources/templates/reviews/{submitted,confirm}.html, provider/reviews.html, operator/reviews.html
backend/src/main/resources/templates/providers/detail.html, providers/search.html, layout.html, provider/profile-edit.html
backend/src/test/java/hu/medicalappointment/booking/review/ReviewIntegrationTest.java
```

**Structure Decision**: új `review` csomag a meglévő réteges mintával.

## Complexity Tracking

Nincs indokolandó eltérés.
