---
description: "Task list: Vélemények a szakemberekről"
---

# Tasks: Vélemények a szakemberekről

**Input**: `specs/007-provider-reviews/`

**Tests**: kötelezők (constitution V).

Útvonal-rövidítés: `M/` = `backend/src/main/java/hu/medicalappointment/booking/`, `R/` = `backend/src/main/resources/`, `T/` = `backend/src/test/java/hu/medicalappointment/booking/`.

## Phase 1: Setup

- [X] T001 V15 migráció: `R/db/migration/V15__reviews.sql`

## Phase 2: Foundational

- [X] T002 [P] `M/review/domain/Review.java` és `M/review/infrastructure/ReviewJpaRepository.java` (nyilvános lista, összesítés, függő számláló, jogosultság-lekérdezés)
- [X] T003 [P] `M/review/infrastructure/ReviewEmailRenderer.java` (`REVIEW_CONFIRM`)

## Phase 3: US1 – Vélemény írása megerősítéssel (P1) 🎯 MVP

- [X] T004 [US1] `M/review/application/ReviewService.java`: `submit` (validáció, ≤3 függő, jogosultság → levél), `confirm` (aláírás, 48 óra, jogosultság újraellenőrzése, korábbi vélemény cseréje)
- [X] T005 [US1] `M/review/application/ReviewCleanup.java`: lejárt függő vélemények törlése
- [X] T006 [US1] `M/review/web/ReviewController.java` + sablonok `R/templates/reviews/submitted.html`, `confirm.html`; űrlap a `R/templates/providers/detail.html`-ben
- [X] T007 [US1] `SecurityConfiguration` (permitAll `/reviews/**`, `/providers/*/reviews`), `IdentityRateLimiter` (`/providers/{id}/reviews`)

## Phase 4: US2 – Megjelenítés (P1)

- [X] T008 [US2] `PublicProviderViewController`: összesítés és legutóbbi 20 vélemény a részletoldalon, összesítés a keresési kártyán; sablonok

## Phase 5: US3 – Moderálás (P2)

- [X] T009 [US3] `M/review/web/ProviderReviewController.java` + `R/templates/provider/reviews.html`; hivatkozás a szolgáltatói eszközök közé
- [X] T010 [US3] `M/review/web/OperatorReviewController.java` + `R/templates/operator/reviews.html`; menüpont a kezelőnek

## Phase 6: Tests & Polish

- [X] T011 `T/review/ReviewIntegrationTest.java`: jogosult/nem jogosult, semleges válasz, megerősítés, csere, 48 óra, hamis token, XSS-escape, jelentés idegen véleményre, elrejtés/átlag
- [X] T012 Meglévő WebMvc-tesztek igazítása (új függőségek), README, CLAUDE.md, hiánylista

## Dependencies

T001 → T002/T003 → T004 → T005–T007 → T008 → T009–T010 → T011–T012.
