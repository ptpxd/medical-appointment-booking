# Feature Specification: Fejlesztői belépés és használati útmutató

**Feature Branch**: N/A
**Created**: 2026-12-11
**Status**: Draft
**Input**: Működő fejlesztői belépés és a README-ben minden fül céljának és működésének bemutatása.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Fejlesztői belépés (Priority: P1)

A helyi fejlesztő páciensként és szolgáltatóként is be tud jelentkezni, hogy kipróbálja a megfelelő védett funkciókat.

**Why this priority**: Belépés nélkül a védett nézetek nem próbálhatók ki.

**Independent Test**: Fejlesztői módban külön-külön belépés mindkét szerepkörrel és a saját oldal megnyitása.

**Acceptance Scenarios**:

1. **Given** a fejlesztői mód aktív, **When** a fejlesztő az ismertetett páciensfiókkal belép, **Then** eléri a saját foglalásait.
2. **Given** a fejlesztői mód aktív, **When** a fejlesztő az ismertetett szolgáltatói fiókkal belép, **Then** eléri a szolgáltatói kezelőoldalakat.
3. **Given** egy bejelentkezett felhasználó, **When** másik szerepkör védett oldalát próbálja elérni, **Then** a rendszer megtagadja a hozzáférést.
4. **Given** a fejlesztői mód nem aktív, **When** valaki fejlesztői fiókkal próbál belépni, **Then** a fejlesztői belépés nem engedélyezett.

### User Story 2 - Áttekinthető használati útmutató (Priority: P2)

A felhasználó a README alapján el tudja indítani az alkalmazást, és megérti a navigációs fülek célját, a szükséges szerepkört és az elérhető műveleteket.

**Why this priority**: A kipróbálhatósághoz a belépési mód és a felület ismertetése is szükséges.

**Independent Test**: Az útmutató alapján az olvasó megtalálja az összes fő navigációs elemet és szolgáltatói aloldalt, valamint azok hozzáférési feltételeit.

**Acceptance Scenarios**:

1. **Given** egy új fejlesztő, **When** követi a helyi indítási és belépési útmutatót, **Then** megtalálja a két szerepkörhöz szükséges lépéseket.
2. **Given** a fő navigáció vagy a szolgáltatói kezelőfelület egyik füle, **When** az olvasó megnézi az útmutatót, **Then** megtalálja a célját, működését és szükséges jogosultságát.

### Edge Cases

- Hibás jelszó vagy ismeretlen fiók esetén nem történhet sikeres belépés.
- A fejlesztői adatbázisban már lehetnek felhasználók, köztük a fejlesztői fiókok.
- A megfelelő szerepkör nélküli hozzáférés nem engedélyezett, kijelentkezés után a védett oldalak újbóli belépést igényelnek.
- Az üres adatbázisban a keresés, ajánlás vagy foglalás üres eredményt adhat; az útmutató nem ígér mintafoglalásokat.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A fejlesztői mód biztosítson dokumentált, működő páciens- és szolgáltatói belépést.
- **FR-002**: A fejlesztői hozzáférés kizárólag kifejezetten aktivált fejlesztői módban működjön.
- **FR-003**: A belépés a meglévő szerepkör- és tulajdonosi jogosultságokat tartsa meg; hibás adatokkal a belépés sikertelen legyen.
- **FR-004**: A fejlesztői fiókok meglévő más felhasználók mellett és ismételt indítás után is használhatók legyenek anélkül, hogy más fiókok módosulnának.
- **FR-005**: A README írja le az előfeltételeket, indítást, a fejlesztői mód és a belépés lépéseit, a kijelentkezést és a fejlesztői fiókok korlátait.
- **FR-006**: A README ismertesse minden fő navigációs fül és szolgáltatói aloldal célját, tényleges működését és jogosultsági feltételeit.
- **FR-007**: A nyilvános nézetek és a nem fejlesztői működés meglévő jogosultsági szabályai változatlanok maradjanak.

### Key Entities

- **Fejlesztői fiók**: Kizárólag fejlesztői használatra szolgáló, páciens vagy szolgáltató szerepkörű tesztazonosság.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Mindkét dokumentált fejlesztői szerepkörrel sikeres belépés és saját védett nézet érhető el.
- **SC-002**: A két szerepkör közötti jogosulatlan hozzáférés és a hibás jelszó minden ellenőrzött esetben megtagadott.
- **SC-003**: A fejlesztői módon kívüli minden ellenőrzött próbálkozásnál sikertelen a fejlesztői belépés.
- **SC-004**: A README a fő navigáció és a szolgáltatói aloldalak 100%-át lefedi.

## Assumptions

- A fejlesztői fiókok helyi tesztelésre valók, nem éles környezetbe.
- A meglévő bejelentkezés és jogosultsági modell marad az alap; regisztráció és éles identitáskezelés nem része a kérésnek.
- A mintafiókok létrehozása nem jelent automatikus mintaorvost vagy foglalható időpontot.
