# Web Contract: Vendégfoglalás

Minden POST CSRF-tokent igényel. Bejelentkezés nem szükséges.

| Útvonal | Bemenet | Eredmény |
|---|---|---|
| `POST /bookings` | `availabilitySlotId`, `idempotencyKey`, `guestName`, `guestEmail`, `privacyAccepted=true` | 303 → `/bookings/requested`; ütközés/hiba: vissza a szakember oldalára hibaüzenettel; kikapcsolt funkció: hibaüzenet |
| `GET /bookings/requested` | – | „Nézze meg a levelét, 30 percen belül erősítse meg” |
| `GET /bookings/confirm?id&token` | – | foglalás összefoglaló + „Foglalás megerősítése” gomb; érvénytelen token: 404 oldal |
| `POST /bookings/confirm` | `id`, `token` | siker: 303 → `/bookings/manage?id&token=<kezelő token>`; lejárt/már nem foglalható: érthető üzenet |
| `GET /bookings/manage?id&token` | – | részletek (szakember, szolgáltatás, időpont, állapot magyarul), jövőbeli megerősített foglalásnál lemondás gomb |
| `POST /bookings/manage/cancel` | `id`, `token` | 303 → manage oldal „lemondva” üzenettel |
| `GET /bookings/manage-request` | – | e-mail űrlap |
| `POST /bookings/manage-request` | `email` | mindig ugyanaz a semleges üzenet |

Érvénytelen vagy más célú token: ugyanaz a 404 válasz, mint nem létező foglalásnál.

Levelek (magyar, sima szöveg):

- **BOOKING_CONFIRM**: szakember, szolgáltatás, időpont, megerősítő hivatkozás, határidő.
- **BOOKING_MANAGE**: megerősítés visszaigazolása + kezelő hivatkozás.
- **BOOKING_LIST**: a címhez tartozó jövőbeli aktív foglalások, mindegyikhez kezelő hivatkozás.
- **Értesítés** (meglévő, vendégnek): foglalás / lemondás ténye, részletek, kezelő hivatkozás.
