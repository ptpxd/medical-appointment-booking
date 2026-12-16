# Feature Specification: Vendégfoglalás e-mailes megerősítéssel

**Feature Branch**: Nincs létrehozva (a `main` ágon, külön commitban)

**Created**: 2026-12-16

**Status**: Draft

**Input**: User description: „A páciens-bejelentkezést elhagyhatjuk szerintem.” Döntés: foglalás név + e-mail címmel, e-mailes megerősítéssel; a lemondás a levélben kapott hivatkozással történik; a szolgáltatói fiók megmarad.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Foglalás fiók nélkül, e-mailes megerősítéssel (Priority: P1)

A páciens a szakember oldalán kiválaszt egy szabad időpontot, megadja a nevét és e-mail címét, elfogadja az adatkezelést, és elküldi a kérést. Az időpontot a rendszer rövid ideig félreteszi neki, és megerősítő levelet küld. A levélben lévő hivatkozáson a páciens megerősíti a foglalást; ekkor válik véglegessé.

**Why this priority**: Ez váltja ki a páciensfiókot; enélkül fiók nélkül egyáltalán nem lehet foglalni.

**Independent Test**: Bejelentkezés nélkül végigvihető a foglalás → levél → megerősítés útvonal, és a szolgáltató a megerősített foglalást a páciens nevével és e-mail címével látja.

**Acceptance Scenarios**:

1. **Given** egy közzétett szakember szabad jövőbeli időpontja, **When** a látogató érvényes névvel, e-mail címmel és hozzájárulással foglalást kér, **Then** az időpont mások számára foglalt lesz, a látogató tájékoztatást kap, hogy 30 percen belül erősítse meg a levélben, és megerősítő levél indul.
2. **Given** egy függő foglalás, **When** a páciens a megerősítő hivatkozást megnyitja és megerősít, **Then** a foglalás véglegessé válik, és a megszokott foglalási értesítések elindulnak.
3. **Given** egy függő foglalás, **When** 30 perc alatt nem érkezik megerősítés, **Then** a foglalás lejár, és az időpont újra foglalható.
4. **Given** egy már megerősített vagy lejárt foglalás, **When** a megerősítő hivatkozást újra megnyitják, **Then** a rendszer érthetően közli az állapotot, és nem hoz létre új foglalást.

---

### User Story 2 - Foglalás kezelése és lemondása hivatkozással (Priority: P1)

A páciens a megerősítés után kapott levélben lévő kezelő hivatkozással megnézi foglalása részleteit, és a jövőbeli foglalást lemondhatja. Ha elvesztette a levelet, az e-mail címe megadásával új kezelő hivatkozásokat kérhet.

**Why this priority**: A lemondás lehetősége kötelező; fiók nélkül csak hivatkozással oldható meg.

**Independent Test**: Egy megerősített foglalás a kezelő hivatkozással lemondható; az időpont ezután újra foglalható; a hivatkozás-újrakérés semleges választ ad.

**Acceptance Scenarios**:

1. **Given** egy megerősített jövőbeli foglalás, **When** a páciens a kezelő hivatkozással lemondja, **Then** a foglalás lemondott lesz, az időpont felszabadul, és lemondási értesítés indul.
2. **Given** egy hamis vagy más foglaláshoz tartozó hivatkozás, **When** megnyitják, **Then** semmilyen foglalási adat nem jelenik meg.
3. **Given** bármilyen e-mail cím, **When** valaki kezelő hivatkozásokat kér rá, **Then** a válasz mindig ugyanaz („ha van foglalás, levelet küldünk”), és levél csak akkor megy ki, ha van jövőbeli foglalás az adott címmel.

---

### User Story 3 - Páciensfiók megszűnése a felületen (Priority: P2)

A felületen nincs többé páciensbelépés és „Foglalásaim” oldal; a regisztráció szolgáltatói regisztrációként jelenik meg, amelyet a kezelő jóváhagy.

**Why this priority**: A kettős (fiókos és fiók nélküli) útvonal összezavarná a felhasználókat.

**Independent Test**: Kijelentkezett látogatóként a navigációban nincs „Foglalásaim”, a foglaláshoz nem kér belépést a rendszer, a regisztrációs oldal szolgáltatóknak szól.

**Acceptance Scenarios**:

1. **Given** egy látogató, **When** a szakember oldalán foglal, **Then** nem kell belépnie.
2. **Given** a regisztrációs oldal, **When** megnyitják, **Then** egyértelműen szolgáltatói fiók létrehozására szolgál, jóváhagyási lépéssel.

---

### User Story 4 - A szolgáltató látja, ki foglalt (Priority: P2)

A szolgáltató a foglaláslistában látja a páciens nevét, e-mail címét és a foglalás állapotát magyarul (függő, megerősített, lemondott, lejárt).

**Why this priority**: Fiók nélkül ez az egyetlen módja, hogy a szolgáltató tudja, ki érkezik.

**Independent Test**: Vendégfoglalás után a szolgáltatói lista mutatja a nevet és e-mailt, az állapot magyarul jelenik meg.

**Acceptance Scenarios**:

1. **Given** egy vendégfoglalás, **When** a szolgáltató a foglalásait nézi, **Then** a páciens neve, e-mail címe és a magyar állapot látható.

### Edge Cases

- Két látogató ugyanarra az időpontra egyszerre kér foglalást: csak egy kérés kaphatja meg; a másik érthető üzenetet és más időpont választását kapja.
- Ugyanaz az űrlap kétszer elküldve (dupla kattintás, újratöltés): egyetlen foglalás jön létre.
- A megerősítő levél nem küldhető el (levelező hiba): a kérés függő marad, a küldés később újrapróbálódik; ha 30 percen belül sem érkezik megerősítés, a foglalás lejár.
- A levélküldés nincs beállítva: online foglalás nem indítható, a felület ezt jelzi; nem keletkezhet megerősíthetetlen foglalás.
- Visszaélés: egy e-mail címhez egyszerre legfeljebb 3 függő foglalás; címenként és e-mailenként a kérések száma korlátozott.
- Az időpont a megerősítés pillanatára már elmúlt: a megerősítés elutasul, az időpont nem foglalt tovább.
- A szolgáltató visszavonja a profilt vagy inaktiválja a szolgáltatást függő foglalás alatt: a megerősítés elutasul.
- Hibás e-mail formátum, túl hosszú név, hiányzó hozzájárulás: az űrlap a megadott adatokkal együtt hibaüzenetet mutat.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A rendszer MUST lehetővé tenni foglalás kérését bejelentkezés nélkül névvel (1–120 karakter), e-mail címmel (érvényes formátum, legfeljebb 254 karakter) és kötelező adatkezelési hozzájárulással.
- **FR-002**: A foglalási kérés MUST azonnal lefoglalja az időpontot mások elől, és „megerősítésre vár” állapotba kerül 30 percig.
- **FR-003**: A rendszer MUST megerősítő levelet küldeni egy egyszer használható célú, nem kitalálható megerősítő hivatkozással.
- **FR-004**: A megerősítés MUST csak a függő foglalásra, a határidőn belül, továbbra is foglalható (közzétett szolgáltató, aktív szolgáltatás, jövőbeli időpont) helyzetben sikerülhet; a megerősítés kifejezett gombnyomással történik, nem a hivatkozás puszta megnyitásával.
- **FR-005**: A határidőn túl meg nem erősített foglalás MUST automatikusan lejárjon, és az időpont újra foglalható legyen.
- **FR-006**: Megerősítéskor a rendszer MUST elindítani a meglévő foglalási eseményeket és értesítéseket; függő állapotban nem indulhat foglalási értesítés.
- **FR-007**: A megerősítés után a páciens MUST kapjon kezelő hivatkozást, amellyel a foglalás részletei megtekinthetők és a jövőbeli foglalás lemondható.
- **FR-008**: A lemondás MUST felszabadítsa az időpontot (ha az továbbra is foglalható), és lemondási eseményt indítson.
- **FR-009**: Bárki MUST kérhessen kezelő hivatkozásokat egy e-mail címre; a válasz nem árulhatja el, van-e foglalás.
- **FR-010**: Ugyanaz a kérés (azonos űrlapazonosító, időpont, név, e-mail) MUST egyetlen foglalást eredményezzen; azonos azonosító eltérő adatokkal ütközésként utasítandó el.
- **FR-011**: A rendszer MUST korlátozni a visszaélést: e-mail címenként legfeljebb 3 egyidejű függő foglalás, valamint kérésszám-korlát címenként és e-mailenként.
- **FR-012**: Ha a levélküldés vagy a hivatkozás-aláírás nincs beállítva, az online foglalás MUST ne legyen indítható, és a felület ezt érthetően jelezze.
- **FR-013**: A felület MUST ne kínáljon páciensbelépést és „Foglalásaim” oldalt; a regisztráció szolgáltatói regisztrációként jelenik meg.
- **FR-014**: A szolgáltatói foglaláslista MUST mutassa a páciens nevét, e-mail címét és a foglalás állapotát magyarul.
- **FR-015**: A páciens e-mail címe és neve MUST ne jelenjen meg nyilvános oldalon, és csak az érintett szolgáltató és a páciens láthassa.
- **FR-016**: A levelek MUST tartalmazzák a szakember nevét, a szolgáltatást és az időpontot magyar idő szerint.

### Key Entities

- **Foglalás**: kiegészül a vendég nevével, e-mail címével, a hozzájárulás idejével, a megerősítési határidővel és a megerősítés idejével; új állapotok: megerősítésre vár, lejárt.
- **Kimenő levél**: a kiküldendő megerősítő, kezelő és listázó levelek sora, újrapróbálással és állapottal; a hivatkozást nem tárolja, hanem küldéskor állítja elő.
- **Értesítés**: címzettje lehet fiók nélküli e-mail cím is.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Egy látogató fiók nélkül 2 percen belül el tud küldeni egy foglalási kérést a szakember oldaláról.
- **SC-002**: 100 egyidejű kérés ugyanarra az időpontra legfeljebb egy függő vagy megerősített foglalást eredményez.
- **SC-003**: A meg nem erősített foglalások időpontja a határidő után legfeljebb 2 percen belül újra foglalható.
- **SC-004**: Hamis, módosított vagy más foglaláshoz tartozó hivatkozással 0 esetben jelenik meg foglalási adat vagy történik állapotváltozás.
- **SC-005**: A hivatkozás-újrakérés válasza azonos létező és nem létező foglalás esetén.

## Assumptions

- A megerősítési határidő 30 perc (beállítható); ennél rövidebb idő a levelek késése miatt kockázatos.
- A kezelő hivatkozás a foglalás élettartama alatt érvényes; nincs külön lejárata, mert a foglalás azonosítójához és titkos kulcshoz kötött.
- A meglévő páciensfiókos REST API (`/api/bookings`) gépi ügyfelek számára átmenetileg megmarad, a felület nem használja; későbbi eltávolítása külön döntés.
- A meglévő páciensfiókok nem törlődnek; ezek „jóváhagyásra váró” fiókként szolgálnak a szolgáltatói jogosultság kéréséhez.
- Helyi fejlesztéshez levélfogó szolgáltatás (Mailpit) áll rendelkezésre, éles levelezővel való próba külön üzemeltetési feladat.
- Lemondási határidő nincs: a jövőbeli foglalás a kezdésig lemondható (meglévő szabály).
