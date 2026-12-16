# Web Contract: Rendelőfotók

| Útvonal | Hozzáférés | Bemenet | Eredmény |
|---|---|---|---|
| `GET /provider/photos` | PROVIDER | – | saját képek előnézettel, feltöltő űrlap |
| `POST /provider/photos` | PROVIDER, CSRF, multipart | `file`, `caption` | 303 → `/provider/photos` siker- vagy hibaüzenettel |
| `POST /provider/photos/{id}/delete` | PROVIDER, CSRF | – | 303; idegen kép: 404 |
| `POST /provider/photos/{id}/move` | PROVIDER, CSRF | `direction=up|down` | 303 |
| `GET /provider/photos/{id}/image` | PROVIDER (tulajdonos) | – | képfájl; idegen: 404 |
| `GET /providers/{providerId}/photos/{photoId}` | nyilvános | – | képfájl csak közzétett profilnál; különben 404 |

Kiszolgálási fejlécek: `Content-Type` (tárolt), `X-Content-Type-Options: nosniff`, `Cache-Control: public, max-age=86400`.
