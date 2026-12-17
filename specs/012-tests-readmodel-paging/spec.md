# Feature Specification: Valódi tesztek, ajánlási olvasómodell, lapozott foglaláslista és felderített hibák javítása

**Feature Branch**: `012-tests-readmodel-paging`
**Created**: 2026-12-17
**Status**: Draft
**Input**: „Akkor a második pontot kérlek készítsd el. Előtte derítsd fel, hogy van-e valamilyen hiányosság jelenleg vagy hiba, amit javítani kellene.” A „második pont” (2026-12-17-i hiányelemzés): a csak típuslétezést ellenőrző tesztek cseréje valódira, az ajánló rangsorolásának alapos tesztelése, a használatlan ajánlási vetület (olvasómodell) sorsa, lapozás a foglalási listákban.

Döntések (2026-12-17, a felhasználó távollétében a javasolt opciók szerint):
- Az ajánlási vetület **használatba kerül** (a szakdolgozati terv javaslata): az ajánlás a vetületből olvas, eseményvezérelt frissítéssel és időszakos újraépítéssel; a végleges szűrés az élő adaton történik, így foglalt vagy lezárt időpont soha nem kerül az ajánlások közé.
- A rangsor szabálya **nem változik** (távolság, azon belül a legkorábbi kezdés), mert erre a mobilalkalmazás szerződése épül; csak determinisztikussá és dokumentálttá válik.
- A szolgáltatói foglaláslista **közelgő/korábbi** nézetre bontva, oldalanként 20 tétellel lapoz.

## Felderítés (2026-12-17)

| Azonosító | Megállapítás | Hatás |
|---|---|---|
| H1 | A `booking.events` sor minden foglalási eseményt megkap, de alapbeállításban (vetület kikapcsolva) senki nem olvassa | A RabbitMQ-sor korlát nélkül nő |
| H2 | A szolgáltatói foglaláslista (portál és gépi felület) a **teljes** foglalástáblát beolvassa, és memóriában szűr; a sorrend nem determinisztikus; foglalásonként külön lekérdezések | Lassul a foglalások számával; a lista sorrendje véletlenszerű |
| H3 | A gépi szolgáltatói profilvégpont (`PUT /api/provider/profile`) szabad címet, tetszőleges koordinátát és időzónát fogad, és a helyet „pontosnak” jelöli | Megkerüli a településlistát és a 25 km-es jelölőszabályt (spec 011), ellentmond a termékdöntésnek |
| H4 | Három teszt csak azt ellenőrzi, hogy egy osztály létezik | Hamis biztonságérzet; a dolgozatban gyenge pont |
| H5 | Az `AppointmentRankerTest` egyetlen esetet néz; a rangsor holtversenynél nem determinisztikus; a rangsorolás két helyen (rangsoroló és ajánlószolgáltatás) külön van leírva | Az ajánlás sorrendje azonos távolságnál és időpontnál ingadozhat |
| H6 | Az ajánlási vetületet csak a foglalási események frissítik, az új/lezárt időpontokat nem; semmi nem olvassa | Halott kód, amely félrevezető a dolgozat eseményvezérelt részében |
| H7 | (Ma javítva) A rendelő adatlapja munkamenet nélkül a naptár után félbeszakadt | Lefedi a `ProviderDetailPageIntegrationTest` |

## User Scenarios & Testing *(mandatory)*

### User Story 1 – Megbízható ajánlás az olvasómodellből (Priority: P1)

A páciens ajánlott időpontokat kér (település, kategória, időszak). Az eredmény egy, a foglalási eseményekből és időszakos újraépítésből karbantartott olvasómodellből jön, de csak ténylegesen foglalható időpontot mutat.

**Independent Test**: Időpontok létrehozása → az olvasómodell frissül → az ajánlás megmutatja; az egyik időpont lefoglalása/lezárása → az ajánlás azonnal nem mutatja (akkor sem, ha az olvasómodell még nem frissült).

**Acceptance Scenarios**:
1. **Given** a szolgáltató a portálon vagy a gépi felületen új időpontot hoz létre, **When** a művelet sikeresen lezárul, **Then** az időpont az ajánlásban azonnal megjelenik (a vetület a művelet után frissül).
2. **Given** egy időpont az olvasómodellben még szabadként szerepel, de közben lefoglalták, lezárták, a szolgáltatás inaktív vagy a profil nem közzétett, **When** a páciens ajánlást kér, **Then** az időpont nem jelenik meg.
3. **Given** egy foglalás lejár vagy lemondják (az időpont újra szabad), **When** legkésőbb az időszakos újraépítés lefut (alapból 30 másodperc), vagy megérkezik a foglalási esemény, **Then** az időpont újra ajánlható.
4. **Given** ugyanaz az esemény kétszer érkezik, **Then** a vetület egyszer frissül (idempotencia).
5. **Given** a RabbitMQ nincs bekapcsolva, **Then** a vetület akkor is karbantartott (újraépítés és a szolgáltatói műveletek utáni frissítés), és nem halmozódnak fel olvasatlan üzenetek.

### User Story 2 – Determinisztikus, dokumentált rangsor (Priority: P1)

**Acceptance Scenarios**:
1. **Given** különböző távolságú rendelők, **Then** a közelebbi előbb jön.
2. **Given** azonos távolság, **Then** a korábban kezdődő időpont előbb jön.
3. **Given** azonos távolság és kezdés, **Then** a sorrend minden kérésnél azonos (az időpont azonosítója dönt).
4. **Given** üres jelöltlista, **Then** üres eredmény, hiba nélkül.
5. A távolságszámítás ismert városok között (pl. Budapest–Debrecen ≈ 194 km) 1 km-en belül pontos, és szimmetrikus.

### User Story 3 – Lapozott szolgáltatói foglaláslista (Priority: P2)

A szolgáltató a „Foglalások” oldalon alapból a közelgő foglalásait látja időrendben, külön a korábbiakat fordított időrendben, oldalanként 20 tétellel.

**Acceptance Scenarios**:
1. **Given** 25 közelgő foglalás, **Then** az első oldalon a legkorábbi 20 látszik időrendben, „Következő oldal” hivatkozással; a második oldalon a maradék 5.
2. **Given** korábbi foglalások, **When** a „Korábbi foglalások” nézetre vált, **Then** a legutóbbi elöl jelenik meg.
3. **Given** más szolgáltató foglalásai, **Then** azok soha nem jelennek meg.
4. **Given** érvénytelen vagy túl nagy oldalszám, **Then** az oldal nem hibázik (az érvénytelen szám az első oldalt adja, a túl nagy üres oldalt „nincs több foglalás” szöveggel és visszahivatkozással).
5. A gépi felület (`GET /api/provider/bookings`) az időszakszűrést az adatbázisban végzi, és kezdés szerint rendezve adja vissza.

### User Story 4 – Valódi tesztek a típuslétezés-tesztek helyett (Priority: P2)

**Acceptance Scenarios**:
1. A szolgáltatói munkafolyamat tesztje végigviszi: profil mentése → közzététel → a nyilvános listában és a térképen megjelenik → felfüggesztés után nem.
2. Az ajánlási eseménykezelő tesztje ellenőrzi: idempotencia, ismeretlen eseménytípus elutasítása, frissítés foglalás után, teljes újraépítés.
3. Az ajánlási gépi felület tesztje ellenőrzi: érvényes kérésre rendezett eredmény, hibás paraméterre egységes, magyar hibatest (problem+json) 400-as kóddal.

### User Story 5 – A gépi profilvégpont a településlistát használja (Priority: P2)

**Acceptance Scenarios**:
1. **Given** a gépi felületen település és utcacím érkezik, **Then** a profil ugyanúgy mentődik, mint a portálon (cím a településből és utcacímből, koordináta a település középpontja, „nem pontos”).
2. **Given** pontos hely is érkezik a településtől legfeljebb 25 km-re, **Then** a hely „pontos”; 25 km-en túl a kérés 400-as hibát kap, és a profil nem változik.
3. Időzónát a kérés nem állíthat (Europe/Budapest marad); ismeretlen település 400-as hibát ad.

### Edge Cases

- Üres olvasómodell (pl. első indulás): az első újraépítés vagy szolgáltatói művelet után telik meg; addig az ajánlás üres, de nem hibás.
- Az olvasómodell frissítése sikertelen (adatbázishiba): a szolgáltatói művelet ettől nem hiúsul meg (a frissítés a sikeres művelet után fut), a hiba naplózódik, a következő újraépítés pótolja.
- Ugyanarra az időpontra párhuzamos frissítés és újraépítés: a vetület írása sorosított (zárolással), nem keletkezik duplikátum.
- Szolgáltató több profillal: a lista minden saját profil foglalásait mutatja.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Az ajánlás (web, gépi felület, mobilalkalmazás) MUST az olvasómodellből válassza a jelölteket, és MUST csak olyan időpontot adjon vissza, amely az élő adat szerint szabad, jövőbeli, aktív szolgáltatáshoz és közzétett profilhoz tartozik.
- **FR-002**: Az olvasómodell MUST frissüljön: (a) a szolgáltató időpont-létrehozása, -lezárása és profilmentése után az érintett szolgáltatóra; (b) foglalási esemény érkezésekor (ha az üzenetsor be van kapcsolva) az érintett szolgáltatóra, idempotensen; (c) időszakosan teljesen (alapból 30 másodpercenként), az üzenetsortól függetlenül.
- **FR-003**: A rendszer MUST NOT hozzon létre olyan üzenetsort, amelyet senki nem olvas (H1).
- **FR-004**: A rangsor MUST: távolság szerint növekvő, azon belül kezdés szerint növekvő, azon belül az időpont azonosítója szerint; a szabály egy helyen legyen leírva és dokumentálva (H5).
- **FR-005**: A szolgáltatói foglaláslista MUST az adatbázisban szűrjön szolgáltatóra, MUST lapozzon (20/oldal), MUST közelgő (növekvő) és korábbi (csökkenő) nézetet adjon, és MUST NOT foglalásonként külön lekérdezéseket futtasson (H2).
- **FR-006**: A `GET /api/provider/bookings` MUST az adatbázisban szűrjön szolgáltatóra és időszakra, kezdés szerint rendezve; a válasz alakja nem változik.
- **FR-007**: A `PUT /api/provider/profile` MUST a portállal azonos szabályokkal mentsen (település, utcacím, opcionális pontos hely ≤ 25 km); a szabály egy közös alkalmazásszolgáltatásban legyen (H3).
- **FR-008**: A három típuslétezés-teszt MUST valódi viselkedést ellenőrző tesztre cserélődjön; az `AppointmentRankerTest` MUST lefedje az US2 eseteit (H4, H5).
- **FR-009**: A meglévő viselkedés (foglalás, módosítás, lemondás, értesítés, a mobilalkalmazás szerződése) MUST változatlan maradjon.

### Key Entities

- **Ajánlási olvasómodell**: szolgáltatónként a megjelenítéshez és távolsághoz szükséges adatok (név, cím, koordináta) és a szabad jövőbeli időpontok (szolgáltatás, kezdés, vég). Származtatott, bármikor újraépíthető adat.
- **Feldolgozott esemény**: fogyasztónként egyszer feldolgozott eseményazonosító (idempotencia).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Az ajánlás 0 esetben mutat foglalt, lezárt, múltbeli, inaktív szolgáltatáshoz vagy nem közzétett profilhoz tartozó időpontot (automatikus tesztekkel ellenőrizve).
- **SC-002**: A szolgáltató által létrehozott új időpont a művelet után azonnal ajánlható; a felszabaduló időpont legfeljebb 30 másodperc múlva.
- **SC-003**: A szolgáltatói foglaláslista egy oldala legfeljebb 20 tételt mutat, és a lekérdezések száma nem nő a foglalások számával.
- **SC-004**: A tesztkészletben 0 olyan teszt marad, amely csak típus létezését ellenőrzi; minden meglévő és új automatikus ellenőrzés sikeres, kihagyás nélkül.
- **SC-005**: Alapbeállítással egyetlen üzenetsor sem halmoz fel olvasatlan üzeneteket.

## Assumptions

- Az olvasómodell rövid ideig (≤ 30 s) lemaradhat a felszabaduló időpontokról; ez elfogadott, mert a felület ilyenkor kevesebbet mutat, soha nem hamisat.
- A RabbitMQ-t használó foglalásiesemény-fogyasztó csak bekapcsolt üzenetsor mellett fut (dev-ben be van kapcsolva); a sor is csak ekkor jön létre.
- A rangsor súlyozott pontszámra cserélése (távolság + várakozási idő) termékdöntés, nem része ennek a specnek; a dolgozatban továbbfejlesztési lehetőségként szerepelhet.
- A régi, entitást visszaadó gépi végpontok DTO-ra cserélése nem része ennek a specnek.
