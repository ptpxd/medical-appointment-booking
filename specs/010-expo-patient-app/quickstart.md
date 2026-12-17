# Quickstart: Páciensalkalmazás (Expo)

## Előfeltételek

- Node.js 20+ (fejlesztés: 24), Docker.
- `docker compose up -d postgres rabbitmq mailpit`
- `cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"` (dev-ben a CORS a 8081-es és a 19006-os eredetet engedi; az `app-base-url` dev-ben `http://localhost:8081`).
- `cd mobile; npm install`

## Automatikus ellenőrzés

```powershell
cd mobile; npm run typecheck; npm test; npx expo export --platform web
cd backend; .\mvnw.cmd test
```

Várt eredmény: minden zöld; a backend Testcontainers-tesztjei Dockerrel ténylegesen lefutnak (nem „skipped”).

## Kézi forgatókönyv (web: `cd mobile; npx expo start --web` → http://localhost:8081)

1. Kereső: kategória kiválasztása, keresés → a dev szakember (Teszt rendelő) megjelenik értékeléssel/szolgáltatással; értelmetlen keresőszóra „Nincs találat”.
2. Adatlap: cím, „Megnyitás térképen”, fotók (ha vannak), szolgáltatás választása → szabad időpontok napok szerint.
3. Időpont → foglalási űrlap; üres név + hibás e-mail → mezőhibák; helyes adatokkal → „Nézze meg a leveleit” a határidővel.
4. Mailpit (http://localhost:8025): a levélben a webes hivatkozás és „Megnyitás az alkalmazásban” sor; az utóbbi a `localhost:8081/bookings/confirm?...` képernyőt nyitja → Megerősítés → kezelőképernyő.
5. Foglalásaim: a foglalás szerepel; az oldal újratöltése után is.
6. Kezelés: másik időpont kiválasztása → módosítva, „Korábbi időpont” látszik; Mailpitben „Időpontja módosult”.
7. Lemondás megerősítő kérdéssel → Lemondva; a gombok eltűnnek.
8. Foglalásaim → hivatkozás beillesztése: hamis jelsorú hivatkozás → „A hivatkozás nem érvényes” + új hivatkozás kérése.
9. Ajánlás: kategória + „Debrecen” (javaslatból) + időszak a naptárból → rendezett találatok távolsággal; egy találat → foglalási űrlap.
10. Adatlap → Vélemény írása → semleges visszajelzés.
11. Backend leállítása → bármely képernyő: „A kiszolgáló nem érhető el” + Újra gomb, sikerjelzés nincs.

## Mobil

`cd mobile; $env:EXPO_PUBLIC_API_URL="http://<gép-LAN-IP>:8080"; npx expo start` → Expo Go (Android/iOS) QR-kóddal; Android emulátoron az alapértelmezett `http://10.0.2.2:8080` működik. Ugyanaz a folyamat, mint weben; a beillesztett hivatkozás a Foglalásaim képernyőn nyitható meg.
