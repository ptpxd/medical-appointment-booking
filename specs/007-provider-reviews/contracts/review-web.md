# Web Contract: Vélemények

Minden POST CSRF-tokent igényel.

| Útvonal | Hozzáférés | Bemenet | Eredmény |
|---|---|---|---|
| `POST /providers/{id}/reviews` | nyilvános | `nickname`, `rating`, `body`, `email` | 303 → `/reviews/submitted`; hibás adat: vissza a szakember oldalára hibaüzenettel és a beírt adatokkal |
| `GET /reviews/submitted` | nyilvános | – | semleges üzenet |
| `GET /reviews/confirm?id&token` | nyilvános | – | vélemény-előnézet + „Vélemény közzététele” gomb; érvénytelen: 404 |
| `POST /reviews/confirm` | nyilvános | `id`, `token` | 303 → szakember oldala sikerüzenettel; lejárt/nem jogosult: érthető üzenet |
| `GET /provider/reviews` | PROVIDER | – | saját profil véleményei, „Jelentés” gomb |
| `POST /provider/reviews/{id}/report` | PROVIDER | – | 303; idegen vélemény: 403 |
| `GET /operator/reviews` | OPERATOR | – | vélemények, jelentettek elöl |
| `POST /operator/reviews/{id}` | OPERATOR | `action=hide|restore` | 303 |

Levél (`REVIEW_CONFIRM`): szakember neve, a vélemény becenévvel és csillaggal, megerősítő hivatkozás, 48 órás határidő.
