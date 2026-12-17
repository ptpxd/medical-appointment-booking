# Data Model: spec 012

Új tábla nincs. A meglévő vetülettáblák (V4) változásai a `V19__recommendation_projection_cascade.sql` migrációban:

| Tábla | Változás |
|---|---|
| `recommendation_slot` | `provider_profile_id` és `service_id` FK újra létrehozva `ON DELETE CASCADE`-del; index `(service_id, starts_at)` |
| `recommendation_projection` | új FK: `provider_profile_id → provider_profile(id) ON DELETE CASCADE` (a régi, profil nélküli sorokat a migráció előbb törli) |

Szabályok:
- A vetület **származtatott**: bármikor törölhető és újraépíthető (`rebuild`), ezért a kaszkádos törlés helyes.
- `recommendation_slot` csak OPEN, jövőbeli, közzétett profilhoz és aktív szolgáltatáshoz tartozó időpontot tartalmaz a frissítés pillanatában; az olvasás ettől függetlenül élőben ellenőriz.
- `processed_event (consumer_name='recommendation', event_id)` egyedi: egy esemény egyszer frissít.

Alkalmazásesemény (nem tárolt): `ProviderOfferChanged(UUID providerProfileId)` – a szolgáltató időpontjai, szolgáltatásai vagy profilja megváltozott.
