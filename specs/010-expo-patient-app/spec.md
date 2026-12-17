# Feature Specification: Páciensalkalmazás webre és mobilra (Expo)

**Feature Branch**: Nincs létrehozva (a `main` ágon, külön commitban)

**Created**: 2026-12-17

**Status**: Draft

**Input**: User description: „Azt szeretném, hogy expo.dev-et (React Native) használj a web alkalmazáshoz és a mobilalkalmazáshoz, ha látsz valahol hiányosságot, akkor azt is egészítsd ki.” Tisztázás (2026-12-17): az Expo-alkalmazás a **páciensoldalt** fedi le Androidon, iOS-en és weben; a szolgáltatói portál és a kezelői felület a meglévő weboldalon marad. Háttér: a szakdolgozati témabejelentő Expo (React Native) frontendet ír elő; a szerveroldali gépi felület a spec 009-ben készült el.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Szakember keresése és időpont foglalása az alkalmazásból (Priority: P1)

A páciens megnyitja az alkalmazást (telefonon vagy böngészőben), név vagy szolgáltatás szerint, illetve ellátáskategória alapján szakembert keres, megnézi az adatlapját (cím, leírás, szolgáltatások, szabad időpontok, értékelés), kiválaszt egy időpontot, megadja a nevét és az e-mail címét, elfogadja az adatkezelést, és elküldi a foglalási kérést. Az alkalmazás jelzi, hogy a foglalás megerősítésre vár, meddig, és hogy a levélben kapott hivatkozással kell megerősítenie.

**Why this priority**: Ez a témabejelentő fő funkciója (időpontok böngészése és foglalása) a kért kliensen; enélkül az alkalmazásnak nincs értelme.

**Independent Test**: Egy közzétett szakember szabad időpontjára az alkalmazásból foglalást kérni; a szakember időpontja foglalt lesz, és megerősítő levél érkezik.

**Acceptance Scenarios**:

1. **Given** közzétett szakemberek, **When** a páciens keresőszót ír vagy kategóriát választ és keres, **Then** a találati lista a szakember nevét, címét, szolgáltatásait és (ha van) átlagértékelését mutatja; ha nincs találat, ezt csak tényleges keresés után írja ki.
2. **Given** egy szakember adatlapja, **When** a páciens szolgáltatást választ, **Then** a szolgáltatás jövőbeli szabad időpontjai időrendben, magyar idő szerint, napokra csoportosítva jelennek meg; ha nincs szabad időpont, ezt érthetően közli.
3. **Given** egy kiválasztott szabad időpont, **When** a páciens érvényes névvel, e-mail címmel és hozzájárulással foglal, **Then** az alkalmazás a „nézze meg a leveleit” képernyőre lép a megerősítési határidővel, és az ismételt gombnyomás nem hoz létre második foglalást.
4. **Given** hiányos vagy hibás adatok, **When** a páciens foglal, **Then** az alkalmazás mezőnként, magyarul jelzi a hibát, a beírt adatok megmaradnak.
5. **Given** egy időközben elkelt időpont, **When** a páciens foglal rá, **Then** az alkalmazás közli, hogy az időpont már nem foglalható, és felkínálja ugyanannál a szakembernél a következő szabad időpontokat, amelyekre egy érintéssel átválthat.

---

### User Story 2 - Megerősítés és foglalás kezelése az alkalmazásban (Priority: P1)

A páciens a levélben kapott hivatkozást megnyitja az alkalmazásban (vagy bemásolja), így megerősíti a foglalást. Utána az alkalmazásban látja a foglalás részleteit, áttehet egy másik szabad időpontra ugyanannál a szakembernél, vagy lemondhatja. A megerősített foglalásait az eszköz megjegyzi („Foglalásaim”), így később a levél nélkül is elérheti őket; ha elvesztette a hivatkozást, újat kérhet e-mailben.

**Why this priority**: A témabejelentő a lemondást és a módosítást a foglalással együtt követeli meg; megerősítés nélkül a foglalás 30 perc után elvész.

**Independent Test**: Egy függő foglalást a levélben kapott hivatkozással az alkalmazásban megerősíteni, majd ugyanott áttenni egy másik időpontra és lemondani.

**Acceptance Scenarios**:

1. **Given** egy függő foglalás megerősítő hivatkozása, **When** a páciens az alkalmazásban megnyitja vagy beilleszti, **Then** a foglalás megerősített lesz, és az alkalmazás a foglalás részleteit mutatja (szakember, cím, szolgáltatás, időpont, állapot).
2. **Given** egy megerősített foglalás, **When** a páciens a megerősítés után bezárja és újranyitja az alkalmazást, **Then** a foglalás a „Foglalásaim” listában szerepel, és onnan megnyitható.
3. **Given** egy megerősített jövőbeli foglalás, **When** a páciens a felkínált szabad időpontok közül egyet választ és megerősíti a módosítást, **Then** a foglalás az új időpontra kerül, az alkalmazás a korábbi időpontot is mutatja, és tájékoztat a kiküldött értesítő levélről.
4. **Given** egy módosítás, amelynek új időpontja közben elkelt, **When** a páciens elküldi, **Then** a foglalás változatlan marad, az alkalmazás ezt közli, és frissített időpontlistát kínál.
5. **Given** egy megerősített jövőbeli foglalás, **When** a páciens a megerősítő kérdés után lemondja, **Then** a foglalás lemondott állapotú lesz, a módosítás és a lemondás lehetősége eltűnik.
6. **Given** egy lejárt, hamis vagy megváltozott hivatkozás, **When** a páciens megnyitja, **Then** az alkalmazás érthetően közli, hogy a hivatkozás nem érvényes, és felajánlja új kezelő hivatkozás kérését; más foglalásról semmit nem árul el.
7. **Given** a páciens e-mail címe, **When** új kezelő hivatkozást kér, **Then** az alkalmazás mindig ugyanazt a semleges visszajelzést adja, függetlenül attól, hogy a címhez tartozik-e foglalás.

---

### User Story 3 - Ajánlott időpontok (Priority: P2)

A páciens ellátáskategóriát, kiinduló települést és (opcionálisan) időszakot választ naptárból, és az alkalmazás a közelség és az időpont szerint rangsorolt szabad időpontokat ajánl, amelyekből egy érintéssel foglalhat.

**Why this priority**: A témabejelentő az ajánlott időpontokat önálló funkcióként nevezi meg; a weboldalon már létezik, az alkalmazásból is el kell érni.

**Independent Test**: Kategória és település megadásával ajánlást kérni, és egy ajánlott időpontra a foglalási űrlapra lépni.

**Acceptance Scenarios**:

1. **Given** egy kategória, egy település (a beépített magyar településlistából, gépelés közbeni javaslattal) és időszak, **When** a páciens ajánlást kér, **Then** a találatok a település távolsága, majd az időpont szerint rendezve jelennek meg a szakember nevével, címével, a szolgáltatással, az időponttal és a távolsággal.
2. **Given** kategória nélküli vagy ismeretlen településsel indított kérés, **When** a páciens elküldi, **Then** az alkalmazás megmondja, mit kell javítani; „nincs találat” csak tényleges keresés után jelenik meg.
3. **Given** egy ajánlott időpont, **When** a páciens kiválasztja, **Then** a foglalási űrlap ezzel az időponttal nyílik meg.
4. **Given** egy időszak, amelynek vége a kezdete előtt van vagy egy évnél hosszabb, **When** a páciens ajánlást kér, **Then** az alkalmazás érthető hibát ad.

---

### User Story 4 - Vélemények megtekintése és írása (Priority: P3)

A páciens a szakember adatlapján látja az átlagértékelést, a vélemények számát és a legutóbbi véleményeket (becenév, csillag, dátum, szöveg), és véleményt írhat, amelyet a levélben kapott hivatkozással erősít meg.

**Why this priority**: Kiegészítő funkció; a meglévő weboldali szabályokat követi.

**Independent Test**: Egy lezajlott, megerősített foglalással rendelkező e-mail címmel véleményt küldeni az alkalmazásból, megerősíteni a levélből, és megnézni a megjelenését.

**Acceptance Scenarios**:

1. **Given** közzétett vélemények, **When** a páciens megnyitja az adatlapot, **Then** az átlag (egy tizedesre), a darabszám és a vélemények megjelennek; e-mail cím soha.
2. **Given** a vélemény űrlapja, **When** a páciens beküldi, **Then** a válasz mindig ugyanaz a semleges üzenet; hibás mezőknél (becenév, 1–5 csillag, szöveg, e-mail) mezőnkénti hiba jelenik meg.
3. **Given** egy vélemény-megerősítő hivatkozás, **When** a páciens az alkalmazásban megnyitja, **Then** az alkalmazás közli az eredményt (közzétéve vagy nem erősíthető meg).

---

### User Story 5 - Ugyanaz az alkalmazás telefonon és böngészőben (Priority: P2)

Ugyanaz a páciensalkalmazás Android és iOS telefonon, valamint asztali és mobil böngészőben is használható, azonos funkciókkal, az adott képernyőmérethez igazodó elrendezéssel.

**Why this priority**: A felhasználó kifejezett kérése, hogy a webes és a mobil felület ugyanabból a kliensből készüljön.

**Independent Test**: Ugyanazt a foglalási folyamatot végigvinni böngészőben és egy telefonos futtatókörnyezetben.

**Acceptance Scenarios**:

1. **Given** egy böngésző, **When** a páciens megnyitja az alkalmazás webes címét, **Then** minden páciensfunkció (keresés, adatlap, ajánlás, foglalás, megerősítés, kezelés, vélemény) elérhető.
2. **Given** a levélben kapott hivatkozás böngészőben, **When** a páciens rákattint, **Then** az eddig is működő weboldali megerősítés és kezelés változatlanul működik; ha az alkalmazásbeli megnyitás be van állítva, a levél emellett egy „megnyitás az alkalmazásban” hivatkozást is tartalmaz.
3. **Given** megszakadt hálózat vagy nem elérhető kiszolgáló, **When** a páciens bármely műveletet indít, **Then** az alkalmazás magyarul jelzi a hibát, újrapróbálást kínál, és nem jelez hamis sikert.

---

### Edge Cases

- A foglalás elküldése után a hálózat megszakad, a válasz nem érkezik meg: az újraküldés ugyanazzal a kérésazonosítóval történik, így nem jön létre második foglalás.
- A megerősítési határidő lejárt, mire a páciens a hivatkozást megnyitja: az alkalmazás közli, hogy a foglalás lejárt, és visszavezet az időpontválasztáshoz.
- A „Foglalásaim” listában lévő foglalást közben a weboldalon lemondták vagy módosították: megnyitáskor az aktuális állapot látszik; lemondott vagy lezajlott foglalás eltávolítható a listából.
- A páciens törli a „Foglalásaim” listát vagy másik eszközt használ: a foglalások nem vesznek el, a levélben lévő hivatkozással vagy új kezelő hivatkozás kérésével újra elérhetők.
- A szakembernek nincs koordinátája vagy a térkép nem tölthető be: a cím szövegesen megjelenik, a térkép hiánya nem akadályozza a foglalást.
- A levélküldés nincs beállítva a kiszolgálón: a foglalás és a véleményírás gombja helyett érthető „most nem érhető el” üzenet jelenik meg.
- Túl sok kérés: az alkalmazás közli, hogy később próbálja újra, és nem ismétel automatikusan végtelenül.
- A szakember adatlapja közben visszavonásra került: „nem található” üzenet és visszalépés a keresőhöz.
- Hosszú nevek, ékezetes szöveg, kis képernyő és nagyított betűméret: a szöveg nem csúszik ki, a vezérlők elérhetők.

## Requirements *(mandatory)*

### Functional Requirements

**Kliens és platformok**

- **FR-001**: A páciensalkalmazás MUST egyetlen közös kódbázisból fusson Androidon, iOS-en és böngészőben, azonos funkciókkal.
- **FR-002**: Az alkalmazás teljes felülete MUST magyar nyelvű legyen; időpontok Europe/Budapest idő szerint, magyar formátumban jelennek meg.
- **FR-003**: Az alkalmazás MUST NOT igényeljen fiókot vagy belépést; a szolgáltatói és kezelői funkciók nem részei az alkalmazásnak, ezekhez a weboldalra mutató hivatkozás elegendő.
- **FR-004**: A kiszolgáló címe MUST beállítható legyen (fejlesztői és éles környezet), forráskód-módosítás nélkül.

**Keresés és adatlap**

- **FR-005**: A páciens MUST tudjon szöveg (név, leírás, szolgáltatás) és ellátáskategória szerint közzétett szakembert keresni; a találat nevet, címet, szolgáltatásokat, átlagértékelést és véleményszámot mutat.
- **FR-006**: A szakember adatlapja MUST mutassa a nevet, leírást, nyilvános elérhetőséget, címet, a hely térképes megjelenítését vagy külső térképalkalmazásban való megnyitását, a rendelőfotókat, a szolgáltatásokat (név, időtartam, kategória), a kiválasztott szolgáltatás szabad időpontjait és a véleményeket.
- **FR-007**: A gépi felület MUST a szakemberekről csak nyilvános adatot adjon (belső azonosítók, fiókadatok, állapotmezők nélkül), és MUST biztosítsa a kereséshez, a kategóriákhoz és a fotólistához szükséges adatokat bejelentkezés nélkül.

**Foglalás, megerősítés, kezelés**

- **FR-008**: A foglalás MUST a spec 006/009 szabályait kövesse (név, e-mail, hozzájárulás, 30 perces megerősítés, idempotencia, legfeljebb 3 függő foglalás címenként); az alkalmazás egy foglalási kísérlethez egy kérésazonosítót használ, újrapróbáláskor ugyanazt.
- **FR-009**: Az alkalmazás MUST tudja a levélben kapott megerősítő, kezelő és vélemény-megerősítő hivatkozásokat megnyitni: közvetlen alkalmazásbeli megnyitással (ha be van állítva) és a hivatkozás beillesztésével is.
- **FR-010**: Az alkalmazás MUST mutassa a foglalás részleteit, és MUST tegye lehetővé a módosítást ugyanannál a szakembernél ugyanarra a szolgáltatásra egy szabad jövőbeli időpontra, valamint a lemondást megerősítő kérdés után.
- **FR-011**: Az alkalmazás MUST az eszközön megőrizze a páciens által megnyitott foglalások kezelési adatait („Foglalásaim”), csak ezen az eszközön; a páciens MUST tudja egyenként és egyszerre törölni őket. Más eszközre vagy a kiszolgálóra ezek nem kerülnek.
- **FR-012**: Az alkalmazás MUST tegye lehetővé új kezelő hivatkozás kérését e-mail címre, semleges visszajelzéssel.
- **FR-013**: Ha a kiszolgálón be van állítva az alkalmazás hivatkozási címe, a foglalási és vélemény-levelek MUST a meglévő webes hivatkozás mellett „megnyitás az alkalmazásban” hivatkozást is tartalmazzanak; beállítás nélkül a levelek változatlanok.

**Ajánlás**

- **FR-014**: A páciens MUST tudjon ajánlást kérni ellátáskategória, kiinduló település (a beépített listából, javaslattal) és opcionális naptári időszak (óra nélkül, legfeljebb egy év) alapján; a találatok távolság, majd időpont szerint rendezettek, és foglalásra vezetnek.
- **FR-015**: A gépi felület MUST a weboldallal azonos módon adjon ajánlást kategória, település és időszak alapján (koordináta kézi megadása nélkül), a megjelenítéshez szükséges adatokkal (szakember neve, címe, szolgáltatás, időpont, távolság).

**Vélemények**

- **FR-016**: Az alkalmazás MUST megjelenítse az átlagot, a darabszámot és a legutóbbi véleményeket, és MUST tegye lehetővé vélemény beküldését és megerősítését a spec 007 szabályai szerint.

**Hibák és minőség**

- **FR-017**: Az alkalmazás MUST minden hibát magyarul, a hiba típusának megfelelően jelezzen (érvénytelen bemenet mezőnként, nem található, ütközés alternatívákkal, túl sok kérés, nem elérhető, hálózati hiba); hamis sikerjelzés nem lehet.
- **FR-018**: Az alkalmazás MUST megfeleljen az alapvető akadálymentességi elvárásoknak: minden vezérlőnek van felolvasható címkéje, a betűméret-nagyítás nem töri el az elrendezést, a műveletek billentyűzettel is elérhetők a webes változatban.
- **FR-019**: A felhasználói és szakemberi adatok MUST szövegként jelenjenek meg (értelmezett jelölés nélkül).
- **FR-020**: A weboldal meglévő viselkedése (páciensoldali oldalak, levelek hivatkozásai, szolgáltatói portál, kezelői felület) MUST változatlan maradjon, a levelek opcionális alkalmazás-hivatkozásán kívül.

### Key Entities

- **Szakember (nyilvános nézet)**: név, leírás, nyilvános elérhetőség, cím, koordináta (ha van), szolgáltatások, átlagértékelés és darabszám, fotók.
- **Ellátáskategória**: név; csak a közzétett szolgáltatásokban előforduló kategóriák látszanak.
- **Szabad időpont**: azonosító, szolgáltatás, kezdés, befejezés.
- **Ajánlás**: szakember, szolgáltatás, időpont, távolság a kiinduló településtől.
- **Mentett foglalás (eszközön)**: foglalás azonosítója, kezelő jelsor, utoljára látott szakember, szolgáltatás és időpont; csak az eszközön tárolódik.
- **Hivatkozás**: megerősítő, kezelő vagy vélemény-megerősítő; foglalás- vagy vélemény-azonosító és jelsor.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Egy új felhasználó az alkalmazás megnyitásától a foglalási kérés elküldéséig 3 percen belül eljut, segítség nélkül.
- **SC-002**: A teljes páciensfolyamat (keresés → adatlap → foglalás → megerősítés → módosítás → lemondás, valamint ajánlás és vélemény) böngészőben és legalább egy telefonos platformon végigvihető, azonos eredménnyel.
- **SC-003**: Ugyanannak a foglalási kérésnek a megismétlése (pl. dupla érintés, hálózati újrapróbálás) 100%-ban egyetlen foglalást eredményez.
- **SC-004**: Az ismert hibahelyzetek 100%-a magyar, a helyzetnek megfelelő üzenetet ad; 0 esetben jelenik meg sikerjelzés sikertelen művelet után.
- **SC-005**: A gépi felület szakember-, ajánlás- és véleményválaszaiban 0 esetben szerepel belső azonosító, fiókadat vagy más páciens adata.
- **SC-006**: A weboldal meglévő ellenőrzései változtatás nélkül sikeresek maradnak.
- **SC-007**: Az alkalmazás alapfunkcióit (gépi felület ügyfele, hivatkozás-értelmezés, űrlap-ellenőrzés, fő képernyők) automatikus ellenőrzések fedik le, amelyek a meglévő ellenőrzésekkel együtt futnak.

## Assumptions

- A páciensoldali weboldal (Thymeleaf) megmarad a levelek hivatkozásainak elsődleges célpontjaként és tartalék felületként; kivezetése nem része ennek a változtatásnak. Az alkalmazás webes változata önálló címen fut (fejlesztésben külön porton), a kiszolgáló gépi felületét hívja.
- A szolgáltatói portál és a kezelői felület a weboldalon marad (tisztázás: 2026-12-17); az alkalmazás ezekre csak hivatkozik.
- Az alkalmazás hivatkozási címe (közvetlen megnyitás) üzemeltetési beállítás; alapértelmezés szerint nincs beállítva, ilyenkor a beillesztéses megnyitás működik.
- A térkép a weboldalhoz hasonlóan OpenStreetMap-alapú; ha az adott platformon a beágyazott térkép nem elérhető, külső térképalkalmazásban/böngészőben nyitható meg a hely.
- Push-értesítés, offline foglalás és alkalmazásbolti közzététel nem része ennek a változtatásnak; az értesítés e-mailben történik, a telefonos próba fejlesztői futtatókörnyezetben történik.
- A „Foglalásaim” lista csak kényelmi funkció; a foglalás hiteles állapota mindig a kiszolgálóé.
