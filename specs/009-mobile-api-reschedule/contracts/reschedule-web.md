# Webes szerződés: időpont-módosítás a kezelőoldalon

## `GET /bookings/manage?id=…&token=…` (bővítés)

Ha a foglalás módosítható (vendég, `CONFIRMED`, jövőbeli), az oldal „Időpont módosítása” szakaszt mutat:
- ugyanannál a szakembernél ugyanarra a szolgáltatásra a következő legfeljebb 20 szabad jövőbeli időpont rádiógombokkal (magyar idő szerint);
- ha nincs ilyen: „Most nincs másik szabad időpont ennél a szolgáltatásnál.”;
- ha a foglalást korábban módosították: „Korábbi időpont: …” sor az összefoglalóban.

## `POST /bookings/manage/reschedule`

Paraméterek: `id`, `token` (kezelő jelsor), `availabilitySlotId`, CSRF.

| Eredmény | Válasz |
|---|---|
| Siker | átirányítás a kezelőoldalra, `successMessage`: „Az időpontot módosítottuk. A visszaigazolást e-mailben is elküldtük.” |
| Az új időpont foglalt vagy nem foglalható | átirányítás a kezelőoldalra, `errorMessage`: „Ez az időpont közben elkelt vagy már nem foglalható. Válasszon egy másikat.” (a lista frissül) |
| A foglalás nem módosítható | `errorMessage`: „Ez a foglalás már nem módosítható.” |
| Nincs kiválasztott időpont | `errorMessage`: „Válasszon új időpontot.” |
| Hamis vagy idegen jelsor | 404, adat nélkül |

A kérésszám-korlát ugyanúgy érvényes, mint a többi vendégűrlapra.

## Levél: `BOOKING_RESCHEDULED`

Tárgy: „Időpontja módosult”. Törzs: megszólítás, korábbi időpont, az új adatok (szakember, szolgáltatás, cím, időpont magyar idő szerint), kezelő hivatkozás.
