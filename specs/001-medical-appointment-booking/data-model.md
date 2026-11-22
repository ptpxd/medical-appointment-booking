# Adatmodell: Orvosi időpontfoglaló rendszer

## Adatkezelési alapelvek

A PostgreSQL a foglalások hiteles forrása. Időpont abszolút időként tárolódik; a szolgáltató IANA időzónája (például `Europe/Budapest`) határozza meg a helyi megjelenítést. Klinikai karton, diagnózis és szabad szöveges egészségügyi előzmény nem része a rendszernek; hozzáférés szerepkör szerint korlátozott.

## Entitások

### User (Felhasználó)
- `id` UUID; `email` normalizált és egyedi; `passwordHash` adaptív hash; `role` (`PATIENT`, `PROVIDER`); `status` (`ACTIVE`, `DISABLED`); `createdAt`, `updatedAt` UTC.
- Csak aktív fiók hajthat végre védett műveletet; a szolgáltatói adatot csak a tulajdonos kezeli.

### ProviderProfile (Szolgáltatói profil)
- `id` UUID; `ownerUserId` User hivatkozás; `displayName`, `description`, `publicContact`; `address`; opcionális `latitude`, `longitude`; `timeZone`; `status` (`DRAFT`, `PUBLISHED`, `SUSPENDED`); időbélyegek.
- Csak közzétett profil jelenik meg keresésben; hiányzó koordináta nem rejti el a címet.

### Service (Szolgáltatás)
- `id` UUID; `providerProfileId`; `name`, `description`; pozitív `durationMinutes`; `status` (`ACTIVE`, `INACTIVE`); időbélyegek.
- Inaktív szolgáltatásra új időpont nem tehető közzé; időtartam-módosítás meglévő foglalást nem ír át.

### AvailabilitySlot (Foglalható időpont)
- `id` UUID; `providerProfileId`, `serviceId`; `startsAt`, `endsAt` UTC (`startsAt < endsAt`); `status` (`OPEN`, `BOOKED`, `CLOSED`); időbélyegek.
- Egy szolgáltató nyitott slotjai nem fedhetik egymást; ezt adatbázis-kényszer is védi. Az állapot `OPEN → BOOKED`, majd páciens- vagy szolgáltatói lemondáskor `OPEN` (ha a slot még jövőbeli és nincs más foglalás); szolgáltatói lezárás csak üres slotot tehet `CLOSED` állapotúvá. Lezárás nem törölhet meglévő foglalást.

### Booking (Foglalás)
- `id` UUID; `patientUserId`, `providerProfileId`, `serviceId`, `availabilitySlotId`; a létrehozáskor rögzített `startsAt`, `endsAt`; `status` (`CONFIRMED`, `CANCELLED`, `COMPLETED`, `REJECTED`); páciensenként egyedi `idempotencyKey`; `cancelledAt`, időbélyegek.
- Létrehozáskor `CONFIRMED`; lemondás `CANCELLED`; csak ellátás után `COMPLETED`. `REJECTED` nem foglal slotot.
- PostgreSQL exclusion constraint tiltja ugyanazon szolgáltatói profilon az átfedő, `CONFIRMED` foglalás-intervallumokat (a `CANCELLED`, `COMPLETED` és `REJECTED` rekordok nem blokkolnak) `tstzrange` és `btree_gist` használatával. Foglalás, slot-frissítés és outbox ugyanabban a tranzakcióban mentődik; constraint ütközés `409 Conflict` eredményt ad.
- Ugyanazzal az idempotenciakulccsal ismételt kérés ugyanazt az eredményt adja; eltérő payload ugyanazzal a kulccsal konfliktus. Páciens csak saját foglalását kezeli; szolgáltató csak saját profilja foglalásait látja.

### RecommendationPreference (Ajánlási preferencia)
- `id` UUID; `patientUserId`; opcionális `serviceId`/kategória, dátum- és napszak-tartomány, keresési hely és távolság; időbélyegek.
- A szolgáltatás és dátum/idősáv szigorú szűrő; a megfelelő találatokat a keresési helyhez való távolság, majd a legkorábbi elérhető időpont szerint rangsorolja, és a fő szempontokat megjeleníti. Diagnózist vagy egészségügyi következtetést nem képez.

### OutboxEvent (Kimenő esemény)
- `eventId` UUID egyedi; `aggregateType`, `aggregateId`, `eventType`, `payload`, `occurredAt`; `publishedAt`, `attemptCount`, `nextAttemptAt`, opcionális `lastError`.
- Az üzleti állapotváltozással egy tranzakcióban jön létre; újrapróbálható, érzékeny adatot nem tartalmaz; fogyasztói deduplikáció `eventId` szerint.

### RecommendationProjection / ProcessedEvent
- `RecommendationProjection`: nyilvános profil-, hely- és elérhetőségi összesítő; újraépíthető, nem hiteles foglalási forrás.
- `ProcessedEvent`: `consumerName`, `eventId`, `processedAt`; egyedi fogyasztó-esemény pár.
- Vetületkésés megengedett; az ajánlás nem foglalási garancia, foglaláskor hiteles állapot újraellenőrzendő.

## Kapcsolatok

- User `1—N` ProviderProfile tulajdonosként (több profil későbbi igény esetén), és sok páciens-foglalással rendelkezhet.
- ProviderProfile `1—N` Service, AvailabilitySlot és Booking.
- Service `1—N` AvailabilitySlot és Booking.
- AvailabilitySlot `1—0..1` aktív Booking; az MVP-ben foglalás pontosan egy slotra vonatkozik.
- User `1—N` RecommendationPreference.
- Booking állapotváltozások OutboxEventeket hoznak létre; fogyasztók projekciókat frissítenek.

## Eseményvázlat

- `BookingConfirmed`: bookingId, patientId, providerProfileId, serviceId, slotId, startsAt, endsAt, eventId, occurredAt.
- `BookingCancelled`: bookingId, érintett azonosítók, eventId, occurredAt.
- `ProviderPublished`/`ProviderUpdated`: providerProfileId, keresési/helyadat-verzió, eventId, occurredAt.
- Payload nem tartalmazhat jelszót, klinikai vagy szükségtelen személyes adatot.
