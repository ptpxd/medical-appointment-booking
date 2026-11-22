# Tasks: Frontend és foglalási élmény

**Input**: Design documents from `specs/002-frontend-backend-integration/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/ui-flows.md`

**Tests**: A specifikáció nem kér külön tesztvezérelt munkafolyamatot vagy új tesztcsomagot; a végső ellenőrzés a meglévő Maven-tesztekkel és a `quickstart.md` elfogadási forgatókönyveivel történik.

**Organization**: A feladatok felhasználói történetenként vannak rendezve, hogy a főoldal/keresés, a páciens-foglalás és a szolgáltatói feladatok külön-külön ellenőrizhetők legyenek.

## Task format

`- [ ] Tnnn [P?] [USn?] Leírás és pontos fájlútvonal`

- `[P]`: más, befejezetlen feladattól függetlenül, külön fájlokon végezhető.
- `[US1]`, `[US2]`, `[US3]`: a specifikáció megfelelő user story-jához tartozó feladat.
- A Setup, Foundational és Polish szakasz feladatai nem kapnak story címkét.

## Phase 1: Setup

**Purpose**: Projekt inicializálása.

A Spring Boot projekt, Maven Wrapper, CSS/JavaScript erőforrások és tesztkörnyezet már létezik; új projektstruktúra vagy függőség nem szükséges.

---

## Phase 2: Foundational

**Purpose**: Közös elrendezés, stílus, jogosultság és publikus szolgáltatásadat biztosítása; ezek blokkolják a történetek felületi munkáját.

- [x] T001 [P] Készítsd el az újrafelhasználható magyar nyelvű fejlécet, navigációt és üzenethelyet a `backend/src/main/resources/templates/layout.html` fájlban.
- [x] T002 [P] Alakíts ki visszafogott tipográfiai hierarchiát, szín- és térközhasználatot, fókuszjelzéseket, valamint mobil elrendezést a `backend/src/main/resources/static/css/application.css` fájlban.
- [x] T003 [P] Védd a páciens HTML-útvonalakat PATIENT, a szolgáltatói HTML-útvonalakat PROVIDER szerepkörrel, és hagyd nyilvánosan elérhetőnek a keresési nézeteket a `backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/SecurityConfiguration.java` fájlban; őrizd meg a meglévő `/api/**` szabályokat.
- [x] T004 [P] Vezess be csak olvasó publikus szolgáltatáslekérdezést, amely kizárólag közzétett profilhoz tartozó szolgáltatásokat ad vissza a `backend/src/main/java/hu/medicalappointment/booking/catalog/application/PublicServiceCatalog.java` és `backend/src/main/java/hu/medicalappointment/booking/catalog/infrastructure/ServiceOfferingJpaRepository.java` fájlokban.

**Checkpoint**: A felhasználói történetek a közös elrendezésre, stílusra, szolgáltatáslekérdezésre és szerveroldali szerepkörvédelemre építhetnek.

---

## Phase 3: User Story 1 - Üdvözlő oldal és szolgáltatókeresés (Priority: P1)

**Goal**: A látogató az első oldalon megérti a szolgáltatás célját, és valós adatokkal kereshet szolgáltatót vagy szolgáltatást.

**Independent Test**: Kijelentkezett látogató megnyitja a kezdőoldalt, elindítja a keresést, valós találatot vagy megfelelő üres/hibaállapotot kap, és megnyit egy szolgáltatói részletet.

### Implementation for User Story 1

- [x] T005 [US1] Készítsd el a `/`, `/providers` és `/providers/{providerId}` HTML-útvonalakat és nézetmodelleket a `backend/src/main/java/hu/medicalappointment/booking/provider/web/PublicProviderViewController.java` fájlban; távolítsd el a gyökérútvonal ütköző kezelését a `backend/src/main/java/hu/medicalappointment/booking/provider/web/ProviderMapViewController.java` fájlból, a térképútvonal megtartásával, és a publikus adatokat a provider- és catalog-modulból töltsd be.
- [x] T006 [P] [US1] Készíts magyar üdvözlő kezdőoldalt, jól látható keresési CTA-val és visszafogott vizuális hierarchiával a `backend/src/main/resources/templates/home.html` fájlban.
- [x] T007 [P] [US1] Kösd a keresőmezőt és a találati listát a vezérlő valós provider/service adataihoz; jeleníts meg találat nélküli és keresési hibaállapotot a `backend/src/main/resources/templates/providers/search.html` fájlban.
- [x] T008 [P] [US1] Jelenítsd meg a közzétett szolgáltató nevét, leírását, címét és szolgáltatásait, továbbá továbblépést az időpontokhoz a `backend/src/main/resources/templates/providers/detail.html` fájlban.

**Checkpoint**: A látogató belépési pontja, keresése és szolgáltatói részlete önállóan működjön valós adatokkal.

---

## Phase 4: User Story 2 - Időpont kiválasztása és foglalása (Priority: P1)

**Goal**: A páciens valós szabad időpontot lát, foglal, és a tényleges eredményt visszaigazolásban és saját foglalásaiban ellenőrzi.

**Independent Test**: Tesztadatokkal egy bejelentkezett páciens a szolgáltató részletétől eljut egy szabad időpont foglalásáig, majd megtekinti a foglalását; konfliktus esetén nem jelenik meg hamis siker.

### Implementation for User Story 2

- [x] T009 [P] [US2] Egészítsd ki a szolgáltatói részlet nézetmodelljét szolgáltatáshoz tartozó nyitott időpontokkal és szolgáltatói helyi időzónával a `backend/src/main/java/hu/medicalappointment/booking/provider/web/PublicProviderViewController.java` fájlban.
- [x] T010 [P] [US2] Készíts páciens HTML-vezérlőt a saját foglalások, foglalás-létrehozás és foglalás-visszaigazolás útvonalaihoz; hívd a meglévő `CreateBookingService`-t, képezz idempotencia-kulcsot szerveroldalon, és kezeld a konfliktust sikeres visszajelzés nélkül a `backend/src/main/java/hu/medicalappointment/booking/booking/web/PatientBookingViewController.java` fájlban.
- [x] T011 [P] [US2] Készíts foglalás-visszaigazoló oldalt, amely kizárólag a létrejött foglalás valós állapotát és időpontját jeleníti meg a `backend/src/main/resources/templates/bookings/confirmation.html` fájlban.
- [x] T012 [P] [US2] Készíts saját foglalásokat megjelenítő oldalt, az üres és nem elérhető állapot egyértelmű kezelésével a `backend/src/main/resources/templates/bookings/mine.html` fájlban.
- [x] T013 [US2] Egészítsd ki a szolgáltatói részleteket szolgáltatásonkénti szabad időpontválasztással, foglalásküldéssel, üres időpontállapottal és foglalási hibaüzenettel a `backend/src/main/resources/templates/providers/detail.html` fájlban.
- [x] T014 [P] [US2] Kösd a térképnézetet a profil tényleges koordinátáihoz, hívd meg a meglévő térképrenderelőt, és tartsd meg a szöveges cím fallbacket a `backend/src/main/java/hu/medicalappointment/booking/provider/web/ProviderMapViewController.java`, `backend/src/main/resources/templates/providers/map.html` és `backend/src/main/resources/static/js/provider-map.js` fájlokban.
- [x] T015 [P] [US2] Készíts HTML-ajánlási útvonalat és sablont a meglévő ajánlási szolgáltatás adatainak és indoklásainak megjelenítésére a `backend/src/main/java/hu/medicalappointment/booking/recommendation/web/RecommendationViewController.java` és `backend/src/main/resources/templates/recommendations/index.html` fájlokban.

**Checkpoint**: A szabad időpont, foglalás, saját foglalás, ajánlás és térkép a backend tényleges állapotát tükrözi.

---

## Phase 5: User Story 3 - Szolgáltatói feladatok elérése (Priority: P2)

**Goal**: A szolgáltató szerepkörrel rendelkező felhasználó felületről kezeli a saját profilját, szolgáltatásait, elérhetőségeit és foglalásait.

**Independent Test**: Szolgáltatói tesztfelhasználó frissíti és közzéteszi a saját profilját, létrehoz szolgáltatást/elérhetőséget, majd ellenőrzi a nyilvános keresést; idegen profil módosítása sikertelen.

### Implementation for User Story 3

- [x] T016 [US3] Készíts szerepkörvédett szolgáltatói HTML-útvonalakat a profil, szolgáltatások, elérhetőségek és foglalások megtekintésére/módosítására; a meglévő alkalmazási szolgáltatásokat hívd, és a tulajdonost a bejelentkezett felhasználóból állapítsd meg a `backend/src/main/java/hu/medicalappointment/booking/provider/web/ProviderPortalViewController.java` fájlban.
- [x] T017 [P] [US3] Kösd a meglévő profil- és szolgáltatáskezelési űrlapokat a szolgáltatói vezérlő modelljéhez, jeleníts meg mentési és validációs visszajelzést a `backend/src/main/resources/templates/provider/profile-edit.html` és `backend/src/main/resources/templates/provider/services.html` fájlokban.
- [x] T018 [P] [US3] Kösd az elérhetőség- és foglaláskezelési nézeteket a szolgáltatói vezérlő modelljéhez, és jelenítsd meg a releváns üres/sikeres/hibás állapotokat a `backend/src/main/resources/templates/provider/availability.html` és `backend/src/main/resources/templates/provider/bookings.html` fájlokban.

**Checkpoint**: A szolgáltató csak a saját adatait kezeli, a módosítások visszajelzést kapnak, és a közzétett változás a nyilvános oldalon jelenik meg.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Egységes végső vizuális és működési ellenőrzés a fő útvonalakon.

- [x] T019 Finomítsd a közös stílust és fókusz-/töréspont-viselkedést, majd ellenőrizd a kezdőoldalt, keresést, foglalást és szolgáltatói nézeteket 360, 768 és 1280 képpontos szélességen a `backend/src/main/resources/static/css/application.css`, `backend/src/main/resources/templates/layout.html` és az érintett sablonok alapján.
- [x] T020 Futtasd a meglévő backendteszteket a `backend/mvnw.cmd` wrapperrel, és ellenőrizd a quickstart releváns útvonalait célzott MVC-tesztekkel; a Chrome-nézetet 360, 768 és 1280 képpont szélességen vizsgáld. A teljes tesztcsomag sikeres; a Docker-alapú concurrency teszt a nem elérhető Docker daemon miatt kimaradt.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Nincs inicializálási feladat; a projekt és a build már létezik.
- **Foundational (Phase 2)**: T001–T004 egymástól függetlenül indíthatók, és mind a három user story előtt szükségesek.
- **User Stories**: US1 a Foundational után; US2 és US3 US1 után következik. US2 és US3 egymással párhuzamosítható, ha US1 elkészült.
- **Polish (Phase 6)**: T019–T020 az összes kívánt user story után fut.

### User Story Dependencies

- **US1 (P1)**: T001–T004 után indul; nincs függősége más user storytól.
- **US2 (P1)**: T001–T004 és US1 után, mert az időpontválasztás a szolgáltatói részletoldalt bővíti.
- **US3 (P2)**: T001–T004 és US1 után; a közzétett adatok nyilvános megjelenését az US1 keresőoldalán ellenőrzi. Az US2-től nem függ.

### Parallel Opportunities

- Foundational: **T001, T002, T003, T004** külön fájlokon párhuzamosítható.
- US1: **T006, T007, T008** a T005 nézetmodell-szerződésének elkészülte után, külön sablonfájlokon párhuzamosítható.
- US2: **T009, T010, T014, T015** külön vezérlő/erőforrás-csoportokon párhuzamosítható; T011 és T012 a T010 után egymással párhuzamosítható.
- US3: **T017 és T018** a T016 nézetmodell-szerződésének elkészülte után külön sablonokon párhuzamosítható.
- A US2 és US3 fázisok a közös US1 útvonal után párhuzamosíthatók.

### Parallel Examples

```text
# Foundational feladatok (külön fájlok): T001, T002, T003, T004
# US1 oldalsablonok (T005 után): T006, T007, T008
# US2 független útvonalak (US1 után): T009, T010, T014, T015
# Foglalási sablonok (T010 után): T011, T012
# US3 nézetek (T016 után): T017, T018
```

## Implementation Strategy

### MVP First

1. Fejezd be a Foundational feladatokat.
2. Implementáld az US1-et: üdvözlő kezdőoldal, valós keresés és szolgáltatói részletek.
3. Állj meg, és ellenőrizd az US1 független tesztkritériumát.

### Incremental Delivery

1. **US1**: látogató fogadása és keresés (P1).
2. **US2**: valós időpont, foglalás, visszaigazolás, ajánlás és térkép (P1).
3. **US3**: szolgáltatói kezelőfelület és adatközzététel (P2).
4. Futtasd a quickstartot és a meglévő teszteket.

## Notes

- A `[P]` feladatok csak külön fájlok és megadott függőségek mellett párhuzamosíthatók.
- A story címke a `spec.md` user story-jához köt minden felületi feladatot.
- Új backend üzleti szabályt vagy adatbázis-entitást csak külön indokkal szabad bevezetni; a meglévő alkalmazási szolgáltatások az irányadók.

## Phase 7: Convergence

- [x] T021 Adj hozzá akadálymentes, látható betöltési/várakozási visszajelzést a keresési, foglalási, ajánlási és szolgáltatói műveletek elküldésekor; a felület ne jelezzen sikert a szerver válasza előtt, és a folyamatot `aria-live`/`aria-busy` jelölésekkel is tegye érzékelhetővé a kapcsolódó sablonokban és statikus klienskódban (FR-012; US2/AC6; partial).
- [x] T022 Biztosítsd a hosszú, szóköz nélküli szolgáltató- és szolgáltatásnevek, címek és leírások biztonságos tördelését; ellenőrizd a nyilvános keresési/részlet- és kezelőfelületi nézeteket keskeny viewporton is (FR-011; US1/AC4; Edge Cases; partial).
- [x] T023 Bővítsd a publikus, páciens-, szolgáltatói és ajánlási MVC-teszteket adatbázis-elérhetetlenségi (`DataAccessException`) esetekkel; ellenőrizd a megfelelő hibastátuszt és visszajelzést, valamint hogy a művelet nem jelenik meg sikeresként (FR-005; Constitution V; partial).
