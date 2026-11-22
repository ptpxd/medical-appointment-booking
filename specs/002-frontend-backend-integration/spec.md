# Feature Specification: Frontend és foglalási élmény
**Feature Branch**: `N/A` (nem futott branch-létrehozó hook)

**Created**: 2026-11-22

**Status**: Draft

**Input**: User description: "Szeretném, hogy a frontend összekötnéd a backend -el, valamint térképezd fel a programot és nézd meg, hogy mi hiányzik. Ha megyek az oldalra fogadjon a felület. Ne nagyon nézzen ki a frontend design AI slopnak, köszönöm. De normálisan nézzen ki."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Üdvözlő oldal és szolgáltatókeresés (Priority: P1)

Az oldalra érkező látogató rögtön érti, hogy az alkalmazásban orvost és szabad időpontot kereshet, majd könnyen elindítja a keresést és áttekintheti a közzétett szolgáltatókat.

**Why this priority**: A látogatónak már az első oldalon világos értéket és következő lépést kell kapnia; enélkül nem tudja felfedezni a foglalási szolgáltatást.

**Independent Test**: Kijelentkezett látogató megnyitja a kezdőoldalt, elindítja a szolgáltatókeresést, és megnyit egy találatot.

**Acceptance Scenarios**:

1. **Given** a látogató megnyitja az alkalmazás kezdőoldalát, **When** az oldal betöltődik, **Then** rövid, magyar nyelvű üdvözlés, a szolgáltatás célja és egy jól felismerhető keresési/foglalási lehetőség fogadja.
2. **Given** legalább egy közzétett szolgáltató elérhető, **When** a látogató keres vagy böngészi a találatokat, **Then** valós szolgáltatói adatok alapján látja a találatokat, és meg tudja nyitni a részleteket.
3. **Given** nincs közzétett találat vagy a keresés nem ér el adatot, **When** a látogató keres, **Then** a felület egyértelmű üres vagy hibás állapotot mutat, és felkínálja a továbblépés vagy újrapróbálás lehetőségét.
4. **Given** a látogató kis képernyőn vagy billentyűzettel használja az oldalt, **When** a keresést és a fő navigációt kezeli, **Then** a tartalom olvasható marad, nincs vízszintes görgetés, és minden vezérlő elérhető logikus sorrendben.
5. **Given** a látogató a kezdőoldalról másik fő nézetre lép, **When** megnyitja azt, **Then** a vizuális hierarchia és navigáció következetes marad, a fő teendő pedig egyértelműen felismerhető.

---

### User Story 2 - Időpont kiválasztása és foglalása (Priority: P1)

A páciens a szolgáltató és a szolgáltatás részleteiből ténylegesen szabad időpontot választ, elküldi a foglalást, majd ellenőrzi a visszaigazolást és a foglalásait.

**Why this priority**: A backend meglévő foglalási képessége csak akkor hasznos a páciensnek, ha a teljes folyamat a felületről elérhető és megbízhatóan visszajelzi az eredményt.

**Independent Test**: Bejelentkezett páciens egy szabad időpont kiválasztásától a megerősített foglalás és a saját foglalások megtekintéséig végigviszi a folyamatot.

**Acceptance Scenarios**:

1. **Given** egy közzétett szolgáltatóhoz tartozik kiválasztott szolgáltatás és szabad időpont, **When** a páciens megnyitja a részleteket, **Then** a felület az aktuális elérhetőséget és a szolgáltató helyét jeleníti meg, térképes vagy használható szöveges formában.
2. **Given** a páciens be van jelentkezve és az időpont még szabad, **When** a páciens megerősíti a foglalást, **Then** a foglalás létrejön, és a felület a backend által visszaigazolt időpontot és állapotot mutatja.
3. **Given** az időpontot időközben más foglalta le vagy a kérés sikertelen, **When** a páciens elküldi a foglalást, **Then** a felület nem jelez sikeres foglalást, közli a problémát, és lehetőséget ad másik időpont keresésére.
4. **Given** a páciensnek már vannak foglalásai, **When** megnyitja a foglalásait, **Then** azok valós, aktuális állapotát és időpontadatait látja.
5. **Given** a páciens ajánlott időpontokat vagy térképes tájékozódást választ, **When** az adott nézet megnyílik, **Then** az ajánlások és helyadatok a tényleges backend-adatokat tükrözik; hiányzó helyadatnál a cím szövegesen elérhető.
6. **Given** keresés, foglalás vagy szolgáltatói adatmentés van folyamatban, **When** az eredmény megérkezik, **Then** a folyamatjelzés a tényleges sikeres, üres vagy hibás eredménynek megfelelő visszajelzésre vált.

---

### User Story 3 - Szolgáltatói feladatok elérése (Priority: P2)

A szolgáltató bejelentkezés után eléri profilja, szolgáltatásai, elérhetőségei és foglalásai kezelését, és a közzétett adatai megjelennek a páciens számára.

**Why this priority**: A keresés és foglalás naprakész szolgáltatói adatoktól függ; a szolgáltatónak a már meglévő kezelési lehetőségekhez használható felületi útvonalra van szüksége.

**Independent Test**: Szolgáltatói felhasználó frissíti profilját vagy elérhetőségét, majd ellenőrzi, hogy a közzétett változás a nyilvános oldalon is megjelenik.

**Acceptance Scenarios**:

1. **Given** szolgáltatói szerepkörrel bejelentkezett felhasználó, **When** megnyitja a kezelőfelületet, **Then** eléri a profil, szolgáltatások, elérhetőségek és foglalások számára engedélyezett nézeteit.
2. **Given** a szolgáltató módosítja vagy közzéteszi az adatait, **When** a művelet sikeres, **Then** a felület ezt visszaigazolja, és a nyilvános keresés a közzétett adatokat mutatja.
3. **Given** a felhasználó nem rendelkezik az adott művelethez szükséges szerepkörrel, **When** megpróbálja elérni azt, **Then** a rendszer megtagadja a műveletet, és nem jelenít meg megtévesztő sikerállapotot.

### Edge Cases

- Nincs közzétett szolgáltató, szolgáltatás vagy foglalható időpont.
- A backend vagy a hálózati kapcsolat egy keresés, foglalás vagy adatmentés közben nem elérhető.
- Egy időpont a kiválasztás és a foglalás elküldése között foglalttá válik.
- A páciens nincs bejelentkezve, vagy a felhasználó nem a megfelelő szerepkörrel próbál műveletet végezni.
- A szolgáltató címe hiányzik, a térképszolgáltatás nem töltődik be, vagy a térképi koordináták nem használhatók.
- Hosszú szolgáltatói vagy szolgáltatásnevek, illetve kis képernyőméret esetén is olvasható és kezelhető marad a felület.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A kezdőoldal MUST üdvözölje a látogatót, röviden mutassa be az időpontfoglalás célját, és egyértelmű első lépést kínáljon a szolgáltatók vagy szolgáltatások felfedezéséhez.
- **FR-002**: A látogató MUST tudjon közzétett szolgáltatók és szolgáltatások között böngészni vagy keresni, és MUST valós, naprakész adatokat lásson.
- **FR-003**: A szolgáltató részletei MUST kapcsolják össze a nyilvános szolgáltatási adatokat, a ténylegesen elérhető időpontokat és a helyszín adatait.
- **FR-004**: A páciens MUST tudjon elérhető időpontot kiválasztani, foglalást elküldeni, és a foglalás eredményét a tényleges feldolgozási eredmény alapján megtekinteni.
- **FR-005**: A felület MUST egyértelműen kezelje a foglalási ütközést, a bejelentkezés hiányát, az üres találatokat és a backend elérhetetlenségét; sikertelen vagy bizonytalan műveletet MUST ne mutasson sikeresként.
- **FR-006**: A páciens MUST elérje saját foglalásainak listáját, és lássa azok aktuális állapotát, időpontját és a hozzájuk tartozó szolgáltatói információt.
- **FR-007**: A páciens MUST elérje az időpont-ajánlást és a szolgáltatói helyszín térképes megjelenítését, a térkép hibája vagy hiányzó helyadat esetén pedig MUST megkapja a használható szöveges címet vagy a hiány okáról szóló jelzést.
- **FR-008**: A szolgáltató MUST a szerepkörének megfelelő felületről kezelhesse profilját, szolgáltatásait, elérhetőségeit és foglalásait, és MUST egyértelmű visszajelzést kapjon a műveletekről.
- **FR-009**: A nyilvános és bejelentkezést igénylő felületi műveletek MUST a megfelelő jogosultsággal legyenek elérhetők; a felület és a rendszer MUST ne engedélyezzen szerepkörön kívüli műveletet.
- **FR-010**: A felület MUST magyar nyelven, következetes navigációval és egységes vizuális hierarchiával jelenjen meg; a visszafogott, jól olvasható egészségügyi szolgáltatási megjelenés MUST a használhatóságot szolgálja, ne dekoratív, ismétlődő sablonelemekre épüljön.
- **FR-011**: A fő felhasználói folyamatok MUST mobilon és asztali képernyőn is kezelhetők legyenek, és a lényeges navigáció, keresés, időpontválasztás és visszajelzés MUST billentyűzettel is elérhető legyen.
- **FR-012**: A felhasználó MUST minden backend-adatot igénylő műveletnél lássa a betöltési, sikeres, üres vagy hibás állapotot, és az állapotnak MUST meg kell felelnie az aktuális adatnak.

### Key Entities *(include if feature involves data)*

- **Látogató/páciens**: A nyilvános keresést használó vagy foglalást végző személy; a foglalási műveletekhez a szükséges jogosultsággal rendelkezik.
- **Szolgáltatói profil**: A közzétett szolgáltató bemutatkozása, elérhetősége, címe és helyadatai.
- **Szolgáltatás**: A szolgáltató által nyújtott, foglaláshoz választható ellátás.
- **Elérhetőség**: Egy szolgáltatáshoz tartozó, foglalható időpont.
- **Foglalás**: A páciens és a szolgáltatás közötti rögzített időpont, annak tényleges állapotával.
- **Ajánlás**: A keresési feltételek alapján megjelenített szolgáltató- és időpontlehetőség, valós elérhetőségi adatokkal.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A kezdőoldalra érkező látogatók 100%-a az első képernyőn látja, hogy mire szolgál az alkalmazás, és hogyan indíthat keresést vagy foglalást.
- **SC-002**: Használhatósági próbán a résztvevők legalább 90%-a segítség nélkül eljut a szolgáltatókereséstől egy ténylegesen szabad időpont megtekintéséig.
- **SC-003**: Érvényes bejelentkezés és szabad időpont esetén a résztvevők legalább 90%-a három percen belül befejez egy egyszerű foglalást.
- **SC-004**: Minden ellenőrzött foglalási ütközés és backend-hiba esetén a felület egyértelmű hibajelzést ad, és egyetlen esetben sem jelez vissza nem igazolt foglalási sikert.
- **SC-005**: A fő keresési, foglalási és szolgáltatói folyamatok 360, 768 és 1280 képpontos nézetben vízszintes görgetés nélkül használhatók.
- **SC-006**: Öt használhatósági ellenőrzésből legalább négy résztvevő egyértelműnek és vizuálisan következetesnek értékeli a főoldalt, valamint segítség nélkül azonosítja a következő lépést.

## Assumptions

- Az alkalmazás elsődleges nyelve magyar.
- A fejlesztés a jelenlegi alkalmazásban meglévő backend-képességeket használja; nem cél egy külön termék vagy új, párhuzamos üzleti folyamat létrehozása.
- A meglévő páciens- és szolgáltatói bejelentkezési, jogosultsági szabályok maradnak irányadók; új regisztrációs vagy hitelesítési rendszer nem része ennek a funkciónak.
- A látogatók fiók nélkül böngészhetik a nyilvános szolgáltatói adatokat; foglalás és szolgáltatói kezelés csak a megfelelő bejelentkezés után érhető el.
- A térképszolgáltatás külső elérhetősége nem garantált, ezért a szöveges cím önmagában is használható alternatíva.
- A fizetés, új értesítési csatornák, egészségügyi tanácsadás és az igényhez nem kapcsolódó új üzleti funkciók nem részei ennek a felületintegrációs funkciónak.
