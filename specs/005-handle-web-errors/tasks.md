# Tasks: Érthető webes hibák és jogosultsági navigáció

**Input**: [spec.md](spec.md), [plan.md](plan.md), [research.md](research.md), [contracts/web-errors.md](contracts/web-errors.md)

## Phase 1: Setup

- [X] T001 Ellenőrizd a meglévő `backend/pom.xml`, Security és sablon mintákat, a Java/Docker környezetet és a specifikáció minőségi ellenőrzőlistáját.

## Phase 2: Foundational

- [X] T002 Vizsgáld meg és dokumentáld a képen látható útvonalak jogosultságát és a HTML/API hibadispatch különbségét a `specs/005-handle-web-errors/research.md` fájlban.

## Phase 3: US1 - Érthető jogosultsági elutasítás (P1)

**Önálló teszt**: eltérő szerepkörrel mindkét képen látott útvonal tényleges HTTP 403-at és magyar oldalt ad; vendég átirányítódik, páciens hozzáfér.

- [X] T003 [US1] Írj bukó valós HTTP-s jogosultsági, CSRF- és API-regressziós teszteket a `backend/src/test/java/hu/medicalappointment/booking/identity/infrastructure/WebErrorIntegrationTest.java` fájlban.
- [X] T004 [US1] Készíts státuszt megőrző 403-as HTML-hibaoldalt a `backend/src/main/resources/templates/error/403.html` és szükséges biztonsági konfiguráció segítségével.

## Phase 4: US2 - Szerepkörhöz illő navigáció (P2)

**Önálló teszt**: vendég, páciens, szolgáltató és kezelő oldalain csak a megfelelő védett navigáció és be- vagy kijelentkezés látszik.

- [X] T005 [US2] Írj bukó szerepkörös menüteszteket a `backend/src/test/java/hu/medicalappointment/booking/identity/infrastructure/WebErrorIntegrationTest.java` fájlban.
- [X] T006 [US2] Adj hitelesítési állapotra és szerepkörre építő közös nézetadatokat a `backend/src/main/java/hu/medicalappointment/booking/common/web/` területen, és módosítsd a `backend/src/main/resources/templates/layout.html` menüjét.

## Phase 5: US3 - Biztonságos általános hibaoldal (P2)

**Önálló teszt**: tényleges HTTP-n 404 és ellenőrzött 500 magyar, biztonságos oldalt és helyes státuszt ad, az API-válasz nem HTML.

- [X] T007 [US3] Írj bukó 404/500 és API hibatestet vizsgáló valós HTTP-teszteket a `backend/src/test/java/hu/medicalappointment/booking/identity/infrastructure/WebErrorIntegrationTest.java` fájlban.
- [X] T008 [US3] Adj biztonságos általános, 404-es és 5xx-es HTML-sablonokat a `backend/src/main/resources/templates/error/` területen, változatlan API-hibákkal.

## Phase 6: Polish & Cross-Cutting Concerns

- [X] T009 Egészítsd ki a `backend/src/test/js/browser-journey.js` és `backend/src/test/java/hu/medicalappointment/booking/booking/integration/BrowserJourneyCheck.java` próbát 403/404 billentyűzetes és 360/768/1280 px ellenőrzéssel.
- [X] T010 Futtasd az érintett és a teljes Maven-, valamint a böngészős regressziót; dokumentáld a parancsokat, eredményeket és korlátokat a `specs/005-handle-web-errors/quickstart.md` fájlban.

## Dependencies & Execution Order

T001 → T002 → US1 (T003–T004) → US2 (T005–T006) → US3 (T007–T008) → T009–T010. A tesztfeladatok megelőzik a hozzájuk tartozó implementációt; a közös tesztfájl miatt ezek sorosak.

## Parallel Opportunities

Az eltérő sablonok előkészítése és a böngészőteszt tervezése külön dolgozható fel, de az azonos teszt- és layoutfájlokat érintő módosítások sorosak.

## Implementation Strategy

Először a képen látott jogosultsági hibák adják az önálló MVP-t; ezután a navigáció és az általános hibák, végül a tényleges böngésző- és API-regresszió következik. A gépi és webes szerződés egyszerre megőrzendő.

## Phase 7: Convergence

- [X] T011 A `backend/src/main/java/hu/medicalappointment/booking/common/web/ApiExceptionHandler.java` és a valós HTTP-s tesztek segítségével kezeld a webes tulajdonosi `SecurityException` elutasításokat magyar 403-as oldallal, a gépi válasz változatlanul hagyásával, FR-001 és FR-007 szerint (partial).
