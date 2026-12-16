# Data Model: Vélemények (V15)

## review (új)

| Mező | Típus | Szabály |
|---|---|---|
| `id` | uuid PK | |
| `provider_profile_id` | uuid FK → provider_profile | |
| `email` | varchar(254) | normalizált; soha nem nyilvános |
| `nickname` | varchar(40) | 2–40 karakter |
| `rating` | smallint | 1–5 |
| `body` | varchar(2000) | 1–2000 karakter |
| `status` | varchar(20) | `PENDING_EMAIL`, `PUBLISHED`, `HIDDEN` |
| `reported_at` | timestamptz NULL | szakemberi jelentés |
| `created_at` | timestamptz | now() |
| `confirmed_at` | timestamptz NULL | |

Indexek:
- `UNIQUE (provider_profile_id, email) WHERE status <> 'PENDING_EMAIL'`
- `(provider_profile_id, status, confirmed_at DESC)` a nyilvános listához és összesítéshez
- `(email) WHERE status = 'PENDING_EMAIL'` a függő korláthoz

Állapotok:

```text
(beküldés) → PENDING_EMAIL ─megerősítés (48 órán belül, jogosult)→ PUBLISHED ⇄ HIDDEN (kezelő)
                 └─48 óra → törlés
```
