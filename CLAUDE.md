# CLAUDE.md – Orvosi időpontfoglaló

Ezt a fájlt a Claude Code minden munkamenet elején automatikusan beolvassa. Ide kerül minden, amit a projektről tudni kell, és amit nem akarunk újra elmagyarázni. Rövid maradjon; a részletek a README-ben és a `specs/` alatt vannak.

## Mi ez

- Magyar nyelvű orvosi időpontfoglaló. **Moduláris monolit**: Java 21, Spring Boot 3.4.5, Spring MVC és Thymeleaf (szerveroldali HTML), valamint REST API ugyanabban a folyamatban.
- PostgreSQL 17 + Flyway; RabbitMQ 4 + tranzakciós outbox; Leaflet/OpenStreetMap térkép.
- Kód: `backend/src/main/java/hu/medicalappointment/booking/<modul>/{domain,application,infrastructure,web}`.
- **Páciensalkalmazás:** `mobile/` – Expo SDK 58 (React Native, expo-router, TypeScript) webre, Androidra, iOS-re; a publikus REST API-t használja. Útvonalak: `mobile/src/app/`, API-kliens: `mobile/src/api/`. A szolgáltatói/kezelői portál Thymeleaf marad.

| Modul | Felelősség |
|---|---|
| `identity` | Fiókok (PATIENT/PROVIDER/OPERATOR), belépés, regisztráció, szolgáltatói jóváhagyás, jelszó-visszaállítás, rate limit |
| `provider` | Szolgáltatói profil (rendelő), nyilvános kereső, részletoldal, térkép, rendelőfotók (`booking.uploads.dir`), szolgáltatói portál (`ProviderPortalViewController`) |
| `location` | Magyar településlista (V13, GeoNames), településfeloldás és javaslat-API (`/api/settlements`) |
| `catalog` | Szolgáltatások (`ServiceOffering`) és ellátáskategóriák (`ServiceCategory`) |
| `availability` | Időpontok (slotok): OPEN/BOOKED/CLOSED |
| `booking` | Vendégfoglalás (kérés → e-mailes megerősítés → kezelő hivatkozás), lejárat, lemondás, **időpont-módosítás** (`RescheduleBookingService`), idempotencia; publikus API a mobilkliensnek (`/api/guest-bookings`); a fiókos `/api/bookings` csak gépi ügyfeleknek maradt |
| `recommendation` | Ajánlott időpontok távolság és idő szerint (holtversenyben slotId); a web és az alkalmazás rendelőnként csoportosítva mutatja (legfeljebb 3 időpont, `NearbyRecommendations.findByProvider`, `/api/recommendations/nearby/providers`, spec 013); olvasómodell (`RecommendationProjection`, `recommendation_slot`) + végső ellenőrzés az élő táblákon. Frissítés: `ProviderOfferChanged` (AFTER_COMMIT), `booking.events`-fogyasztó, időzített teljes újraépítés |
| `notification` | Értesítő e-mailek (RabbitMQ-fogyasztó + SMTP), alapból kikapcsolva (dev-ben bekapcsolva) |
| `review` | Vélemények: beküldés, e-mailes megerősítés, nyilvános lista és átlag, szakemberi jelentés, kezelői moderálás |
| `common` | Outbox, AMQP, metrikák, API-hibakezelés (`ApiProblemHandler`: RFC 9457 problem+json a REST-kontrollereknek), `EmailLinkSigner` (HMAC-hivatkozások), `email_outbox` levélsor |

## Parancsok (PowerShell, gyökérből)

```powershell
docker compose up -d postgres rabbitmq mailpit                            # Mailpit (dev levelek): http://localhost:8025
cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"   # http://localhost:8080
cd backend; .\mvnw.cmd test                                               # összes teszt
node --test backend/src/test/js/provider-map.test.js backend/src/test/js/location-picker.test.js  # térkép JS-tesztek (CI is futtatja)
cd mobile; npx expo start --web                                           # páciensalkalmazás: http://localhost:8081
.\scripts\seed-dev-providers.ps1                                         # 16 tesztrendelő időpontokkal (-Remove: törlés)
cd mobile; npm run typecheck; npx expo lint; npm test                     # mobil ellenőrzés (CI is futtatja)
```

Dev fiókok: `provider@example.test` (szolgáltató) és `patient@example.test` (jóváhagyásra váró fiók), jelszó: `local-dev-only`. Foglaláshoz nem kell belépni.

## Szabályok és buktatók

- **UI-szöveg magyarul.** Felhasználói adat csak `th:text`/`textContent` útján jelenhet meg; `th:utext` és HTML-string nem használható.
- **Flyway:** meglévő migrációt soha nem módosítunk; mindig új `V<n>__leiras.sql` kell. A legutóbbi számot a `backend/src/main/resources/db/migration/` mutatja. A Hibernate `validate` módban fut, ezért az entitásnak egyeznie kell a sémával.
- **Alapelvek** (`.specify/memory/constitution.md`): olvasható kód, egyértelmű felelősség, a legegyszerűbb megoldás, a meglévő minták követése, kockázattal arányos tesztek. A hiba látható legyen; nem lehet hamis sikerjelzés.
- A `dev` profil memóriabeli fiókokat használ; a regisztráció és a jelszó-visszaállítás ott 404-et ad.
- A Testcontainers-tesztek (`disabledWithoutDocker = true`) **Docker nélkül csendben kimaradnak**. Ilyenkor ezt jelezni kell, nem „zöld”-nek tekinteni. A Docker 29-hez legalább Testcontainers 1.21.4 kell (régebbivel minden Docker-teszt „skipped”).
- Közös tesztkonfiguráció: `backend/src/test/resources/config/application.yml` (az ajánlási fogyasztó és az időzített újraépítés ki van kapcsolva). JDBC-vel beszúrt tesztadat után `projection.rebuild()` kell, különben az ajánlás üres.
- A RabbitMQ-sorok csak a bekapcsolt fogyasztóhoz jönnek létre (`booking.recommendations.events-enabled`, `booking.notifications.enabled`); az outbox kézbesíthetetlen eseményt hibának vesz, ezért legalább az egyik maradjon bekapcsolva.
- A `BrowserJourneyCheck` és a `SearchPerformanceCheck` neve nem illeszkedik a Surefire mintájára: a `mvn test` nem futtatja őket, csak kézzel indíthatók (`-Dtest=...`).
- A hely a **szolgáltatói profilon** van (`settlement_id` + `street_address`, ebből számolt `address`, `latitude`, `longitude`), nem a szolgáltatáson. Településfeloldás: `location/application/SettlementDirectory`. Az időzóna mindig Europe/Budapest; a felület csak eltérő (régi) zónát ír ki. A koordináta alapból a település középpontja (`location_precise = false`); a szolgáltató a profiloldal térképén jelölővel pontosíthatja (≤ 25 km a településtől, `pinpoint`), ekkor `location_precise = true`. Közelítő helynél a nyilvános térkép kört mutat, nem jelölőt (spec 011).
- A szolgáltatói portál kontrollere több helyen közvetlenül JPA-repót használ. Ez meglévő minta; új kódnál inkább application-szolgáltatást használj.
- **Publikus API (spec 009):** a levélben kapott jelsor az `X-Link-Token` fejlécben megy. CSRF-kivétel csak a munkamenetet nem használó útvonalakra van (`SecurityConfiguration.SESSIONLESS_API`); ide soha ne kerüljön bejelentkezett felhasználót olvasó végpont. Zárolási sorrend: slot(ok, UUID szerint) → profil → foglalás.
- Architektúrakérdésnél, ha van `graphify-out/graph.json`, először `graphify query "<kérdés>"` (lásd `.github/copilot-instructions.md`). A gráf elavulhat.
- Feature-munka spec-kit szerint folyik: `specs/00N-*/` (spec, plan, tasks).

- **Expo-alkalmazás:** az alkalmazás útvonalai egyeznek a levélhivatkozások útjával (`/bookings/confirm`, `/bookings/manage`, `/reviews/confirm`); a `BOOKING_APP_BASE_URL` (dev: `http://localhost:8081`) esetén a levélbe „Megnyitás az alkalmazásban” sor kerül. Az Expo-API-kat a telepített SDK szerint ellenőrizd (`mobile/AGENTS.md`), csomag `npx expo install`-lal. Az RNTL 14 `render`/`fireEvent` Promise-t ad: `await` kell; `jest.mock` gyára csak `mock…` változót érhet el. Útvonalfájlból csak default export lehet (közös képernyő: `src/screens/`).

## Termékdöntések (2026-12-16)

- **Nincs páciensfiók.** A foglaláshoz név + e-mail kell, és **e-mailes megerősítés**. A megerősítésig a slot legfeljebb 30 percig foglalt, a lemondás a levélben kapott linkkel történik. Szolgáltatói és kezelői fiók marad; a regisztráció szolgáltatói regisztráció.
- **Hely:** beépített magyar településlista (név, irányítószám, koordináta), külső geokódoló nélkül. A szolgáltató települést és utcacímet ad meg, a páciens az ajánlásnál települést választ. Koordinátát, sugarat és időzónát kézzel nem kell megadni (a zóna: Europe/Budapest).
- **Időszakválasztás:** dátum naptárból, óra nélkül.
- **Ellátáskategóriák:** előre megadott alaplista; a szolgáltató nem hoz létre újat.
- **Vélemények:** 1–5 csillag + szöveg, csak lezajlott (CONFIRMED, múltbeli) foglalás után, szolgáltatónként egy e-mail címmel egy vélemény. Közzététel e-mailes megerősítés után; csak a becenév látszik. A szolgáltató jelenthet, a kezelő (OPERATOR) elrejthet.
- **Rendelőfotók:** lemezen tárolva (`booking.uploads.dir`), az adatbázisban csak metaadat; JPEG/PNG/WebP, max 5 MB, max 10 kép rendelőnként.

## Backlog (forrás: `otletek.txt`; részletes terv a `KODFELDERITES_ES_HIANYLISTA.md` 7. szakaszában)

- [x] „Nincs találat” csak tényleges keresés után jelenjen meg (kereső, ajánlás)
- [x] Ajánlásnál az időszak dátumválasztóval, óra nélkül
- [x] Térképhiba javítása („A térkép most nem érhető el. <cím>”): a profilnak nem volt koordinátája; Leaflet 1.9.4 webjarból, külön üzenet a hiányzó helyre és a betöltési hibára
- [x] Alap ellátáskategóriák, kötelező választás
- [x] Településlista; a profilon cím koordináta és időzóna nélkül; ajánlásnál településválasztó sugár helyett
- [x] Vendégfoglalás e-mail-megerősítéssel; a páciens-belépés megszűnik
- [x] Vélemények (becenév, e-mail-megerősítés, moderálás)
- [x] Rendelőfotók feltöltése és galéria
- [x] Pontos rendelőhely a térképen (szolgáltatói jelölő), naptáras időpontválasztó napi szabadidőpont-számmal weben és az alkalmazásban (spec 011)

A további, nem az ötletlistából származó hiányok (üzemeltetés, tesztek, API) a `KODFELDERITES_ES_HIANYLISTA.md`-ben vannak.

## Buktatók a helyi próbához

- Windows-os `curl`-lel a parancssori ékezetes szöveg (pl. `--data-urlencode "name=Árvíz"`) nem UTF-8-ként megy át; kézi próbánál `%C3%81`-szerű kódolást használj. Az alkalmazás az UTF-8-at helyesen kezeli.
- `@SpringBootTest` + `dev` profil + `spring.rabbitmq.dynamic=false` esetén az értesítési listener nem létező sorra iratkozna fel: ilyenkor `booking.notifications.enabled=false` kell.
