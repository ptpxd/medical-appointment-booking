# Gépi felület változásai (spec 012)

## PUT /api/provider/profile (szolgáltató, munkamenet + CSRF)

Kérés:

```json
{
  "displayName": "Próba Rendelő",
  "description": "…",
  "publicContact": "+36 1 555 0100",
  "settlement": "Budapest",
  "streetAddress": "Minta utca 1.",
  "latitude": 47.4981,
  "longitude": 19.0410
}
```

- `settlement` kötelező (név, „név (irányítószám)” vagy irányítószám, a portállal azonos feloldás).
- `latitude`/`longitude` opcionális, csak együtt; a településtől ≤ 25 km. Ekkor a hely „pontos”.
- Időzónát és szabad címet a végpont nem fogad (a cím a településből és az utcacímből képződik).
- Hiba: 400 (ismeretlen település, túl távoli jelölő, hiányzó név) – a meglévő hibakezelés szerint.
- Válasz: a mentett profil (alak változatlan).

## GET /api/provider/bookings?from&to

- Alak változatlan (foglalások listája); a szűrés az adatbázisban, `startsAt` szerint növekvő sorrendben.

## GET /provider/bookings?view=upcoming|past&page=N (HTML)

- `view` alapértéke `upcoming` (kezdés ≥ most, növekvő); `past`: kezdés < most, csökkenő.
- `page` 0-tól; érvénytelen érték → 0. Oldalméret 20.

## Ajánlás (GET /api/recommendations, /api/recommendations/nearby, /recommendations)

- Alak és rendezés változatlan; holtversenyben az időpont-azonosító dönt.
