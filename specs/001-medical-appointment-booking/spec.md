# Feature Specification: Orvosi időpontfoglaló rendszer

**Feature Branch**: `N/A` (nem futott branch-létrehozó hook)

**Created**: 2026-11-19

**Status**: Draft

**Input**: User description: "A fejlesztendő alkalmazás egy időpontfoglaló rendszer, amely lehetővé teszi felhasználók számára szolgáltatásokhoz kapcsolódó időpontok lefoglalását. Valószínűleg orvos foglalás lesz. Lehessen időpontot létrehozni satöbbi. Persze azt is szeretném, hogy Orvosként lehessen hirdetni. Legyen egy mini beépített térkép is tehát. A feladat középpontjában egy időpontfoglaló rendszer áll, amely képes kezelni a párhuzamos foglalásokat, valamint intelligens időpont-ajánlási mechanizmust is biztosít a felhasználók számára. Tehát az architektúrára nagy hangsúlyt szánj. Külön readme.md -ben kérem, hogy hogyan futtatom, mi miért van milyen architektúra, milyen könyvtárat használtál satöbbi."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Időpont keresése és lefoglalása (Priority: P1)

Páciens vagy látogató szolgáltatást, orvost, helyet és időpontot kereshet, majd egy szabad időpontot lefoglalhat és visszaigazolást kaphat.

**Why this priority**: A megbízható foglalás az alkalmazás alapvető értéke.

**Independent Test**: Egy páciens kereséstől a sikeres foglalási visszaigazolásig végigviheti a folyamatot.

**Acceptance Scenarios**:

1. **Given** egy közzétett orvosi profil és legalább egy szabad időpont, **When** a páciens kiválasztja a szolgáltatást és lefoglalja az időpontot, **Then** a foglalás létrejön, és a páciens visszaigazolást kap.
2. **Given** egy korábban elérhető időpontot másik páciens már lefoglalt, **When** egy páciens megpróbálja lefoglalni, **Then** a rendszer nem hoz létre ütköző foglalást, és más elérhető időpontokat ajánl fel.
3. **Given** egy meglévő foglalás, **When** a páciens megnyitja a foglalásait, **Then** látja a foglalás állapotát és az időpont részleteit.

---

### User Story 2 - Orvosi profil és rendelési idő közzététele (Priority: P2)

Orvosként vagy rendelő képviselőjeként a felhasználó profilt készíthet, bemutathatja szolgáltatásait, megadhatja a rendelési helyet és közzéteheti foglalható időpontjait.

**Why this priority**: A páciensek csak valós szolgáltatói adatok és elérhetőség alapján tudnak választani.

**Independent Test**: Egy szolgáltató létrehoz egy profilt, közzéteszi a szolgáltatásait és elérhető időpontjait, majd azok megjelennek a keresésben.

**Acceptance Scenarios**:

1. **Given** egy szolgáltatói fiók, **When** a szolgáltató megadja a bemutatkozását, szolgáltatásait, címét és elérhetőségi idejét, **Then** elmentheti a profilt és a foglalható időpontokat.
2. **Given** egy közzétett profil, **When** a szolgáltató módosítja vagy visszavonja egy jövőbeli szabad időpont elérhetőségét, **Then** az időpont többé nem foglalható, és már meglévő foglalás nem tűnik el csendben.
3. **Given** egy szolgáltató foglalásai, **When** megnyitja a naptárát, **Then** látja a foglalt és szabad időpontokat, és kezelheti azokat az alkalmazás szabályai szerint.

---

### User Story 3 - Intelligens időpont-ajánlás és térképes tájékozódás (Priority: P3)

A páciens preferenciák és keresési feltételek alapján releváns időpont-ajánlásokat tekinthet meg, és egy beépített térképen tájékozódhat a szolgáltatók helyéről.

**Why this priority**: Az ajánlás és a térkép gyorsítja a választást, de az alapfoglalás nélkül nem nyújt önálló értéket.

**Independent Test**: A páciens megad keresési feltételeket, ajánlott lehetőségeket kap, majd a térképen ellenőrzi a szolgáltatók helyét.

**Acceptance Scenarios**:

1. **Given** több, a keresési feltételeknek megfelelő szolgáltató és szabad időpont, **When** a páciens ajánlást kér, **Then** a rendszer elérhető lehetőségeket rangsorol, és röviden jelzi a rangsorolás szempontjait.
2. **Given** egy szolgáltató érvényes rendelési címe, **When** a páciens térképes nézetet nyit, **Then** a helyszín megjelenik, és a páciens a hozzá tartozó szolgáltatói adatokat is megtekintheti.
3. **Given** hiányzó helyadat vagy egyetlen ajánlható időpont hiánya, **When** a páciens térképet vagy ajánlást kér, **Then** a rendszer ezt egyértelműen jelzi, és nem mutat kitalált helyet vagy foglalhatóságot.

### Edge Cases

- Két vagy több páciens ugyanabban a pillanatban próbálja lefoglalni ugyanazt az időpontot.
- A foglalás alatt az időpont elérhetősége megváltozik vagy lejár.
- Egy szolgáltató visszavon egy időpontot, amelyre már van foglalás.
- A páciens által választott időzóna eltér a szolgáltató helyi időzónájától, vagy az időpont óraátállításra esik.
- Nincs megfelelő ajánlat, vagy egy ajánlás alapjául szolgáló szabad időpont közben foglalttá válik.
- A szolgáltató címe hiányzik vagy nem jeleníthető meg térképen.
- A hálózati hiba miatt a foglalás eredménye nem egyértelmű a felhasználó számára.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A rendszer MUST lehetővé tegye páciens számára szolgáltatók, szolgáltatások és szabad időpontok keresését és megtekintését.
- **FR-002**: A rendszer MUST tegye lehetővé a páciens számára egy elérhető időpont lefoglalását és a foglalás visszaigazolásának megtekintését.
- **FR-003**: A rendszer MUST megakadályozza, hogy ugyanarra a szolgáltatóhoz tartozó, egymással átfedő időszakra több aktív foglalás jöjjön létre.
- **FR-004**: Ha több páciens ugyanarra az időpontra küld foglalási kérést, a rendszer MUST legfeljebb egy kérést erősítsen meg; a többi felhasználó MUST egyértelmű elutasítást és alternatív szabad időpontokat kapjon.
- **FR-005**: A rendszer MUST mutassa a foglalás állapotát a páciensnek, és tegye lehetővé a foglalás megtekintését, valamint a lemondási szabályok szerinti lemondását.
- **FR-006**: A rendszer MUST tegye lehetővé szolgáltatónak szolgáltatói profil, szolgáltatások, rendelési hely, elérhetőség és foglalható időpontok létrehozását és kezelését.
- **FR-007**: A rendszer MUST megakadályozza, hogy a szolgáltató egy már lefoglalt időpontot a páciens értesítése és a foglalás rendezése nélkül eltávolítson.
- **FR-008**: A rendszer MUST tegye lehetővé a páciens számára ajánlási szempontok megadását, és az elérhető időpontokat relevancia szerint rangsorolva jelenítse meg.
- **FR-009**: Az ajánlás MUST kizárólag ténylegesen foglalható időpontot jelenítsen meg, és MUST közölje a felhasználóval a rangsorolás fő szempontjait.
- **FR-010**: A rendszer MUST biztosítson a szolgáltatók helyét megjelenítő beépített térképes nézetet, és a térkép elérhetetlensége esetén tegye hozzáférhetővé a címet szövegesen.
- **FR-011**: A rendszer MUST különböztesse meg a páciens- és szolgáltatói jogosultságokat, és a felhasználó csak az adott szerephez engedélyezett műveleteket végezhesse.
- **FR-012**: A rendszer MUST a felhasználó számára egyértelműen jelezze a sikertelen, függőben maradt vagy bizonytalan kimenetelű foglalási műveletet, és tegye lehetővé az állapot újbóli ellenőrzését.
- **FR-013**: A rendszer MUST a foglalásokat a szolgáltató helyi időzónájához igazítva jelenítse meg, és egyértelműen jelezze a páciensnek az időpont helyi idejét.
- **FR-014**: A projekt README MUST ismertesse az alkalmazás futtatását, felépítésének és architektúrájának indokait, valamint a felhasznált könyvtárakat és azok szerepét.

### Key Entities

- **Felhasználó**: A rendszerben páciensként vagy szolgáltatóként eljáró személy; szerepe meghatározza az elérhető műveleteket.
- **Szolgáltatói profil**: Az orvos vagy rendelő bemutatkozása, elérhetőségei, szolgáltatásai és rendelési helye.
- **Szolgáltatás**: A szolgáltató által nyújtott ellátás megnevezése és a foglaláshoz szükséges jellemzői.
- **Elérhetőség**: A szolgáltató által foglalásra megnyitott időszak.
- **Foglalás**: Egy páciens és szolgáltatás számára rögzített időpont, állapottal és időbeli adatokkal.
- **Ajánlási preferencia**: A páciens által megadott keresési és rangsorolási szempontok.
- **Helyszín**: A szolgáltató rendelési címe, amely szövegként és térképen is megjelenhet.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100 egyidejű foglalási kérésből álló ellenőrzés során ugyanarra az időpontra legfeljebb egy aktív foglalás jön létre.
- **SC-002**: A páciensek legalább 90%-a segítség nélkül végig tudja vinni a keresés és foglalás folyamatát az első alkalommal.
- **SC-003**: A megfelelő elérhetőséggel rendelkező szolgáltatók ajánlásainak legalább 95%-a valós, a megjelenítés pillanatában foglalható időpontra mutat.
- **SC-004**: A szolgáltatói hellyel rendelkező profilok legalább 95%-a megjeleníthető térképen vagy használható szöveges címmel.
- **SC-005**: A felhasználók legalább 95%-a 3 percen belül be tud fejezni egy egyszerű, egy szolgáltatóra szóló foglalást.

## Assumptions

- Az első kiadás orvosi szolgáltatókra összpontosít; más szolgáltatási ágazatok később bővíthetők.
- A rendszer páciens- és szolgáltatói szerepet különböztet meg; szolgáltatói fiók a profilt és hirdetést kezeli.
- A szolgáltató adja meg a foglalható időszakokat, a szolgáltatásokat, a címet és az időpontok időtartamát.
- A foglalás megerősítésekor az időpontot a rendszer azonnal lefoglaltként kezeli; külön fizetési folyamat nem része ennek a specifikációnak.
- Az ajánlások időpont, szolgáltatás, hely és a páciens által választott preferenciák alapján készülnek; nem egészségügyi triázst vagy diagnózist végeznek.
- Az alkalmazás a helyszínt térképen mutatja, de útvonaltervezés nem kötelező része az első kiadásnak.
- A lemondási határidő és részletes szabály a szolgáltató vagy a termék általános szabályzatában rögzítendő.
- A README architektúra- és könyvtárleírása a tényleges tervezési döntésekkel együtt készül, nem előre rögzített technológiákat ír elő.