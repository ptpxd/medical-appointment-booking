# Feature Specification: Rendelőfotók

**Feature Branch**: Nincs létrehozva (a `main` ágon, külön commitban)

**Created**: 2026-12-16

**Status**: Draft

**Input**: User description: „Lehessen a rendelőről képet közzétenni.” Döntés: fájlrendszerben tárolt képek, JPEG/PNG/WebP, legfeljebb 5 MB, rendelőnként legfeljebb 10 kép.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Fotók feltöltése és kezelése (Priority: P1)

A szakember a szolgáltatói felületen képeket tölt fel a rendelőről, rövid képaláírással; a képeket törölheti és sorrendbe teheti.

**Why this priority**: Képek nélkül nincs mit megjeleníteni.

**Independent Test**: A szakember feltölt két képet, átrendezi és töröl egyet; a lista ennek megfelelően változik.

**Acceptance Scenarios**:

1. **Given** egy szakember profillal, **When** érvényes JPEG/PNG/WebP képet tölt fel 5 MB alatt, **Then** a kép megjelenik a listájában a képaláírással.
2. **Given** egy nem kép fájl (pl. szöveg vagy kép kiterjesztésű, de más tartalmú fájl), **When** feltölti, **Then** a rendszer elutasítja érthető üzenettel.
3. **Given** 10 feltöltött kép, **When** újabbat tölt fel, **Then** a rendszer elutasítja.
4. **Given** egy 5 MB-nál nagyobb fájl, **When** feltölti, **Then** érthető hibaüzenetet kap, nem hibaoldalt.
5. **Given** egy másik szakember képe, **When** törölni próbálja, **Then** a művelet elutasul.

---

### User Story 2 - Fotók megjelenítése (Priority: P1)

A látogató a szakember oldalán galériában látja a rendelő képeit a képaláírással.

**Why this priority**: A feltöltés célja a megjelenítés.

**Independent Test**: Közzétett szakember képei megjelennek; nem közzétett szakemberé nem érhetők el.

**Acceptance Scenarios**:

1. **Given** egy közzétett szakember képekkel, **When** a látogató megnyitja az oldalát, **Then** a képek a megadott sorrendben, képaláírással látszanak.
2. **Given** egy nem közzétett szakember, **When** valaki a kép címét közvetlenül megnyitja, **Then** nem kapja meg a képet.

### Edge Cases

- A képaláírás HTML-t tartalmaz: szövegként jelenik meg.
- A fájl neve kártékony (pl. útvonal-elemek): a rendszer nem használja a feltöltött fájlnevet.
- A tárolás sikertelen (pl. megtelt a lemez): hibaüzenet, nem marad félkész bejegyzés.
- Kép törlésekor a fájl is törlődik.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A szakember MUST feltölthessen képet a saját rendelőjéről, legfeljebb 200 karakteres képaláírással.
- **FR-002**: A rendszer MUST csak valódi JPEG, PNG vagy WebP tartalmat fogadjon el (a tartalom alapján, nem a fájlnév vagy a böngésző által megadott típus alapján), legfeljebb 5 MB méretben.
- **FR-003**: Rendelőnként MUST legfeljebb 10 kép lehessen.
- **FR-004**: A szakember MUST törölhesse és sorrendbe tehesse a saját képeit; mások képeit nem.
- **FR-005**: A képek MUST megjelenjenek a szakember nyilvános oldalán a beállított sorrendben, képaláírással.
- **FR-006**: Nem közzétett szakember képei MUST ne legyenek nyilvánosan elérhetők; a szakember a saját felületén előnézetet lát.
- **FR-007**: A képek kiszolgálása MUST ne tegye lehetővé, hogy a böngésző más típusként (pl. HTML-ként) értelmezze őket.
- **FR-008**: A túl nagy fájl MUST érthető hibaüzenetet eredményezzen.

### Key Entities

- **Rendelőfotó**: szakember, tárolási azonosító, tartalomtípus, méret, képaláírás, sorrend, feltöltés ideje.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Egy kép feltöltése a szakember részéről 1 percen belül elvégezhető.
- **SC-002**: Nem kép tartalmú fájl 0 esetben kerül tárolásra vagy kiszolgálásra.
- **SC-003**: Nem közzétett szakember képe 0 esetben érhető el nyilvánosan.

## Assumptions

- A képeket nem méretezzük át és nem dolgozzuk fel; a szakember felel a megfelelő méretért (5 MB a felső korlát).
- A képek az alkalmazás által kezelt mappában vannak; a mentést az üzemeltető végzi (a README leírja).
- A kép metaadatainak (pl. EXIF-helyadat) eltávolítása nem része ennek a változtatásnak; a felület figyelmeztet erre.
