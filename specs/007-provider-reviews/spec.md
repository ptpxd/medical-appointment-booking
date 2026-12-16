# Feature Specification: Vélemények a szakemberekről

**Feature Branch**: Nincs létrehozva (a `main` ágon, külön commitban)

**Created**: 2026-12-16

**Status**: Draft

**Input**: User description: „Lehessen véleményt létrehozni … véleményt e-mail címes megerősítéssel lehessen közzétenni, valamint egy megadott nicknévvel (csak a nicknév látszódjon).” Döntések: 1–5 csillag + szöveg; csak lezajlott foglalás után; szakemberenként egy e-mail címmel egy vélemény; kezelői moderálás.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Vélemény írása e-mailes megerősítéssel (Priority: P1)

Aki egy szakembernél már járt (megerősített, lezajlott foglalása volt), a szakember oldalán becenévvel, 1–5 csillaggal és szöveggel véleményt küld, megadva a foglaláskor használt e-mail címét. A vélemény a levélben kapott hivatkozással történő megerősítés után jelenik meg, csak a becenévvel.

**Why this priority**: Ez a funkció lényege; e-mailes megerősítés nélkül bárki bárki nevében írhatna.

**Independent Test**: Lezajlott foglalás e-mail címével beküldött vélemény a megerősítés után megjelenik a szakember oldalán, az e-mail cím nélkül.

**Acceptance Scenarios**:

1. **Given** egy e-mail címhez tartozó lezajlott, megerősített foglalás a szakembernél, **When** az illető véleményt küld, **Then** megerősítő levelet kap, és a vélemény megerősítés után nyilvános.
2. **Given** egy e-mail cím foglalás nélkül, **When** véleményt küldenek vele, **Then** a válasz ugyanaz („ha jogosult, levelet küldtünk”), de levél nem megy ki, és vélemény nem jelenik meg.
3. **Given** egy már megjelent vélemény, **When** ugyanazzal az e-mail címmel újat küldenek ugyanarról a szakemberről és megerősítik, **Then** az új vélemény felváltja a régit (szakemberenként egy vélemény e-mail címenként).
4. **Given** egy megerősítetlen vélemény, **When** 48 óra eltelik, **Then** a megerősítő hivatkozás érvénytelenné válik.

---

### User Story 2 - Vélemények megjelenítése (Priority: P1)

A látogató a szakember oldalán látja az átlagos értékelést, a vélemények számát és a legutóbbi véleményeket (becenév, csillag, dátum, szöveg); a keresési találatokban az átlag és a darabszám látszik.

**Why this priority**: A vélemény csak akkor ér valamit, ha a döntéshez látható.

**Independent Test**: Közzétett vélemények után az átlag és a lista megjelenik; rejtett vagy megerősítetlen vélemény nem.

**Acceptance Scenarios**:

1. **Given** három közzétett vélemény (5, 4, 3), **When** a látogató a szakember oldalát nézi, **Then** „4,0 (3 vélemény)” és a három vélemény látszik.
2. **Given** egy vélemény HTML-kódot tartalmaz, **When** megjelenik, **Then** szövegként látszik, nem fut le.

---

### User Story 3 - Moderálás (Priority: P2)

A szakember a saját véleményei közül jelentheti a nem megfelelőt. A kezelő látja a jelentett véleményeket (és a többit), elrejtheti vagy visszaállíthatja őket.

**Why this priority**: Nyilvános tartalomnál kötelező a visszaélések kezelése, de a funkció nélküle is kipróbálható.

**Independent Test**: A szakember jelenti a véleményt; a kezelő elrejti; a vélemény eltűnik a nyilvános oldalról és az átlagból.

**Acceptance Scenarios**:

1. **Given** egy közzétett vélemény, **When** a szakember jelenti, **Then** a kezelői listában jelentettként látszik, nyilvánosan továbbra is megjelenik.
2. **Given** egy vélemény, **When** a kezelő elrejti, **Then** nem jelenik meg nyilvánosan és nem számít az átlagba; visszaállítás után ismét megjelenik.
3. **Given** egy szakember, **When** más szakember véleményét próbálja jelenteni, **Then** a művelet elutasul.

### Edge Cases

- A becenév vagy szöveg túl hosszú/üres, a csillag 1–5-ön kívül van: az űrlap hibát mutat, a beírt adatok megmaradnak.
- Hamis, módosított vagy más célú megerősítő hivatkozás: nem jelenít meg adatot, nem tesz közzé semmit.
- A megerősítés pillanatára a jogosultság megszűnt (pl. a foglalás adatait törölték): a megerősítés elutasul.
- Ugyanazzal az e-mail címmel tömeges beküldés: kérésszám-korlát címenként és e-mailenként; e-mailenként legfeljebb 3 megerősítetlen vélemény.
- A szakember profilja nem közzétett: vélemény nem küldhető és nem jelenik meg.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A látogató MUST küldhessen véleményt becenévvel (2–40 karakter), 1–5 csillaggal, szöveggel (1–2000 karakter) és e-mail címmel egy közzétett szakemberről.
- **FR-002**: Megerősítő levél MUST csak akkor menjen ki, ha az e-mail címhez a szakembernél megerősített és már lezajlott foglalás tartozik; a válasz minden esetben azonos.
- **FR-003**: A vélemény MUST csak a levélben kapott hivatkozással, kifejezett gombnyomással, 48 órán belül történő megerősítés után legyen nyilvános.
- **FR-004**: Nyilvánosan MUST csak a becenév, a csillag, a dátum és a szöveg jelenjen meg; az e-mail cím soha.
- **FR-005**: Szakemberenként és e-mail címenként MUST legfeljebb egy megjelenő vélemény legyen; az újabb megerősített vélemény felváltja a régit.
- **FR-006**: A szakember oldala MUST mutassa az átlagot (egy tizedesre), a darabszámot és a legutóbbi 20 véleményt; a keresési kártya az átlagot és a darabszámot.
- **FR-007**: A szakember MUST jelenthesse a saját profiljához tartozó véleményt; más szakemberét nem.
- **FR-008**: A kezelő MUST láthassa a véleményeket (a jelentetteket elöl), és elrejthesse vagy visszaállíthassa őket; a rejtett vélemény nem számít az átlagba.
- **FR-009**: A rendszer MUST korlátozza a visszaélést: kérésszám-korlát címenként és e-mailenként, legfeljebb 3 megerősítetlen vélemény e-mail címenként.
- **FR-010**: A vélemény funkció MUST csak akkor legyen elérhető, ha az e-mailes megerősítés működik (ugyanaz a feltétel, mint a vendégfoglalásnál).

### Key Entities

- **Vélemény**: szakember, e-mail cím (nem nyilvános), becenév, csillag, szöveg, állapot (megerősítésre vár / közzétett / rejtett), jelentés ideje, létrehozás és megerősítés ideje.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Egy jogosult páciens 2 percen belül elküldi és megerősíti a véleményét.
- **SC-002**: Nem jogosult e-mail címmel 0 vélemény jelenik meg, és a válaszból nem derül ki a jogosultság.
- **SC-003**: Az e-mail cím 0 nyilvános oldalon jelenik meg.
- **SC-004**: Elrejtés után a vélemény azonnal (a következő oldalbetöltéskor) eltűnik a nyilvános oldalról és az átlagból.

## Assumptions

- „Lezajlott foglalás”: megerősített (nem lemondott) foglalás, amelynek kezdete elmúlt.
- A fiókos (régi) páciensfoglalások e-mail címe is jogosít, ha a fiók e-mail címe egyezik.
- A megerősítetlen véleményeket 48 óra után a rendszer törli.
- A rejtett vélemény újbóli beküldése és megerősítése után az új vélemény ismét közzétett; a kezelő újra elrejtheti.
- Válasz a véleményekre (szakemberi reakció) nem része ennek a változtatásnak.
