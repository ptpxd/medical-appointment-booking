# Kódfelderítés és hiánylista

Állapotfelmérés: 2026. december 16. (frissítve). Az előző változat több kritikus pontja azóta javítva lett; ez a dokumentum a jelenlegi kódot írja le, `fájl:sor` hivatkozásokkal. Az elérési utak rövidítése: `M/` = `backend/src/main/java/hu/medicalappointment/booking/`, `T/` = `backend/src/test/java/hu/medicalappointment/booking/`, `R/` = `backend/src/main/resources/`.

## 1. Felépítés röviden

Egyetlen Spring Boot 3.4.5 alkalmazás (Java 21) Thymeleaf-felülettel és REST API-val, PostgreSQL 17 + Flyway (V1–V11), RabbitMQ 4 + tranzakciós outbox, Leaflet-térkép. Modulok: `identity`, `provider`, `catalog`, `availability`, `booking`, `recommendation`, `notification`, `common`. Részletek: [README](README.md), [CLAUDE.md](CLAUDE.md).

## 2. Korábbi kritikus (P0) pontok – jelenlegi állapot

| Pont | Állapot | Bizonyíték / maradék |
|---|---|---|
| Éles, adatbázis-alapú belépés, regisztráció, jóváhagyás, jelszó-visszaállítás | **JAVÍTVA** | `M/identity/infrastructure/DatabaseSecurityConfiguration.java`, `PatientRegistrationService`, `ProviderApprovalService`, `PasswordResetService`, `IdentityRateLimiter`; V7, V10, V11. Maradék: nincs e-mail-ellenőrzés regisztrációkor; nincs felület fiók letiltására; az első OPERATOR kézzel állítandó. |
| Tárolt XSS a térkép felugró ablakában | **JAVÍTVA** | `R/static/js/provider-map.js:23-25` `textContent`-et használ; teszt: `backend/src/test/js/provider-map.test.js`. |
| Pácienslemondás nem szabadítja fel a slotot | **JAVÍTVA** | `M/booking/application/CancelProviderBookingService.java:47-78`; `T/booking/integration/BookingCancellationIntegrationTest.java`. A szolgáltatás neve félrevezető (páciens is ezt használja). |
| Lemondás utáni újrafoglalást tiltó UNIQUE, hibás JSON | **JAVÍTVA** | `R/db/migration/V6__booking_lifecycle.sql:18-26` részleges egyedi index; ObjectMapper-rel szerializált esemény. |
| Idempotenciakulcs eltérő payloaddal | **JAVÍTVA** | `M/booking/application/CreateBookingService.java:65-71,94-97` → 409. |
| Párhuzamos foglalás ütközéskezelése | **JAVÍTVA** (spec 009) | Sorzárolás és 100 kéréses teszt (`T/booking/integration/BookingConcurrencyIntegrationTest.java`); a REST-en a `DataIntegrityViolationException` 409 (`M/common/web/ApiProblemHandler.java`). Időpont-módosítás rendezett slotzárolással, 50 kéréses vegyes párhuzamossági teszttel (`T/booking/integration/BookingRescheduleIntegrationTest.java`). |
| Ajánlás összekeveri a szolgáltatót és a slotot | **JAVÍTVA** | `M/recommendation/application/RecommendAppointmentsService.java:40-52`. |
| Értesítési fogyasztó | **RÉSZLEGES** | Megvan (`M/notification/...`), de alapból ki van kapcsolva (`R/application.yml:31`), a `booking.notifications` sornak nincs TTL/max hossza (`M/common/infrastructure/AmqpConfiguration.java:20-22`), a levelek szövege általános (nincs dátum, szolgáltató). Valós SMTP-próba nincs. |

## 3. Nyitott hiányosságok

### Termék / felhasználói élmény (az `otletek.txt` alapján – ezek most készülnek, lásd 7. szakasz)

- ~~(kész, 1. fázis)~~ A kereső „Most nincs találat” üzenetet ír, akkor is, ha nem volt keresés (`R/templates/providers/search.html:28-30`); az ajánlóoldal a részletoldali linkről érkezve azonnal „nincs ajánlat”-ot mutat (`R/templates/recommendations/index.html:40-43`).
- Az ajánlásnál kézzel kell szélességet, hosszúságot, sugarat és UTC-eltolásos szöveges időpontot beírni (`R/templates/recommendations/index.html:18-27`).
- A profilban kézzel kell koordinátát és IANA-időzónát megadni (`R/templates/provider/profile-edit.html:26-34`); nincs település-adat és geokódolás.
- A kategóriákat a szolgáltató hozza létre mellékhatásként (`M/catalog/application/ManageServiceCatalog.java:45-47`), nincs alaplista.
- Térkép: a Leaflet verzió és SRI nélkül töltődik a unpkg-ről (`R/templates/providers/map.html:8,24`); koordináta nélkül és CDN-hiba esetén is ugyanaz a „A térkép most nem érhető el. <cím>” üzenet (`R/static/js/provider-map.js:8-9`); a részletoldal koordináta nélkül is térképlinket mutat.
- ~~Nincs vendégfoglalás~~ – kész (spec 006). ~~Nincsenek vélemények~~ – kész (spec 007). ~~Nincsenek rendelőfotók~~ – kész (spec 008).
- ~~(részben kész: a szolgáltatói lista és a vendégoldalak magyarul)~~ A foglalás státusza nyers angol enumként jelenik meg (`R/templates/bookings/mine.html:15`, `confirmation.html:14`, `provider/bookings.html:14`); több szolgáltatási hibaüzenet angol.
- HTML-ütközésnél a felület nem mutatja közvetlenül az alternatív időpontokat (`M/booking/web/PatientBookingViewController.java:68-70`).
- Nincs lemondási határidő-szabály; nincs megerősítő lépés lemondás előtt.

### Adminisztráció és fiókok

- Kezelői felület csak a szolgáltatói jóváhagyásokhoz van (`/operator/provider-approvals`). Nincs felhasználólista, letiltás, szolgáltató-moderálás, auditnapló.
- Nincs önkiszolgáló adatmódosítás, jelszócsere belépve, fióktörlés, adatexport.

### API és hibakezelés

- ~~Háromféle hibatest a REST-en~~ – kész (spec 009): a REST-kontrollerek egységes problem+json választ adnak (`ApiProblemHandler`). Maradék: a régi globális `ApiExceptionHandler` a HTML-kontrollereknél továbbra is szöveges 400-at adhat; a régi REST-végpontok (`/api/providers`, `/api/bookings`, `/api/provider/**`) entitásokat szerializálnak DTO helyett (az új publikus végpontok DTO-t adnak).
- `/api/bookings/me` szűrése memóriában történik.

### Teljesítmény

- Nincs lapozás egyetlen listában sem. A szolgáltatói foglaláslista minden foglalást beolvas és memóriában szűr (`M/provider/web/ProviderPortalViewController.java:243`, `M/booking/web/ProviderBookingController.java:41`).
- A p95 ≤ 1 s keresési cél nincs CI-ben mérve (`SearchPerformanceCheck` kézi).

### Események

- Az ajánlási vetületet (`recommendation_slot`) felépíti a fogyasztó, de semmi nem olvassa; alapból ki is van kapcsolva (`R/application.yml:29`). Vagy használni kell, vagy el kell hagyni.

### Tesztek

- Csak típuslétezést ellenőriznek: `T/provider/web/ProviderWorkflowIntegrationTest.java`, `T/recommendation/integration/RecommendationEventHandlerIntegrationTest.java`, `T/recommendation/web/RecommendationControllerIntegrationTest.java`. Az `AppointmentRankerTest` egyetlen esetet néz.
- `BrowserJourneyCheck` és `SearchPerformanceCheck` nem fut `mvn test`-tel és CI-ben.
- A Testcontainers-tesztek Docker nélkül csendben kimaradnak.
- A `backend/src/test/resources/application-test.yml` sérült utolsó sora javítva (2026-12-16).

### Üzemeltetés és biztonság

- Nincs Dockerfile / alkalmazáskonténer; a Compose csak PostgreSQL-t és RabbitMQ-t indít.
- CI (`.github/workflows/ci.yml`): csak `mvnw test` és a térkép JS-teszt; nincs csomagolás, függőség- és biztonsági vizsgálat, böngészős teszt.
- Maradvány: `/h2-console/**` CSRF-kivétel (`M/identity/infrastructure/SecurityConfiguration.java:36`), `anyRequest().permitAll()`.
- Nincs Content-Security-Policy fejléc.
- Adatvédelem: megőrzési/törlési szabályok, adatkezelési tájékoztató, érintetti jogok kiszolgálása nincs automatizálva (README „Adatvédelmi és biztonsági előfeltételek”).

### Dokumentáció

- Elavult feladatlisták: `specs/001-medical-appointment-booking/tasks.md` T071–T073 nyitottnak jelölve, de megvalósult.
- A README fültáblájából hiányzik a „Szolgáltatói jogosultság” és a kezelői „Kérelmek” menüpont; nem említi a JS-tesztet és a kézi ellenőrzéseket.

## 4. Javasolt sorrend

1. Az `otletek.txt` pontjai (7. szakasz) – folyamatban.
2. ~~`DataIntegrityViolationException` → 409, egységes hibatest~~ (kész, spec 009); státuszok magyar megjelenítése.
3. Lapozás és célzott lekérdezések a foglalási listákban.
4. Admin-alapfunkciók (letiltás, moderálás), auditnapló.
5. Dockerfile, CI-bővítés (csomagolás, függőségvizsgálat), CSP.
6. Ajánlási vetület: használat vagy eltávolítás.
7. Típuslétezés-tesztek cseréje valódi tesztekre.
8. Adatvédelmi folyamatok, éles üzemeltetési próbák.

## 7. Ötletlista megvalósítási terve (2026-12-16)

| Fázis | Tartalom | Mód |
|---|---|---|
| 1 | Üres állapotok, dátumválasztó, térképjavítás (Leaflet 1.9.4 webjarból), alapkategóriák | közvetlen – **kész** |
| 2 | Magyar településlista; profil: település + utca, koordináta és időzóna nélkül; ajánlás: településválasztó | közvetlen – **kész** |
| 3 | Vendégfoglalás e-mail-megerősítéssel, a páciens-belépés megszűnik | speckit (spec 006) – **kész** |
| 4 | Vélemények becenévvel, e-mail-megerősítéssel, moderálással | speckit (spec 007) – **kész** |
| 5 | Rendelőfotók | speckit (spec 008) – **kész** |

## 8. Szakdolgozati megfelelés (témabejelentő, 2026-12-17)

| Bejelentő pont | Állapot |
|---|---|
| Időpontok böngészése és foglalása | kész (web + publikus REST API, spec 009) |
| Párhuzamos foglalások kezelése | kész (sorzárolás, részleges egyedi index, EXCLUDE, párhuzamossági tesztek) |
| Lemondás és **módosítás** | kész (lemondás: spec 006; módosítás: spec 009) |
| Értesítések | kész (outbox → RabbitMQ → értesítés; `email_outbox`) |
| Ajánlott időpontok | kész (web + Expo-alkalmazás, település szerinti API: spec 010) |
| Expo (React Native) frontend | kész – `mobile/`, spec 010 (web, Android, iOS egy kódból; páciensoldal; Jest-tesztek, CI-job; a natív futtatást Expo Go-n kézzel kell kipróbálni) |
| C4-diagramok, use case-ek, ADR-ek | **hiányzik** – `docs/` |
