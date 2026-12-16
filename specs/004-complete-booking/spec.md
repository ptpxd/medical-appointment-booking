# Feature Specification: Megbízható és teljes időpontfoglalás

**Feature Branch**: Nincs létrehozva

**Created**: 2026-12-16

**Status**: Draft

**Input**: A gyökérkönyvtári kódfelderítés és hiánylista megállapításai alapján a hiányosságok megtervezése és megvalósítása.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Biztonságos belépés és időpontfoglalás (Priority: P1)

A páciens saját fiókkal jelentkezik be, kiválaszt egy valóban elérhető időpontot, és egyértelmű visszaigazolást kap. Más felhasználó adataihoz nem fér hozzá.

**Why this priority**: A megbízható foglalás és a személyes adatok védelme az alkalmazás alapfeltétele.

**Independent Test**: Jogosult pácienssel, közzétett szolgáltatóval és jövőbeli szabad időponttal a kereséstől a visszaigazolásig végigvihető a foglalás; jogosulatlan hozzáférés elutasítandó.

**Acceptance Scenarios**:

1. **Given** egy szabad időpont, **When** száz páciens egyidejűleg foglalja, **Then** legfeljebb egy aktív foglalás jön létre, a többi páciens egyértelmű elutasítást és elérhető alternatívákat kap.
2. **Given** egy korábbi foglalási kérés, **When** ugyanaz a páciens ugyanazzal a kérelemazonosítóval és tartalommal ismétel, **Then** az eredeti eredményt kapja; eltérő tartalomnál a rendszer elutasítja az ismétlést.
3. **Given** lejárt, lezárt, foglalt vagy nem közzétett szolgáltatóhoz tartozó időpont, **When** páciens foglalni próbál, **Then** nincs sikeres foglalás.
4. **Given** bizonytalan hálózati eredmény, **When** a páciens ellenőrzi a foglalásait, **Then** az aktuális állapotot látja és az ismétlés nem hoz létre második foglalást.

### User Story 2 - Lemondás és újrafoglalás (Priority: P1)

A páciens vagy jogosult szolgáltató lemondhatja a jövőbeli foglalást; a páciens értesítést kap, és a rendszer megőrzi a történetet.

**Why this priority**: Hibás lemondás elveszett időponthoz vagy megtévesztő foglalhatósághoz vezet.

**Independent Test**: Egy visszaigazolt foglalás lemondása után ellenőrizhető az állapot, az értesítés, majd a felszabadult jövőbeli időpont újbóli lefoglalása.

**Acceptance Scenarios**:

1. **Given** egy jövőbeli visszaigazolt foglalás, **When** tulajdonosa lemondja, **Then** a lemondás ideje és állapota megőrződik, az időpont felszabadul, és értesítés keletkezik.
2. **Given** egy szolgáltató által lemondott időpont, **When** egy másik páciens lefoglalja, **Then** új aktív foglalás keletkezik, miközben a régi megmarad lemondottként.
3. **Given** idegen vagy már lemondott foglalás, **When** a felhasználó lemondani próbálja, **Then** a rendszer elutasítja a műveletet, és nem változtatja meg az adatokat.

### User Story 3 - Valós keresés, ajánlás és biztonságos térkép (Priority: P1)

A látogató szolgáltatást, helyet és időszakot választ, és csak a megfelelő szolgáltatóhoz ténylegesen tartozó, foglalható időpontokat látja.

**Why this priority**: A rossz helyhez vagy szolgáltatóhoz kapcsolt ajánlás a páciens számára félrevezető.

**Independent Test**: Több eltérő helyszínű és szolgáltatású szolgáltató esetén minden ajánlás helye és időpontja azonos tulajdonoshoz tartozik, és a térkép hiányában a cím olvasható.

**Acceptance Scenarios**:

1. **Given** több szolgáltató és keresési feltétel, **When** a páciens ajánlást kér, **Then** csak feltételeknek megfelelő jövőbeli időpontot lát, a rangsor indoklásával.
2. **Given** felhasználó által megadott cím, **When** a térkép megjeleníti, **Then** a cím szövegként jelenik meg és nem futtathat kódot.
3. **Given** a térkép nem érhető el, **When** a páciens megnyitja a profilt, **Then** a cím és az időpontfoglalás továbbra is használható.

### User Story 4 - Szolgáltatói működés és értesítés (Priority: P2)

A szolgáltató kezeli profilját, szolgáltatásait, szabad és foglalt időpontjait; a foglalás vagy lemondás érintettjei tartósan nyilvántartott értesítést kapnak.

**Why this priority**: A foglalás csak megfelelő szolgáltatói adatok és megbízható visszajelzések mellett használható.

**Independent Test**: Szolgáltatói fiókkal létrehozott és közzétett adatok megjelennek a keresésben, az időpont ütközése elutasításra kerül, és a foglalási eseményről értesítés indul.

**Acceptance Scenarios**:

1. **Given** létező szabad vagy foglalt időszak, **When** ugyanazon szolgáltató átfedő időpontot nyit, **Then** a rendszer a műveletet elutasítja.
2. **Given** átmeneti kézbesítési hiba, **When** a szolgáltatás helyreáll, **Then** a függő értesítés újrapróbálható, és ismétlődő feldolgozás nem okoz ismételt üzleti műveletet.
3. **Given** időátállításkor kétértelmű vagy nem létező helyi idő, **When** szolgáltató időpontot ad meg, **Then** a rendszer nem választ észrevétlenül hibás időpontot.

### User Story 5 - Ellenőrizhető és üzemeltethető rendszer (Priority: P2)

Az üzemeltető megismeri a hibákat, ellenőrizheti a rendszer állapotát és dokumentáltan helyre tudja állítani a mentett adatokat.

**Why this priority**: A felhasználók adatainak és a foglalási műveleteknek a rendelkezésre állása üzemeltetési feladat is.

**Independent Test**: Az állapot és függő üzenetek ellenőrizhetők, mentésből próbakörnyezetben az adatok visszaállíthatók, és az interfészek a dokumentált szerződésnek megfelelnek.

**Acceptance Scenarios**:

1. **Given** tárolási vagy kézbesítési hiba, **When** a művelet sikertelen, **Then** az érintett nem lát hamis sikert, az üzemeltető pedig látható hibajelzést kap.
2. **Given** érvényes mentés, **When** az üzemeltető elkülönített környezetben helyreállítja, **Then** a foglalások és kapcsolataik ellenőrizhetők.

### Edge Cases

- Ugyanazon kérelemazonosító egyidejű használata azonos és eltérő kéréssel.
- Időpont lezárása, lemondása vagy foglalása közötti versenyhelyzet; múltbeli és egymást átfedő időpontok.
- Időközben inaktivált szolgáltatás vagy visszavont profil, illetve hiányzó helyadat.
- Időátállítási rés és ismétlődő helyi idő, eltérő időzónák.
- Felhasználói szövegként megadott jelölőnyelvi vagy futtatható tartalom.
- Külső térkép, adattárolás vagy értesítési csatorna kimaradása, duplikált vagy későn érkező esemény.
- Sérült vagy érvénytelen bemenet, más szerepkörrel végzett művelet és hiányzó erőforrás.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A rendszer MUST támogasson tartós, biztonságos páciens- és szolgáltatói fiókot, bejelentkezést, kijelentkezést, inaktív fiókok tiltását és jogosultsághoz kötött műveleteket.
- **FR-002**: A szolgáltatói jogosultság megszerzése MUST ellenőrzött, kezelő által jóváhagyott folyamat legyen; fejlesztői fiókok nyilvános üzemben MUST NOT legyenek használhatók.
- **FR-003**: A páciens MUST regisztrálhasson és biztonságos módon visszaállíthassa elfelejtett jelszavát, a fiók létezésének illetéktelen felfedése nélkül.
- **FR-004**: A rendszer MUST megakadályozza a felhasználói adatok futtatható tartalomként való megjelenítését.
- **FR-005**: Egy szolgáltató azonos időszakára MUST NOT jöjjön létre több aktív foglalás; a versenyhelyzet vesztese egyértelmű elutasítást és rendelkezésre álló alternatívát kap.
- **FR-006**: Azonos felhasználó azonos kérelemazonosítóval és változatlan tartalommal ismételt kérése MUST az eredeti eredményt adja; eltérő tartalom MUST ütközést eredményezzen.
- **FR-007**: Foglaláskor MUST ellenőrizni az időpont jövőbeliségét, szabad állapotát, a szolgáltatás aktivitását és a szolgáltató közzétételét.
- **FR-008**: Páciens és tulajdonos szolgáltató MUST a saját, jövőbeli aktív foglalását lemondhassa; a lemondás ideje és a korábbi foglalás MUST megmaradjon.
- **FR-009**: A lemondott jövőbeli időpont MUST csak akkor váljon újra foglalhatóvá, ha továbbra is érvényes és szabad; a lemondás és az állapotváltozások MUST együtt érvényesüljenek.
- **FR-010**: A páciens MUST a felületen is lemondhassa és ellenőrizhesse saját foglalását; sikertelen vagy bizonytalan eredmény MUST NOT jelenjen meg sikeresként.
- **FR-011**: A szolgáltató MUST létrehozhassa, módosíthassa, közzétehesse és visszavonhassa profilját és szolgáltatásait, valamint kezelhesse jövőbeli időpontjait a meglévő foglalások megőrzésével.
- **FR-012**: A rendszer MUST utasítsa el a múltbeli, érvénytelen hosszúságú vagy a szolgáltató más nyitott vagy foglalt időpontjával átfedő elérhetőséget.
- **FR-013**: A felhasználó MUST a megjelenített foglalásokat és elérhetőségeket a szolgáltató időzónájában, a zóna egyértelmű jelölésével lássa; az időátállítási bizonytalanságot MUST kezelni.
- **FR-014**: A keresés és ajánlás MUST kizárólag közzétett szolgáltatóhoz tartozó aktív szolgáltatást és megfelelő jövőbeli szabad időpontot jelenítsen meg, a valódi szolgáltatóval párosítva.
- **FR-015**: Az ajánlási felületen MUST megadható legyen a szolgáltatás, az időszak, a hely és a keresési sugár; a rendszer a feltételeket validálja és ismerteti a rangsorolási szempontokat.
- **FR-016**: A páciens MUST szolgáltatók összehasonlítható ellátásai szerint kereshessen; a különböző szolgáltatók kínálatának kapcsolata MUST egyértelmű legyen.
- **FR-017**: Térképhiba vagy hiányzó koordináta esetén MUST a cím vagy a hiány oka szövegesen rendelkezésre álljon; a foglalás ne függjön a térképtől.
- **FR-018**: Visszaigazolásról és lemondásról MUST az érintettnek tartósan nyilvántartott, újrapróbálható értesítés készüljön; kézbesítési hiba MUST NOT tűnjön sikeresnek.
- **FR-019**: Az ismételt, késleltetett vagy sikertelen eseményfeldolgozás MUST NOT eredményezzen elveszett vagy többször végrehajtott üzleti műveletet; a sikertelen tételek MUST láthatók és kezelhetők legyenek.
- **FR-020**: A gépi és felhasználói felületek MUST a dokumentált keresési, szűrési, jogosultsági és hibaszerződést teljesítsék, egységesen jelezve a nem létező erőforrást, érvénytelen bemenetet és konfliktust.
- **FR-021**: A felhasználói folyamatok MUST billentyűzettel és 360, 768, valamint 1280 képpontos nézetben kezelhetők legyenek.
- **FR-022**: Az üzemeltető MUST láthassa az alkalmazás állapotát, a foglalási konfliktusokat, feldolgozási hibákat és a feldolgozatlan események állapotát, jogosultsággal védett módon.
- **FR-023**: Az alkalmazás MUST dokumentáltan telepíthető, frissíthető, menthető és visszaállítható legyen úgy, hogy a tároló újraindítása önmagában ne törölje az adatokat.
- **FR-024**: A személyes adatokat kezelő üzemeltetés MUST rendelkezzen dokumentált hozzáférési, megőrzési, törlési, incidenskezelési és mentési eljárással; éles használat előtt szakértői adatvédelmi és biztonsági felülvizsgálat szükséges.
- **FR-025**: A fő folyamatokat MUST viselkedésalapú, jogosultsági, versenyhelyzet-, hibakezelési, integrációs és felületi ellenőrzések támasszák alá.

### Key Entities *(include if feature involves data)*

- **Felhasználó és jogosultság**: páciens vagy jóváhagyott szolgáltató, hitelesítési és fiókállapottal.
- **Szolgáltatói profil és ellátás**: közzétételi állapot, szolgáltatási típus, helyszín és időzóna.
- **Elérhetőség és foglalás**: szolgáltatóhoz és ellátáshoz kötött időszak, páciens, állapot, lemondási idő és kérelemazonosító.
- **Ajánlási feltétel**: ellátás, időablak, földrajzi hely és sugár.
- **Értesítési esemény**: címzett, foglalási esemény, feldolgozási és kézbesítési állapot.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100 egyidejű azonos időpontra irányuló kérésből legfeljebb egy aktív foglalás jön létre; minden más kérés egyértelmű eredményt kap.
- **SC-002**: Az ellenőrzött azonos tartalmú ismétlések 100%-a ugyanazt a foglalást adja, az eltérő tartalmú ismétlések 100%-a elutasított.
- **SC-003**: Az ellenőrzött jogosulatlan hozzáférési és tartalombefecskendezési kísérletek 100%-a sikertelen.
- **SC-004**: A vizsgált lemondás–újrafoglalás esetek 100%-ában megmarad a régi foglalás, és legfeljebb egy aktív foglalás van.
- **SC-005**: Az ellenőrzött ajánlások 100%-a a megjelenített szolgáltató ténylegesen elérhető időpontjára mutat a lekérdezés pillanatában.
- **SC-006**: A keresések és ajánláskérések legalább 95%-a egy másodpercen belül eredményt ad a dokumentált MVP-terhelési próbán, a külső térképcsempék nélkül.
- **SC-007**: A használhatósági próbában részt vevők legalább 90%-a segítség nélkül, három percen belül végigvisz egy egyszerű foglalást.
- **SC-008**: Az ellenőrzött üzenetkimaradási és ismétlési forgatókönyvek 100%-ában az állapot és a feldolgozás eredménye követhető; sikertelen kézbesítés nem látszik sikeresnek.
- **SC-009**: Legalább egy elkülönített helyreállítási próbán a mentett aktív és lemondott foglalások, felhasználók és szolgáltatói adatok hiány nélkül visszaállíthatók.

## Assumptions

- Az eredeti termék elsődleges nyelve magyar; a meglévő felhasználói folyamatokat meg kell őrizni.
- Az első kiadásban jövőbeli foglalás a kezdete előtt lemondható; részletesebb határidő később külön termékdöntés.
- Az értesítés elsődleges csatornája e-mail; a tényleges kézbesítés külső levelezési szolgáltatás konfigurációjától függ.
- A szolgáltatói szerepet megbízható kezelő hagyja jóvá; a páciens saját regisztrációja nem ad szolgáltatói jogosultságot.
- A megoldás nem ígér jogi megfelelőséget kizárólag kódmódosítás alapján; a jogi és üzemeltetői jóváhagyások külső függőségek.
- Fizetés, telemedicina, klinikai karton és útvonaltervezés nem része a funkciónak.
- A felderítésben említett általános architektúra-tisztítás csak akkor szükséges, ha közvetlenül a fenti követelményeket szolgálja.
