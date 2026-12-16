# Data Model: Vendégfoglalás (V14)

## booking (módosul)

| Mező | Típus | Szabály |
|---|---|---|
| `patient_user_id` | uuid NULL | eddig NOT NULL |
| `guest_name` | varchar(120) NULL | vendégnél kötelező |
| `guest_email` | varchar(254) NULL | normalizált (kisbetűs, trimmelt); vendégnél kötelező |
| `privacy_accepted_at` | timestamptz NULL | vendégnél kötelező |
| `confirmation_expires_at` | timestamptz NULL | függő foglalás határideje |
| `confirmed_at` | timestamptz NULL | megerősítés ideje |
| `status` | + `PENDING_CONFIRMATION`, `EXPIRED` | |

Korlátok:
- `CHECK ((patient_user_id IS NOT NULL) <> (guest_email IS NOT NULL))`
- `CHECK (guest_email IS NULL OR (guest_name IS NOT NULL AND privacy_accepted_at IS NOT NULL))`
- `booking_active_slot_unique`: `WHERE status IN ('CONFIRMED','PENDING_CONFIRMATION')`
- `booking_no_overlap`: `WHERE status IN ('CONFIRMED','PENDING_CONFIRMATION')`
- `UNIQUE (guest_email, idempotency_key) WHERE guest_email IS NOT NULL`
- Index: `(status, confirmation_expires_at) WHERE status = 'PENDING_CONFIRMATION'`, `(guest_email)`

Állapotátmenetek:

```text
(kérés) → PENDING_CONFIRMATION ─megerősítés→ CONFIRMED ─lemondás→ CANCELLED
                 └─határidő lejár→ EXPIRED
```

## notification (módosul)

- `recipient_user_id` NULL, új `recipient_email varchar(254) NULL`
- `CHECK ((recipient_user_id IS NULL) <> (recipient_email IS NULL))`
- `UNIQUE (event_id, recipient_email) WHERE recipient_email IS NOT NULL`

## email_outbox (új)

| Mező | Típus | Szabály |
|---|---|---|
| `id` | uuid PK | |
| `kind` | varchar(40) | `BOOKING_CONFIRM`, `BOOKING_MANAGE`, `BOOKING_LIST` (később `REVIEW_CONFIRM`) |
| `reference_id` | uuid NULL | a foglalás (vagy vélemény) azonosítója; listázó levélnél NULL |
| `recipient_email` | varchar(254) | |
| `status` | varchar(20) | `PENDING`, `SENT`, `DISCARDED` |
| `attempt_count` | integer | 0 |
| `next_attempt_at` | timestamptz | now() |
| `last_error` | varchar(200) NULL | csak kivételosztály neve |
| `accepted_at`, `created_at` | timestamptz | |

`DISCARDED`: a levél már értelmetlen (pl. megerősítő levél lejárt foglaláshoz).
