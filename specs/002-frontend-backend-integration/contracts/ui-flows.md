# UI Flow Contract: Frontend és foglalási élmény

Ez a dokumentum a böngészőben látható útvonalak és a meglévő alkalmazási műveletek közti szerződést rögzíti. A `/api/**` útvonalak jelenlegi JSON interfészek; a nem `/api` útvonalak a megvalósításban létrehozandó HTML-oldalak és űrlapműveletek.

## Nyilvános látogatói folyamat

| UI útvonal | Állapot | Elvárt tartalom/művelet |
|---|---|---|
| `GET /` | Meglévő, bővítendő | Magyar üdvözlő kezdőoldal, egyértelmű keresési CTA, közzétett szolgáltatók és valós üres/hibaállapot. |
| `GET /providers` | Új | Keresési eredmények, szolgáltató- és szolgáltatásszűrés/böngészés; csak közzétett profilok. |
| `GET /providers/{providerId}` | Új | Közzétett szolgáltatói profil, szolgáltatások, nyitott elérhetőségek, cím és továbblépés foglaláshoz. |
| `GET /providers/{providerId}/map` | Meglévő, bővítendő | Koordináta esetén térkép, egyébként használható cím; visszaút a profilhoz. |
| `GET /recommendations?serviceId=...` | Új HTML-oldal; mögöttes JSON API létezik | Valós rangsorolt javaslatok, szempontok és foglaláshoz visszalépés. |

**Meglévő nyilvános adatforrások**: `GET /api/providers`, `GET /api/providers/{id}`, `GET /api/providers/{providerId}/availability?serviceId=...`, `GET /api/recommendations?serviceId=...`. A publikus szolgáltatáslistához jelenleg hiányzó olvasási műveletet a catalog modul biztosítja; nem szabad nem közzétett profil adatait nyilvánossá tenni.

## Páciens-folyamat

| UI útvonal/művelet | Jogosultság | Eredmény |
|---|---|---|
| `GET /bookings/mine` | PATIENT | A bejelentkezett páciens saját foglalásai. |
| `POST /bookings` | PATIENT | Slot azonosítójának fogadása; meglévő foglalási szolgáltatás meghívása, szerver által képzett idempotencia-kulccsal; siker esetén visszaigazolási oldalra irányítás. |
| `GET /bookings/{bookingId}` | PATIENT, tulajdonos | A saját foglalás tényleges státusza és időadatai. |
| Foglalás lemondása | PATIENT, tulajdonos | Meglévő lemondási szabályok alkalmazása és az új státusz visszajelzése. |

A meglévő JSON megfelelő műveletek: `POST /api/bookings` (UUID `Idempotency-Key` header és `availabilitySlotId`), `GET /api/bookings/me`, `GET /api/bookings/{id}`, `DELETE /api/bookings/{id}`. Ütközés, lejárt slot, validációs hiba vagy hálózati hiba esetén nincs sikerüzenet; a páciens hibát és – ha rendelkezésre áll – alternatív időpontokat lát. A böngészőben küldött POST űrlapokra a meglévő CSRF-védelem érvényes.

## Szolgáltatói folyamat

| UI útvonal/művelet | Jogosultság | Mögöttes képesség |
|---|---|---|
| `GET/POST /provider/profile` | PROVIDER | Profil megtekintése/módosítása és közzététele. |
| `GET/POST /provider/services` | PROVIDER | Saját profilhoz tartozó szolgáltatások megtekintése és létrehozása. |
| `GET/POST /provider/availability` | PROVIDER | Saját szolgáltatáshoz időpont nyitása, listázása és lezárása. |
| `GET /provider/bookings` | PROVIDER | Saját profil foglalásai; a meglévő lemondási szabály megtartásával. |

Meglévő JSON műveletek: `/api/provider/profile`, `/api/provider/profile/publish`, `/api/provider/services`, `/api/provider/availability`, `/api/provider/bookings`. Minden írásnál a bejelentkezett tulajdonos azonosítja az erőforrást; másik felhasználó profilja nem módosítható. A megjelenített navigáció nem helyettesíti a szerveroldali jogosultság-ellenőrzést.

## Közös felületi viselkedés

- Oldalbetöltés és adatmentés alatt rövid, érthető folyamatjelzés jelenik meg.
- Siker, üres találat, érvénytelen adat, bejelentkezési igény, jogosultsági hiba, foglalási konfliktus és szolgáltatáskiesés elkülönülő, magyar nyelvű visszajelzést kap.
- Kimenetelében bizonytalan foglalás nem jelenhet meg sikeresként; az oldal felajánlja a státusz újraellenőrzését.
- A szolgáltató címe térkép nélkül is olvasható; nincs kitalált koordináta vagy időpont.
- A fő navigáció, keresés, dátum/idő kiválasztása és űrlapok billentyűzettel használhatók, mobilnézetben nincs vízszintes görgetés.