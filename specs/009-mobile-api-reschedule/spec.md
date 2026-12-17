# Feature Specification: Mobilkliens-képes publikus felület és időpont-módosítás

**Feature Branch**: Nincs létrehozva (a `main` ágon, külön commitban)

**Created**: 2026-12-17

**Status**: Draft

**Input**: User description: „Mobilkliens-képes publikus REST API és időpont-módosítás (átütemezés). Cél: a készülő Expo (React Native) páciensalkalmazás fiók nélkül, ugyanazokkal a szabályokkal tudjon foglalni, mint a webes vendégfoglalás. 1) Publikus vendégfoglalási API … 2) Vélemény-API … 3) Időpont-módosítás … 4) Egységes, géppel olvasható hibatest …” (teljes szöveg: a munkamenet `/speckit-specify` hívása). Háttér: a szakdolgozati témabejelentő mobil (Expo) páciensalkalmazást és „lemondás és módosítás” funkciót ír elő; ez a változtatás az ehhez szükséges szerveroldali képességeket adja.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Foglalás mobilalkalmazásból fiók nélkül (Priority: P1)

A páciens a mobilalkalmazásban kiválaszt egy szakembert és egy szabad időpontot, megadja a nevét és e-mail címét, elfogadja az adatkezelést, és elküldi a kérést. Ugyanaz történik, mint a weboldalon: az időpontot a rendszer 30 percre félreteszi, és megerősítő levelet küld. A levélben kapott hivatkozással (böngészőben vagy az alkalmazásban megnyitva) a páciens megerősít, és ezután a kezelő hivatkozással az alkalmazásban is látja a foglalás állapotát, illetve lemondhatja.

**Why this priority**: Enélkül a mobilalkalmazás nem tud foglalni; ez a témabejelentő fő funkciója.

**Independent Test**: Kizárólag a gépi felületet használva végigvihető a szabad időpontok lekérése → foglalási kérés → megerősítés a levélben kapott jelsorral → állapotlekérés → lemondás; a szolgáltató a weboldalon ugyanazt a foglalást látja.

**Acceptance Scenarios**:

1. **Given** egy közzétett szakember szabad jövőbeli időpontja, **When** a kliens érvényes névvel, e-mail címmel és hozzájárulással foglalást kér, **Then** a válasz jelzi, hogy a foglalás megerősítésre vár és meddig, az időpont mások számára foglalt, és megerősítő levél indul.
2. **Given** egy függő foglalás és a levélben kapott megerősítő jelsor, **When** a kliens ezzel megerősít, **Then** a foglalás megerősített lesz, és a válasz a foglalás részleteit adja (szakember, szolgáltatás, időpont, állapot).
3. **Given** egy megerősített foglalás és a kezelő jelsor, **When** a kliens lekéri a foglalást, **Then** megkapja a szakember nevét és címét, a szolgáltatást, az időpontot, az állapotot és azt, hogy lemondható vagy módosítható-e.
4. **Given** egy megerősített jövőbeli foglalás, **When** a kliens a kezelő jelsorral lemondja, **Then** a foglalás lemondott lesz, az időpont felszabadul, és lemondási értesítés indul.
5. **Given** ugyanaz a foglalási kérés kétszer elküldve ugyanazzal a kérésazonosítóval, **When** a második megérkezik, **Then** ugyanazt a foglalást kapja vissza, új foglalás nem jön létre.

---

### User Story 2 - Időpont módosítása (Priority: P1)

A páciens egy megerősített, jövőbeli foglalását a kezelő hivatkozással átteszi ugyanannál a szakembernél ugyanarra a szolgáltatásra egy másik szabad időpontra. Ha az új időpontot közben más lefoglalta, a régi foglalása érintetlen marad, és alternatív időpontokat kap. Sikeres módosítás után levelet kap az új időpontról.

**Why this priority**: A témabejelentő kifejezetten előírja a „módosítást”; jelenleg csak lemondás és újrafoglalás lehetséges, ami közben elveszítheti az időpontot.

**Independent Test**: Egy megerősített foglalás a weboldali kezelőoldalon és a gépi felületen is áttehető egy másik szabad időpontra; utána a régi időpont szabad, az új foglalt, és értesítő levél indul.

**Acceptance Scenarios**:

1. **Given** egy megerősített jövőbeli foglalás és ugyanannál a szakembernél ugyanarra a szolgáltatásra egy másik szabad jövőbeli időpont, **When** a páciens a kezelő hivatkozással erre módosít, **Then** a foglalás az új időpontra kerül megerősített állapotban, a régi időpont újra foglalható, és módosítási értesítő levél indul.
2. **Given** két kérés, amelyek egyszerre próbálnak ugyanarra a szabad időpontra kerülni (két módosítás, vagy egy módosítás és egy új foglalás), **When** feldolgozzák őket, **Then** pontosan egy sikerül; a sikertelen módosításnál az eredeti foglalás változatlanul megmarad, és a válasz alternatív időpontokat kínál.
3. **Given** egy módosítás, amely bármely okból nem fejeződhet be (az új időpont foglalt, múltbeli, más szolgáltatásé vagy szakemberé, időközben lezárták), **When** a páciens elküldi, **Then** semmi nem változik: a régi időpont foglalt marad, az új nem foglalódik le, és a páciens érthető okot kap.
4. **Given** egy már lemondott, lejárt, függő vagy múltbeli foglalás, **When** módosítást kérnek rá, **Then** a rendszer elutasítja, és közli az okát.
5. **Given** egy sikeresen módosított foglalás, **When** a páciens újra megnyitja a kezelő hivatkozást, **Then** az új időpontot látja, és a hivatkozás továbbra is érvényes (újra módosíthat vagy lemondhat).

---

### User Story 3 - Egységes, érthető hibaválaszok (Priority: P2)

A mobilalkalmazás minden hibás válaszból géppel kiolvassa a hiba típusát, és a páciensnek magyar üzenetet mutat; hibás bemenetnél azt is, hogy melyik mezővel van gond. Ütközésnél (foglalt időpont) az alkalmazás alternatív időpontokat tud felajánlani.

**Why this priority**: A mobilkliens csak egységes hibaválaszra tud megbízható felületet építeni; ma ugyanaz a helyzet hol érthető üzenetet, hol általános szerverhibát ad.

**Independent Test**: Szándékosan hibás kérések (rossz e-mail, foglalt időpont, nem létező szakember, egyidejű ütköző mentés) mind ugyanolyan szerkezetű választ adnak, a megfelelő hibatípussal és magyar szöveggel; egyik sem ad általános szerverhibát.

**Acceptance Scenarios**:

1. **Given** hiányzó név és hibás e-mail cím, **When** a kliens foglalást kér, **Then** a válasz „érvénytelen bemenet” típusú, és mezőnként felsorolja a hibákat magyarul.
2. **Given** egy már foglalt időpont, **When** a kliens foglalást vagy módosítást kér rá, **Then** a válasz „ütközés” típusú, és tartalmaz alternatív szabad időpontokat (ha vannak).
3. **Given** két egyidejű kérés, amelyek közül az egyiket az adatok egyediségi szabálya utasítja el, **When** a vesztes kérés befejeződik, **Then** „ütközés” típusú választ kap, nem általános szerverhibát.
4. **Given** nem létező szakember vagy érvénytelen jelsor, **When** a kliens hivatkozik rá, **Then** a válasz „nem található” típusú, és nem árul el más foglalásról semmit.

---

### User Story 4 - Vélemények olvasása és beküldése mobilról (Priority: P3)

A páciens a mobilalkalmazásban látja a szakember átlagos értékelését, a vélemények számát és a legutóbbi véleményeket (becenévvel), és lezajlott foglalás után maga is küldhet véleményt, amelyet a levélben kapott hivatkozással erősít meg.

**Why this priority**: Hasznos döntéstámogatás, de foglalni nélküle is lehet.

**Independent Test**: A gépi felületről lekérhetők egy szakember közzétett véleményei és átlaga; a beküldés a weboldallal azonos szabályokkal és azonos semleges válasszal működik.

**Acceptance Scenarios**:

1. **Given** egy közzétett szakember közzétett véleményekkel, **When** a kliens lekéri a véleményeit, **Then** megkapja az átlagot (egy tizedesre), a darabszámot és a legutóbbi 20 véleményt becenévvel, csillaggal, dátummal és szöveggel; e-mail cím nem szerepel.
2. **Given** bármilyen e-mail cím, **When** a kliens véleményt küld be, **Then** a válasz mindig ugyanaz, és megerősítő levél csak jogosult (megerősített, lezajlott foglalással rendelkező) címre megy.
3. **Given** a levélben kapott vélemény-megerősítő jelsor, **When** a kliens megerősít, **Then** a vélemény közzététele a weboldali szabályok szerint történik.

### Edge Cases

- A kezelő hivatkozás a módosítás után is ugyanaz marad; egy régebbi levélben lévő hivatkozás is az aktuális (módosított) foglalást mutatja.
- Módosítás ugyanarra az időpontra, amelyen a foglalás már van: elutasítás, nincs változás és nincs levél.
- Módosítás közben a szolgáltató lezárja a régi vagy az új időpontot, visszavonja a profilt vagy inaktiválja a szolgáltatást: a módosítás elutasul, a foglalás változatlan.
- Két egyidejű módosítás ugyanarra a foglalásra, különböző új időpontokra: legfeljebb egy sikerülhet, és a foglalás végül pontosan egy időponthoz tartozik; a másik ütközést kap.
- Egyidejű módosítás és lemondás ugyanarra a foglalásra: a végeredmény vagy lemondott foglalás (és mindkét időpont szabad), vagy módosított foglalás; két időpont nem maradhat lefoglalva.
- Ismételt (újraküldött) módosítási kérés ugyanarra az új időpontra: nem okoz hibás állapotot; a második kérés jelzi, hogy a foglalás már ezen az időponton van.
- A módosítási értesítő levél nem küldhető el azonnal: a módosítás érvényes marad, a levél újrapróbálódik.
- A levélküldés vagy hivatkozás-aláírás nincs beállítva: a foglalási és vélemény-beküldési gépi végpontok ugyanúgy nem indíthatók, mint a weboldalon, és ezt érthető hibával jelzik.
- Visszaélés a gépi felületen: ugyanazok a kérésszám- és függő foglalási korlátok érvényesek, mint a weboldalon; túllépésnél „túl sok kérés” típusú hiba.
- Ismeretlen eredetű böngészős kliens próbálja használni a felületet: csak a beállított, engedélyezett eredetek kapnak hozzáférést.

## Requirements *(mandatory)*

### Functional Requirements

**Foglalás gépi felületről**

- **FR-001**: A rendszer MUST biztosítson bejelentkezés nélkül használható gépi felületet szabad időpontok lekéréséhez, foglalási kéréshez (név, e-mail, hozzájárulás, időpont, kérésazonosító), megerősítéshez a levélben kapott jelsorral, foglalás lekéréséhez és lemondáshoz a kezelő jelsorral, valamint kezelő hivatkozások újrakéréséhez e-mail címre.
- **FR-002**: A gépi felületen létrehozott foglalásra MUST ugyanazok a szabályok vonatkozzanak, mint a webes vendégfoglalásra (spec 006): 30 perces megerősítési határidő, lejárat, idempotencia, legfeljebb 3 függő foglalás e-mail címenként, kérésszám-korlát, ütközéskezelés, a levélküldés beállítottságának feltétele.
- **FR-003**: A megerősítő és kezelő levelek hivatkozásai MUST böngészőben is működjenek; ugyanaz a jelsor a gépi felületen is MUST használható legyen, hogy a mobilalkalmazás saját felületén végezhesse el a műveletet.
- **FR-004**: A foglalás lekérése MUST csak érvényes kezelő jelsorral adjon adatot, és ilyenkor is csak az adott foglaláséit: szakember neve és címe, szolgáltatás, időpont, állapot, lemondhatóság és módosíthatóság.

**Időpont-módosítás**

- **FR-005**: A páciens MUST tudja a kezelő hivatkozással egy megerősített, jövőbeli foglalását ugyanannál a szakembernél ugyanarra a szolgáltatásra egy másik szabad jövőbeli időpontra áttenni, a weboldali kezelőoldalon és a gépi felületen is.
- **FR-006**: A módosítás MUST oszthatatlan legyen: az új időpont lefoglalása és a régi felszabadítása együtt sikerül, vagy egyik sem történik meg. Hiba esetén a foglalás és mindkét időpont állapota változatlan.
- **FR-007**: Egyidejű kérések esetén egy időpontra MUST legfeljebb egy aktív (függő vagy megerősített) foglalás jusson, és egy foglalás MUST mindig pontosan egy időponthoz tartozzon.
- **FR-008**: Sikertelen módosításnál, ha az ok a foglalt időpont, a válasz MUST alternatív szabad időpontokat tartalmazzon ugyanannál a szakembernél ugyanarra a szolgáltatásra (legfeljebb 5, időrendben).
- **FR-009**: A módosított foglalás MUST megerősített állapotban maradjon új e-mailes megerősítés nélkül, mert a kezelő hivatkozás birtoklása már igazolja az e-mail cím tulajdonosát.
- **FR-010**: Sikeres módosítás után MUST értesítő levél menjen a páciensnek az új (és a korábbi) időponttal, magyar idő szerint, a kezelő hivatkozással; a szolgáltató foglaláslistája az új időpontot mutatja.
- **FR-011**: A módosításról MUST rendszeresemény keletkezzen ugyanúgy, mint a foglalásról és a lemondásról, hogy az értesítés és a többi érintett rész (pl. ajánlás) erre reagálhasson.
- **FR-012**: A módosításra nincs határidő-korlát (a lemondáshoz hasonlóan a kezdésig lehetséges) és darabszám-korlát; a kérésszám-korlát érvényes.

**Vélemények gépi felületről**

- **FR-013**: A rendszer MUST bejelentkezés nélkül szolgáltassa egy közzétett szakember közzétett véleményeit (legutóbbi 20, becenév, csillag, dátum, szöveg), az átlagot egy tizedesre és a darabszámot.
- **FR-014**: A vélemény beküldése és megerősítése MUST a gépi felületen is elérhető legyen a spec 007 szabályaival (jogosultság, semleges válasz, 48 órás megerősítés, egy vélemény szakemberenként és címenként, korlátok).

**Hibaválaszok, adatvédelem, hozzáférés**

- **FR-015**: A gépi felület minden hibája MUST egységes szerkezetű, géppel olvasható választ adjon: hibatípus, rövid cím, magyar nyelvű magyarázat; érvénytelen bemenetnél mezőnkénti hibalista; ütközésnél (ha van) alternatív időpontok.
- **FR-016**: A hibatípusok MUST következetesen illeszkedjenek a helyzethez: érvénytelen bemenet, nem található, ütközés (ide tartozik az adatok egyediségi szabályát sértő egyidejű mentés is), túl sok kérés, a szolgáltatás nem elérhető (pl. levélküldés nincs beállítva). Ezek egyike sem jelenhet meg általános szerverhibaként.
- **FR-017**: Váratlan hiba esetén a válasz MUST ugyanilyen szerkezetű legyen, belső részletek (veremkivonat, lekérdezés, belső azonosítók) nélkül.
- **FR-018**: A gépi felület válaszai MUST csak a szükséges adatokat tartalmazzák; más páciens nevét vagy e-mail címét, a szolgáltató belső adatait, a fiókazonosítókat soha. A páciens saját neve és e-mail címe csak érvényes kezelő jelsorral lekért saját foglalásában jelenhet meg.
- **FR-019**: A gépi felületet böngészős kliens MUST csak beállított, engedélyezett eredetről érhesse el; fejlesztői környezetben a mobilalkalmazás fejlesztői eredete engedélyezett, élesben a lista üres, amíg nincs beállítva.
- **FR-020**: A weboldal meglévő viselkedése (űrlapok, oldalak, a szolgáltatói portál) MUST változatlan maradjon, a kezelőoldal módosítási lehetőségén kívül.

### Key Entities

- **Foglalás**: a meglévő vendégfoglalás; kiegészül a módosítás nyomával (mikor és melyik időpontról került át), hogy a levél és a szolgáltató a korábbi időpontot is lássa.
- **Időpont (slot)**: szabad / foglalt / lezárt; módosításkor a régi szabaddá, az új foglalttá válik egy lépésben.
- **Módosítási esemény**: a foglalás azonosítója, a régi és az új időpont; az értesítés és az ajánlás forrása.
- **Hibaválasz**: hibatípus, cím, magyarázat, opcionális mezőhibák és alternatív időpontok.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A teljes foglalási folyamat (időpontok lekérése → kérés → megerősítés → lekérés → lemondás) kizárólag a gépi felülettel, fiók nélkül végigvihető, és az eredmény a szolgáltató weboldalán is látszik.
- **SC-002**: Egy páciens 1 percen belül áttesz egy megerősített foglalást egy másik szabad időpontra.
- **SC-003**: 50 egyidejű kérés (módosítások és új foglalások vegyesen) ugyanarra az időpontra pontosan egy aktív foglalást eredményez, és a vesztes módosítások eredeti foglalása 100%-ban változatlan marad.
- **SC-004**: Egyidejű módosítás és lemondás után 0 esetben marad egy foglaláshoz két lefoglalt időpont, vagy foglalás nélkül lefoglalt időpont.
- **SC-005**: Az ismert hibahelyzetek (érvénytelen bemenet, nem található, ütközés, egyediségi ütközés, túl sok kérés, nem elérhető szolgáltatás) 100%-a egységes szerkezetű, a helyzetnek megfelelő típusú választ ad; 0 általános szerverhiba.
- **SC-006**: A gépi felület válaszaiban 0 esetben szerepel más páciens neve vagy e-mail címe.
- **SC-007**: A webes vendégfoglalás, vélemény és szolgáltatói portál meglévő ellenőrzései változtatás nélkül sikeresek maradnak.

## Assumptions

- A módosítás csak ugyanannál a szakembernél és ugyanarra a szolgáltatásra történhet; más szolgáltatásra vagy szakemberhez váltás lemondással és új foglalással oldható meg.
- A módosítás nem indít újabb e-mailes megerősítést; a kezelő hivatkozás azonosítja a pácienst (lásd FR-009).
- A kezelő hivatkozás a módosítás után is érvényes, mert a foglaláshoz, nem az időponthoz tartozik.
- A mobilalkalmazás saját fiókot és bejelentkezést nem használ; a szolgáltatói és kezelői funkciók a weboldalon maradnak, nem részei ennek a változtatásnak.
- A levelekben lévő hivatkozások elsődlegesen böngészőben nyílnak meg; az alkalmazásba mutató közvetlen hivatkozás (deep link) a mobilkliens specifikációjának része.
- A meglévő fiókos gépi foglalási felület (`/api/bookings`) változatlanul megmarad; hibaválaszai azonban az egységes szerkezetet követik.
- A mobilalkalmazás fejlesztői eredete fejlesztői környezetben előre beállított; éles eredet üzemeltetési beállítás.
- Push-értesítés nem része ennek a változtatásnak; az értesítés e-mailben történik.
