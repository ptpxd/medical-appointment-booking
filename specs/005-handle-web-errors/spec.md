# Feature Specification: Érthető webes hibák és jogosultsági navigáció

**Feature Branch**: Nincs létrehozva

**Created**: 2026-12-16

**Status**: Draft

**Input**: A felhasználó két jogosultsági hibánál alapértelmezett hibaoldalt tapasztalt, és a hasonló helyzetek kezelését kérte.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Érthető jogosultsági elutasítás (Priority: P1)

A bejelentkezett felhasználó érthető visszajelzést és biztonságos továbblépést kap, ha olyan oldalra jut, amelyhez nincs jogosultsága.

**Why this priority**: A nyers hibaoldal nem magyarázza el a helyzetet, és félrevezető lehet.

**Independent Test**: Eltérő szerepkörű fiókkal a foglalások és a szolgáltatói jogosultság oldala közvetlenül megnyitható úgy, hogy hozzáférés helyett érthető elutasítás látható.

**Acceptance Scenarios**:

1. **Given** egy nem páciens jogosultságú bejelentkezett felhasználó, **When** megnyitja a saját foglalások vagy a szolgáltatói jogosultság oldalát, **Then** a hozzáférés tiltott marad, és magyar nyelvű, az alkalmazáshoz illeszkedő magyarázat és továbblépés jelenik meg.
2. **Given** egy kijelentkezett látogató, **When** bejelentkezést igénylő oldalt nyit meg, **Then** a meglévő bejelentkezési folyamatra jut.
3. **Given** egy jogosult felhasználó, **When** a saját oldalát megnyitja, **Then** azt a korábbi működés szerint használhatja.

### User Story 2 - Szerepkörhöz illő navigáció (Priority: P2)

A látogató a számára releváns navigációs lehetőségeket látja, és megtalálja a bejelentkezést vagy kijelentkezést.

**Why this priority**: A nem használható menüpontok félreértést és szükségtelen hibákat okoznak.

**Independent Test**: Vendégként, páciensként, szolgáltatóként és kezelőként összehasonlíthatóak a navigációban elérhető műveletek.

**Acceptance Scenarios**:

1. **Given** bármely szerepkör, **When** a navigáció megjelenik, **Then** a védett műveletek közül csak az adott szerepkör számára elérhető hivatkozások láthatók.
2. **Given** kijelentkezett vagy bejelentkezett állapot, **When** a navigáció megjelenik, **Then** az állapotnak megfelelő belépési vagy kilépési lehetőség látható.

### User Story 3 - Biztonságos általános hibaoldal (Priority: P2)

A felhasználó nem létező oldal vagy váratlan hiba esetén sem találkozik nyers rendszerhibaoldallal.

**Why this priority**: Az alkalmazás más hibái esetén is szükséges az érthető, biztonságos visszajelzés.

**Independent Test**: Nem létező oldal és ellenőrzött váratlan hiba esetén a megfelelő hibaállapot és biztonságos navigáció jelenik meg.

**Acceptance Scenarios**:

1. **Given** nem létező oldal, **When** a látogató megnyitja, **Then** érthető hiányzóoldal-jelzést kap, és visszajuthat a főoldalra.
2. **Given** váratlan kiszolgálóhiba, **When** a válasz megjelenik, **Then** általános, nem érzékeny hibajelzést kap, nem hamis sikerüzenetet.
3. **Given** gépi felület hívása, **When** hiba történik, **Then** a meglévő gépi hibaszerződés és státusz nem változik weboldallá.

### Edge Cases

- Lejárt munkamenet vagy közvetlenül megadott, szerepkörhöz kötött hivatkozás.
- Hibás vagy hiányzó űrlapvédelmi token, valamint idegen erőforrás.
- Nem létező oldal, átmeneti szolgáltatáshiba és váratlan szerverhiba.
- A hibaoldal megjelenítése közben fellépő hiba; részletes belső adatok nem kerülhetnek a felhasználó elé.
- Mobil, közepes és széles nézet; billentyűzetes navigáció.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A rendszer MUST a jogosulatlan webes hozzáférést érthető magyar magyarázattal és biztonságos továbblépéssel jelezze.
- **FR-002**: A szerepkörök, erőforrás-tulajdonosi ellenőrzések és űrlapvédelem MUST változatlanul érvényesüljenek; a tiltott művelet MUST NOT hajtódjon végre.
- **FR-003**: A kijelentkezett látogató védett weboldal elérésekor MUST a meglévő bejelentkezési folyamatra jusson.
- **FR-004**: A navigáció MUST a tényleges bejelentkezési állapothoz és szerepkörhöz illő lehetőségeket jelenítse meg, a nyilvános tartalom elérhetőségét megőrizve.
- **FR-005**: A nem létező weboldal és a váratlan webes hiba MUST az alkalmazáshoz illő, magyar nyelvű és visszanavigálást biztosító oldalt jelenítsen meg.
- **FR-006**: A felhasználónak megjelenő hiba MUST NOT tartalmazzon belső kivételrészletet, titkot vagy más felhasználó adatát; a hiba MUST NOT jelenjen meg sikeres eredményként.
- **FR-007**: A gépi felület meglévő hibastátuszai és válaszformái MUST megmaradjanak; hitelesítés nélküli gépi kérés ne kapjon bejelentkezési oldalt.
- **FR-008**: Az érintett hibaoldalak és navigáció MUST billentyűzettel, 360, 768 és 1280 képpontos nézetben használhatók legyenek.
- **FR-009**: A módosításokat jogosult és jogosulatlan felhasználókat, hibakódokat, űrlapvédelmet, gépi válaszokat és a tényleges webes megjelenést vizsgáló ellenőrzések MUST támasszák alá.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A két bemutatott jogosultsági helyzet és a vizsgált további jogosulatlan webes kérések 100%-a értelmezhető hibajelzést ad és nem enged hozzáférést.
- **SC-002**: A vizsgált vendég-, páciens-, szolgáltatói és kezelői navigációk 100%-ában a megjelenített védett hivatkozások megfelelnek a szerepkörnek.
- **SC-003**: A vizsgált hiányzó oldalak és váratlan hibák 100%-án a felhasználó vissza tud jutni a főoldalra, belső hibadetailok megjelenítése nélkül.
- **SC-004**: A vizsgált három képernyőszélességen a hibaoldalak nem okoznak vízszintes túlcsordulást, és a továbblépés billentyűzettel elérhető.
- **SC-005**: A releváns gépi és webes regressziós ellenőrzések mind sikeresek; a tiltott hozzáférések válaszstátusza nem válik sikeressé.

## Assumptions

- A képeken a bejelentkezett fiók szerepköre nem ismert; a 403 okát ezért a rendszer ellenőrzésével kell meghatározni, nem feltételezéssel.
- A szerepköröket és az üzleti jogosultságokat nem bővítjük a kényelmesebb navigáció érdekében.
- A meglévő, célzott üzleti és validációs hibaüzeneteket meg kell őrizni; a módosítás nem jelent teljes akadálymentességi auditot.
