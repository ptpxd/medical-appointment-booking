# Data Model: Rendelőfotók (V16)

## provider_photo (új)

| Mező | Típus | Szabály |
|---|---|---|
| `id` | uuid PK | a fájlnév is ebből készül |
| `provider_profile_id` | uuid FK → provider_profile | |
| `content_type` | varchar(20) | `image/jpeg`, `image/png`, `image/webp` |
| `size_bytes` | integer | 1 – 5 242 880 |
| `caption` | varchar(200) NULL | |
| `sort_order` | integer | rendelőn belüli sorrend |
| `created_at` | timestamptz | now() |

Index: `(provider_profile_id, sort_order)`.
