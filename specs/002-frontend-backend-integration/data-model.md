# Data Model: Frontend és foglalási élmény

A funkció nem vezet be új tartós üzleti entitást vagy adatbázis-migrációt. A nézetek a meglévő üzleti adatokat olvassák, a műveleteket a meglévő alkalmazási szolgáltatások végzik.

## Szolgáltatói profil

- **Forrás**: provider modul `ProviderProfile`.
- **Megjelenítés**: közzétett profil neve, leírása, publikus kapcsolata, címe, koordinátái és időzónája.
- **Kapcsolatok**: egy profilhoz szolgáltatások, foglalható elérhetőségek és foglalások tartozhatnak.
- **Szabály**: publikus keresésben csak `PUBLISHED` állapotú profil jelenhet meg; hiányzó koordinátánál a cím továbbra is szövegként jelenik meg.

## Szolgáltatás

- **Forrás**: catalog modul `ServiceOffering`.
- **Megjelenítés**: név, leírás és időtartam, a szolgáltatói profilhoz kapcsolva.
- **Validáció**: a meglévő `ManageServiceCatalog` szabályai szerint a név nem üres és legfeljebb 160 karakter; a leírás legfeljebb 4000 karakter; az időtartam 1–480 perc.
- **Publikus megjelenés**: csak közzétett profil szolgáltatásaként kereshető.

## Elérhetőség

- **Forrás**: availability modul `AvailabilitySlot`.
- **Megjelenítés**: szolgáltató, szolgáltatás, kezdő és befejező időpont, szolgáltató időzónája és állapot.
- **Állapotok a felületi folyamatban**: `OPEN` megjeleníthető foglalhatóként; a foglalás során backend által frissített állapot az irányadó.
- **Szabály**: a slot elérhetőségét kizárólag backend művelet erősítheti meg; a böngészőben korábban látott `OPEN` érték önmagában nem bizonyítja a foglalhatóságot.

## Foglalás

- **Forrás**: booking modul `Booking`.
- **Megjelenítés**: páciens, szolgáltató, szolgáltatás, időpont és aktuális státusz.
- **Létrehozás**: a meglévő `CreateBookingService` végzi tranzakcióban; idempotencia-kulcsot használ, konfliktusnál alternatív slotokat tud visszaadni.
- **Szabály**: a felület csak a művelet tényleges sikeres eredménye után jeleníthet meg visszaigazolt foglalást.

## Ajánlás és térkép

- **Ajánlás**: a meglévő recommendation szolgáltatás jelöltjei és indoklása; a javasolt időpontot új megtekintéskor is ellenőrizni kell foglalás előtt.
- **Helyszín**: a provider cím és opcionális koordináták. A térkép hiánya vagy hibája mellett a cím marad használható.

## Nem tartós felületi állapotok

A keresési feltétel, betöltésjelzés, üres találati állapot, érvényesítési hiba, konfliktus, sikerüzenet és kiválasztott időpont nem új domain adat; az aktuális oldal kéréséből és backend-válaszából származik.