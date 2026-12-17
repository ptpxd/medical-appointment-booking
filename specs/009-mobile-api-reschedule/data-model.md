# Data Model: Mobilkliens-képes publikus felület és időpont-módosítás

## Foglalás (`booking`) – bővítés (V17)

| Mező | Típus | Szabály |
|---|---|---|
| `previous_starts_at` | timestamptz, null | A legutóbbi módosítás előtti kezdési idő; csak módosítás után van értéke. |
| `rescheduled_at` | timestamptz, null | A legutóbbi módosítás ideje. |

Megkötés: `previous_starts_at` és `rescheduled_at` csak együtt lehet kitöltve (`CHECK ((previous_starts_at IS NULL) = (rescheduled_at IS NULL))`).

A módosítás a meglévő sort frissíti: `availability_slot_id`, `starts_at`, `ends_at`, `previous_starts_at`, `rescheduled_at`. Az azonosító nem változik, így a kezelő hivatkozás érvényes marad. A meglévő korlátok (aktív slotra egyedi index, átfedést tiltó EXCLUDE) az új slotra is érvényesek.

### Állapotátmenet

```text
PENDING_CONFIRMATION --confirm--> CONFIRMED --reschedule--> CONFIRMED (új slot)
                                  CONFIRMED --cancel------> CANCELLED
PENDING_CONFIRMATION --expire---> EXPIRED
```

A módosítás feltételei: vendégfoglalás, `CONFIRMED`, jövőbeli kezdés, az új slot más, mint a jelenlegi, ugyanaz a szolgáltató és szolgáltatás, az új slot `OPEN` és foglalható (`BookingSlotRelease.isBookable`).

## Időpont (`availability_slot`)

Nincs sémaváltozás. Módosításkor a régi slot `BOOKED → OPEN` (ha még foglalható) vagy `BOOKED → CLOSED`, az új slot `OPEN → BOOKED` lesz, ugyanabban a tranzakcióban.

## Outbox-esemény `BookingRescheduled`

```json
{ "bookingId": "uuid", "previousSlotId": "uuid", "previousStartsAt": "2026-12-20T09:00:00+01:00" }
```

Útvonal: `booking.BookingRescheduled`. A `booking.notifications` sor erre is kötést kap; a `booking.events` (ajánlás) a meglévő `booking.#` mintával kapja meg.

## Kimenő levél `BOOKING_RESCHEDULED`

Az `email_outbox` egy sora (`kind = BOOKING_RESCHEDULED`, `reference_id = booking.id`). A szöveg küldéskor készül: korábbi időpont, új adatok, kezelő hivatkozás. Csak akkor megy ki, ha a foglalás még `CONFIRMED`.

## Értesítés (`notification`)

`event_type` értéke `BookingRescheduled` is lehet; csak a szolgáltató kap ilyet (a vendég a levélsorból). A `notification.event_type` és az `outbox_event.event_type` szabad szöveges `varchar(100)` CHECK nélkül (V2, V9), ezért nem kell sémaváltozás.

## API-nézetek (nem perzisztens)

- **GuestBookingView**: `id`, `status`, `statusLabel`, `provider {id, name, address}`, `service {id, name, durationMinutes}`, `startsAt`, `endsAt` (Europe/Budapest eltolással), `previousStartsAt` (null, ha nem volt módosítás), `guestName`, `guestEmail` (csak saját, érvényes jelsorral), `cancellable`, `reschedulable`, `confirmationExpiresAt` (csak függőnél).
- **BookingRequestAccepted**: `bookingId`, `status` (`PENDING_CONFIRMATION`), `confirmationExpiresAt`, `holdMinutes`.
- **SlotView**: `id`, `serviceId`, `startsAt`, `endsAt`.
- **ReviewList**: `average` (egy tizedes, null ha nincs vélemény), `total`, `reviews [{nickname, rating, body, publishedAt}]`.
- **PublicService**: `id`, `name`, `description`, `durationMinutes`, `categoryName`.
- **Problem**: `type`, `title`, `status`, `detail`, `errors?[{field, message}]`, `alternatives?[SlotView]`.
