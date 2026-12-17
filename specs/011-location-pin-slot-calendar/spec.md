# Feature Specification: Pontos rendelőhely és naptáras időpontválasztó

**Feature Branch**: `011-location-pin-slot-calendar`
**Created**: 2026-12-17
**Status**: Draft
**Input**: „A cím a térképen nem oda mutat, ahova kellene. Az időpontfoglaláshoz legyen egy naptár, ahol ki lehet választani a napot, és kilistázza óránként, mely időpontok szabadok; a naptáron jelezze, hány szabad időpont van az egyes napokon. A tesztrendelők nevei legyenek nyilvánvalóan fiktívek.”
Döntések (2026-12-17): a pontos hely **a szolgáltató által a térképen elhelyezett jelölő** (külső geokódoló nélkül); a naptár **az alkalmazásban és a weboldalon** is.

## User Scenarios & Testing *(mandatory)*

### User Story 1 – A szolgáltató megjelöli a rendelő pontos helyét (Priority: P1)

A szolgáltató a profil szerkesztésekor a térképen a rendelő épületére kattint (vagy a jelölőt húzza); mentés után a nyilvános térkép és az ajánlás távolsága ezt a helyet használja.

**Independent Test**: A portálon jelölő elhelyezése → mentés → a nyilvános térkép a jelölt pontot mutatja; a jelölő törlése → a térkép a település környékét mutatja, „pontos hely nincs megadva” felirattal.

**Acceptance Scenarios**:
1. **Given** település kiválasztva, **When** a szolgáltató a térképre kattint és ment, **Then** a profil helye a kattintott pont, „pontosnak” jelölve.
2. **Given** a jelölő a kiválasztott településtől 25 km-nél messzebb van, **When** ment, **Then** érthető hibaüzenet jelenik meg, és a profil nem változik.
3. **Given** nincs jelölő, **When** ment, **Then** a hely a település középpontja, „nem pontos” jelöléssel (a korábbi viselkedés).
4. **Given** a szolgáltató másik települést választ és nem jelöl új helyet, **When** ment, **Then** a régi, túl távoli jelölő nem marad meg csendben (vagy hibát kap, vagy törli a jelölőt).

### User Story 2 – A páciens látja, mennyire pontos a hely (Priority: P1)

**Acceptance Scenarios**:
1. **Given** pontos hely, **Then** a webes térkép közelről mutatja a jelölőt; az alkalmazás „Megnyitás térképen” gombja a pontot nyitja meg.
2. **Given** nem pontos hely, **Then** a webes térkép a település környékét mutatja jelölő helyett körrel és „A rendelő pontos helye nincs megjelölve; a térkép a település környékét mutatja.” szöveggel; az alkalmazás a címre keres a térképen („Cím keresése a térképen”).

### User Story 3 – Naptáras időpontválasztás (Priority: P1)

A páciens a kiválasztott szolgáltatás szabad időpontjait havi naptárban látja; minden napon látszik a szabad időpontok száma; egy napra koppintva az aznapi időpontok óránként csoportosítva jelennek meg, és egyet kiválaszthat.

**Independent Test**: Adatlap → naptár (az első szabad nap kiválasztva) → másik nap → óránkénti lista → időpont → foglalási űrlap; weben és az alkalmazásban.

**Acceptance Scenarios**:
1. **Given** szabad időpontok több napon, **Then** a naptár a legkorábbi szabad nap hónapját mutatja, minden napnál a szabad időpontok számával; a szabad időpont nélküli és a múltbeli napok nem választhatók.
2. **When** a páciens kiválaszt egy napot, **Then** az aznapi időpontok órák szerint csoportosítva („09:00–10:00”) jelennek meg, időrendben.
3. **When** hónapot vált, **Then** csak azok a hónapok érhetők el, amelyekben (vagy amelyek előtt-után) szabad időpont van; a navigáció nem fut végtelen üres hónapokba.
4. Az alkalmazásban ugyanez a választó jelenik meg az időpont-módosításnál is.
5. Weben a naptár JavaScript nélkül is működik (hivatkozások), a foglalási űrlap csak a kiválasztott nap időpontjait kínálja.

### Edge Cases

- Nincs szabad időpont: a naptár helyett „Ehhez a szolgáltatáshoz jelenleg nincs szabad jövőbeli időpont.”
- Kikapcsolt online foglalás: a naptár tájékoztatásként látszik, időpont nem választható.
- Érvénytelen `day`/`month` paraméter a webes címben: figyelmen kívül marad, az első szabad nap jelenik meg.
- Felolvasó: minden nap címkéje tartalmazza a dátumot és a szabad időpontok számát.

## Requirements *(mandatory)*

- **FR-001**: A szolgáltató MUST tudjon a profil szerkesztésekor térképen pontos helyet megjelölni és a jelölést törölni; külső geokódoló szolgáltatás nélkül.
- **FR-002**: A rendszer MUST elutasítsa a kiválasztott település középpontjától 25 km-nél távolabbi jelölőt, érthető magyar üzenettel.
- **FR-003**: A profil MUST tárolja, hogy a hely pontos-e; jelölő nélkül a település középpontja, „nem pontos” jelöléssel.
- **FR-004**: A nyilvános webes térkép és az alkalmazás MUST megkülönböztesse a pontos és a közelítő helyet (FR US2).
- **FR-005**: A gépi felület (`PublicProviderView`) MUST adja ki a `locationPrecise` mezőt.
- **FR-006**: Az időpontválasztó a weben és az alkalmazásban MUST havi naptár legyen napi szabadidőpont-számmal és óránként csoportosított napi listával (US3).
- **FR-007**: A meglévő viselkedés (foglalás, idempotencia, ütközéskezelés, módosítás) MUST változatlan maradjon.
- **FR-008**: A tesztrendelők (`scripts/seed-dev-providers.sql`) nevei és utcái MUST nyilvánvalóan fiktívek legyenek.

## Success Criteria *(mandatory)*

- **SC-001**: Megjelölt rendelőnél a nyilvános térkép jelölője a szolgáltató által megjelölt ponton van (eltérés 0).
- **SC-002**: A páciens egy adott napi szabad időpontot legfeljebb 3 érintéssel/kattintással kiválaszt az adatlapról.
- **SC-003**: A meglévő automatikus ellenőrzések és az új tesztek mind sikeresek.

## Assumptions

- A meglévő rendelők „nem pontos” állapotban maradnak, amíg a szolgáltató nem jelöl helyet.
- A tesztrendelők fiktív utcái miatt „nem pontos” helyűek.
- A naptár a szolgáltatás összes jövőbeli szabad időpontját mutatja (a meglévő lekérdezés szerint).
