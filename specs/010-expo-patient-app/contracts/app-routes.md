# Alkalmazás-útvonalak (web URL = natív deep link út)

Séma natívan: `idopontfoglalo://`; weben az alkalmazás alapcíme (dev: `http://localhost:8081`).

| Út | Paraméterek | Képernyő | Hívott API |
|---|---|---|---|
| `/` | `q`, `categoryId` (opcionális) | Kereső | `GET /api/categories`, `GET /api/providers` |
| `/recommendations` | – | Ajánlás | `GET /api/categories`, `GET /api/settlements`, `GET /api/recommendations/nearby` |
| `/my-bookings` | – | Foglalásaim, hivatkozás beillesztése | `GET /api/guest-bookings/{id}` (frissítés) |
| `/providers/[id]` | `serviceId` (opcionális) | Adatlap | `GET /api/providers/{id}`, `…/services`, `…/availability`, `…/reviews` |
| `/providers/[id]/review` | – | Vélemény írása | `POST /api/providers/{id}/reviews` |
| `/book` | `providerId`, `serviceId`, `slotId` | Foglalási űrlap | `POST /api/guest-bookings` |
| `/booking-requested` | `bookingId`, `expiresAt` | Nézze meg a leveleit | – |
| `/bookings/confirm` | `id`, `token` | Megerősítés | `POST /api/guest-bookings/{id}/confirm` |
| `/bookings/manage` | `id`, `token` | Kezelés: részletek, módosítás, lemondás | `GET`/`DELETE /api/guest-bookings/{id}`, `POST …/reschedule`, `…/availability` |
| `/bookings/manage-request` | – | Új kezelő hivatkozás kérése | `POST /api/guest-bookings/manage-links` |
| `/reviews/confirm` | `id`, `token` | Vélemény megerősítése | `POST /api/reviews/{id}/confirm` |

A `/bookings/confirm`, `/bookings/manage` és `/reviews/confirm` szándékosan azonos a weboldal levél-hivatkozásainak útjával (`EmailLinkSigner.link`), így az `app-base-url` + ugyanaz az út és lekérdezés nyitja meg az alkalmazást.
