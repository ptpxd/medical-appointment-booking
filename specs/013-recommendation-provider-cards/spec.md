# Feature Specification: Ajánlás rendelőnként csoportosítva

**Feature Branch**: `013-recommendation-provider-cards`
**Created**: 2026-12-17
**Status**: Draft
**Input**: „A megoldás legyen.” – a 2026-12-17-i javaslat A változata: az ajánlott időpontok listájában rendelőnként egy kártya jelenjen meg a legközelebbi 3 szabad időponttal, a kártyák távolság szerint rendezve, a weben és a páciensalkalmazásban is.

**Probléma**: az ajánlás ma minden egyes szabad időpontot külön találatként listáz, korlát nélkül. Mivel a rangsor elsődlegesen a távolság, a legközelebbi rendelő összes (akár több tucat) időpontja megelőzi a második rendelő első időpontját, így a páciens nem lát választási lehetőséget.

Döntések (2026-12-17, a javasolt opciók szerint):
- Rendelőnként **egy** találat, benne legfeljebb **3** legkorábbi szabad időpont a kért időszakon belül.
- A találatok sorrendje: távolság, azon belül a rendelő legkorábbi időpontja, holtversenyben a rendelő azonosítója.
- A rangsor súlyozott pontszámmá alakítása (távolság + várakozás) **nem** része ennek a specnek.
- A meglévő, időpontonkénti gépi felület **változatlan** marad (régebbi alkalmazásverziók miatt); a csoportosított eredmény új gépi felületen érhető el, ezt használja az alkalmazás.

## User Scenarios & Testing *(mandatory)*

### User Story 1 – Áttekinthető ajánlás a weben (Priority: P1)

A páciens a weboldalon kategóriát, települést, távolságot és (opcionálisan) időszakot ad meg. Az eredményben minden rendelő egyszer szerepel a legközelebbi szabad időpontjaival, így egy pillantással több lehetőséget lát.

**Why this priority**: ez a bejelentett hiba; enélkül az ajánlás gyakorlatilag egy rendelő időpontlistája.

**Independent Test**: két rendelő ugyanabban a kategóriában, az egyiknek 10 szabad időpontja van; az eredmény két kártya, a közelebbi elöl, mindkettőn legfeljebb 3 időpont.

**Acceptance Scenarios**:

1. **Given** egy rendelőnek 10 szabad időpontja van a kategóriában, **When** a páciens ajánlást kér, **Then** a rendelő egyetlen kártyán jelenik meg a 3 legkorábbi időponttal.
2. **Given** több rendelő a kategóriában, **Then** a kártyák a választott településtől mért távolság szerint növekvő sorrendben jelennek meg; azonos távolságnál a korábbi első időpontú rendelő előbb.
3. **Given** egy rendelőnek csak 1 szabad időpontja van, **Then** a kártyáján 1 időpont látszik.
4. **Given** egy időpontra kattint, **Then** a rendelő adatlapja nyílik meg, a naptárban az adott nap és az adott időpont előre kiválasztva, foglalásra készen.
5. **Given** a rendelőnek több szabad időpontja van, mint ami a kártyán látszik, **Then** a kártyán hivatkozás vezet a rendelő összes időpontjához (adatlap).
6. **Given** egy rendelőnek a kategóriában több szolgáltatása van, **Then** a kártya a rendelő legkorábbi időpontjait mutatja szolgáltatástól függetlenül, és minden időpontnál látszik, melyik szolgáltatásé.

---

### User Story 2 – Ugyanez a páciensalkalmazásban (Priority: P1)

Az Expo-alkalmazás „Ajánlások” lapja ugyanazt a csoportosított eredményt mutatja, mint a weboldal.

**Independent Test**: az alkalmazás ajánlási képernyője a csoportosított választ rendelőnként egy kártyaként jeleníti meg; egy időpontra koppintva a foglalási képernyő nyílik az adott időponttal.

**Acceptance Scenarios**:

1. **Given** a csoportosított válasz két rendelővel, **Then** két kártya jelenik meg, rajtuk a név, cím, távolság és az időpontok.
2. **Given** egy időpontra koppint, **Then** a foglalási képernyő nyílik meg az adott rendelővel, szolgáltatással és időponttal.
3. **Given** a rendelő nevére koppint, **Then** a rendelő adatlapja nyílik meg.

---

### User Story 3 – Csoportosított gépi felület (Priority: P2)

Gépi ügyfél (a páciensalkalmazás) a csoportosított eredményt egy új felületen kéri le, a meglévő bemenetekkel és hibaüzenetekkel; a régi, időpontonkénti felület változatlanul működik.

**Acceptance Scenarios**:

1. **Given** érvényes kérés, **Then** a válasz rendelőnként egy elemet tartalmaz (rendelő adatai, távolság, legfeljebb 3 időpont szolgáltatással), a fenti sorrendben.
2. **Given** hibás kérés (hiányzó kategória, ismeretlen település, hibás időszak), **Then** ugyanaz a mezőnkénti magyar hibaválasz, mint a meglévő felületen.
3. **Given** a régi felület, **Then** a válasza alakra és tartalomra változatlan.

### Edge Cases

- Nincs találat: a meglévő „nincs megfelelő ajánlat” üzenet jelenik meg (csak tényleges keresés után).
- A kért időszakban a rendelőnek kevesebb mint 3 időpontja van: annyi látszik, amennyi van.
- Időpont a megjelenítés és a kattintás között foglalttá válik: az adatlap a többi szabad időpontot mutatja (az előválasztás elmarad), a foglalás a meglévő ütközéskezelés szerint hibát jelez.
- A webes adatlapra érvénytelen vagy már nem szabad előválasztott időpont érkezik: az oldal hiba nélkül nyílik meg, a szokásos alapválasztással.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Az ajánlás eredménye MUST rendelőnként legfeljebb egy találatot tartalmazzon, és minden találat MUST legfeljebb 3 szabad időpontot mutasson: a rendelő legkorábbi, a feltételeknek megfelelő időpontjait, időrendben.
- **FR-002**: A találatok sorrendje MUST: távolság szerint növekvő, azon belül a rendelő legkorábbi időpontja szerint, azon belül a rendelő azonosítója szerint (determinisztikus).
- **FR-003**: Minden találat MUST tartalmazza a rendelő nevét, címét, távolságát, és időpontonként a kezdést és a szolgáltatás nevét.
- **FR-004**: A weben az időpont kiválasztása MUST a rendelő adatlapjára vigyen, az időpont napjával és magával az időponttal előre kiválasztva; a kártyán MUST legyen hivatkozás a rendelő összes időpontjához.
- **FR-005**: Az alkalmazásban az időpont kiválasztása MUST a foglalási képernyőt nyissa az adott időponttal; a rendelő neve MUST az adatlapra vigyen.
- **FR-006**: A csoportosított eredményt MUST egy új gépi felület adja ugyanazokkal a bemenetekkel és hibaválaszokkal; a meglévő időpontonkénti gépi felület MUST NOT változzon.
- **FR-007**: A szűrési szabályok (csak szabad, jövőbeli, közzétett rendelő, aktív szolgáltatás, távolságkorlát, időszak) MUST változatlanok maradjanak (spec 012).
- **FR-008**: A felhasználói szövegek MUST magyarul jelenjenek meg.

### Key Entities

- **Rendelőajánlás**: egy rendelő a választott településtől mért távolsággal és legfeljebb 3 ajánlott időponttal.
- **Ajánlott időpont**: egy szabad időpont kezdése, a hozzá tartozó szolgáltatás azonosítója és neve.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Az ajánlás eredményében egy rendelő legfeljebb egyszer szerepel, legfeljebb 3 időponttal (automatikus tesztekkel ellenőrizve weben, gépi felületen és az alkalmazásban).
- **SC-002**: Ha a kategóriában N rendelőnek van szabad időpontja a feltételeken belül, az eredmény első képernyőnyi része (legalább az első 3 találat) 3 különböző rendelőt mutat, ha N ≥ 3.
- **SC-003**: Az ajánlásból egy időpont kiválasztása legfeljebb egy további lépéssel (a foglalás elküldésével) lefoglalható, újbóli időpontválasztás nélkül.
- **SC-004**: Minden meglévő és új automatikus ellenőrzés sikeres, kihagyás nélkül; a régi gépi felület szerződéstesztje változatlanul zöld.

## Assumptions

- A rendelők száma egy kategóriában kicsi (tucatnyi), ezért a találatok száma nincs külön korlátozva és nincs lapozás.
- A „3 időpont” rögzített szám; beállíthatóság nem szükséges.
- A régi időpontonkénti gépi felületet egy későbbi verzióban lehet megszüntetni; ennek a specnek nem része.
