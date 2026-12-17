# Research: Mobilkliens-képes publikus felület és időpont-módosítás

## 1. Hibaválasz-formátum

- **Döntés**: RFC 9457 (`application/problem+json`) a Spring `ProblemDetail` típusával. Mezők: `type` (stabil URN, pl. `urn:idopontfoglalo:problem:conflict`), `title` (magyar), `status`, `detail` (magyar), és kiterjesztésként opcionálisan `errors` (`[{field, message}]`) és `alternatives` (szabad időpontok).
- **Indoklás**: szabványos, a Spring Boot 3 beépítetten támogatja, és a mobilkliens a `type` alapján ágazhat el. A magyar szöveg a `title`/`detail` mezőbe kerül, így a kliensnek nem kell fordítania.
- **Alternatívák**: saját `{code, message}` forma (nem szabványos); a meglévő vegyes forma (`{message}`, sima szöveg, üres törzs), amely a hibát okozza.

## 2. Hatókör: csak a REST-kontrollerek

- **Döntés**: új `ApiProblemHandler` (`@RestControllerAdvice(annotations = RestController.class)`, legmagasabb prioritással). A meglévő globális `ApiExceptionHandler` a HTML-kontrollereknél változatlanul marad.
- **Indoklás**: az FR-020 előírja, hogy a weboldal viselkedése ne változzon. Az általános `Exception`-kezelő csak a REST-kontrollereknél ad problem+json választ, a HTML-oldalak továbbra is a meglévő hibaoldalakat kapják (spec 005).
- **Szűrőszintű hibák**: a `/api/**` 401-es és 403-as válasza (belépési pont, hozzáférés-megtagadás), valamint a kérésszám-korlát 429-es válasza a szűrőből is problem+json formában megy ki, egy közös íróval (`ProblemResponses`).
- **Alternatívák**: a globális advice átírása kérésútvonal szerinti elágazással (nehezen követhető); `spring.mvc.problemdetails.enabled` (csak a beépített MVC-kivételekre hat).

## 3. Mezőnkénti validáció egyetlen forrásból

- **Döntés**: a `GuestBookingService.request` és a `ReviewService.submit` minden mezőhibát összegyűjt, és egy `FieldErrors`-t hordozó kivételt dob (`InvalidRequestException` / `InvalidReviewException` mezőlistával). A HTML-kontrollerek az első üzenetet mutatják, mint eddig, a REST pedig a teljes listát adja.
- **Indoklás**: a szabályok egy helyen maradnak (alkotmány III–IV). A Bean Validation megkettőzné a már meglévő magyar szabályokat.
- **Alternatívák**: `@Valid` + annotációk a kérésrekordokon (duplikált szabályok, eltérő üzenetek veszélye).

## 4. Időpont-módosítás zárolási sorrendje

- **Döntés**: (1) a foglalás jelenlegi slotjának zárolás nélküli kiolvasása; (2) a régi és az új slot zárolása **UUID szerint növekvő sorrendben** (`PESSIMISTIC_WRITE`); (3) a szolgáltatói profil zárolása (mint a foglalásnál); (4) a foglalás zárolása; (5) újraellenőrzés: ha a foglalás slotja közben megváltozott (párhuzamos módosítás), akkor ütközés. Ezután jön a régi slot felszabadítása (`BookingSlotRelease.release`), az új slot `BOOKED` állapotba tétele és a foglalás frissítése egy tranzakcióban.
- **Indoklás**: a meglévő kód sorrendje slot → profil → foglalás (lemondás, foglalás). Két slotnál a determinisztikus sorrend zárja ki a holtpontot két, egymás slotjaira kerülni próbáló módosítás között. A lemondás csak egy slotot zárol, és szintén slot → foglalás sorrendben, ezért vele sincs körkörös várakozás. Az adatbázis meglévő védelmei (aktív slotra egyedi index, átfedést tiltó EXCLUDE) második védvonalként maradnak; ha mégis sérülne valamelyik, az 409-es választ ad (lásd 5. pont).
- **Alternatívák**: optimista zárolás `@Version`-nel (újrapróbálás kell, és a vesztes nem kap determinisztikus választ); a „lemondás + új foglalás” két tranzakcióban (nem oszthatatlan, ezért az FR-006 sérülne).

## 5. Adatbázis-egyediségi ütközés

- **Döntés**: `DataIntegrityViolationException` → 409 `conflict` a REST-felületen. A HTML-útvonalakon a meglévő kezelés marad (a vendégfoglalási nézet maga kapja el a `DataAccessException`-t).
- **Indoklás**: a spec FR-016 pontja; a kódfelderítés P0-hiánya.

## 6. Hitelesítő jelsor a gépi felületen

- **Döntés**: a levélben kapott HMAC-jelsor (`EmailLinkSigner`) az `X-Link-Token` fejlécben érkezik. A foglalás vagy vélemény azonosítója az útvonalban van. A megerősítés a `BOOKING_CONFIRM`, a kezelés, lemondás és módosítás a `BOOKING_MANAGE`, a vélemény megerősítése a `REVIEW_CONFIRM` célú jelsort fogadja el. A sikeres foglalás-megerősítés válasza tartalmazza a kezelő jelsort (`manageToken`), ugyanúgy, ahogy a weboldal is a kezelőoldalra irányít át.
- **Indoklás**: fejlécben a jelsor nem kerül a hozzáférési naplókba és a böngészőelőzményekbe. A meglévő aláírás újrahasznosítható; nem kell tárolt token vagy fiók.
- **Alternatívák**: lekérdezési paraméter (naplózódik); JWT (fiók nélkül nincs mit kiadni, a HMAC elég).

## 7. CSRF és CORS

- **Döntés**: a CSRF-védelem alól csak az új, munkamenetet nem használó publikus útvonalak kerülnek ki (`/api/guest-bookings/**`, `/api/providers/*/reviews`, `/api/reviews/**`). Ezek nem olvasnak bejelentkezett felhasználót, így a CSRF nem alkalmazható rájuk. A munkamenetes `/api/bookings/**` és `/api/provider/**` CSRF-védett marad. CORS csak a publikus `/api/**` olvasó és vendég-útvonalakra vonatkozik, a `booking.api.cors.allowed-origins` lista alapján, credentials nélkül. Dev profilban az Expo fejlesztői eredetei engedélyezettek (`http://localhost:8081`, `http://localhost:19006`), alapból a lista üres.
- **Indoklás**: a natív mobilalkalmazásnak nincs szüksége CORS-ra, az Expo webes előnézetének igen. A credentials nélküli CORS nem teszi támadhatóvá a munkamenetes végpontokat.

## 8. Kérésszám-korlát a JSON-végpontokon

- **Döntés**: az `IdentityRateLimiter` szűrő védett útvonalai kiegészülnek a publikus API írási végpontjaival. JSON-kérésnél az azonosító e-mail címet a szűrő a (legfeljebb 16 KB-os, gyorsítótárazott) törzsből olvassa ki (`guestEmail` vagy `email` mező), majd a kérést a gyorsítótárazott törzzsel adja tovább. Túllépésnél `/api/**` alatt problem+json 429 a válasz.
- **Indoklás**: ugyanaz a korlát és ugyanaz a hely, mint a webes űrlapoknál (FR-002, FR-012). A kontrollerekbe nem kerül korlátozó logika.
- **Alternatívák**: korlátozás a kontrollerben egy explicit hívással (két helyen lenne a szabály).

## 9. Módosítási értesítés

- **Döntés**: a módosítás ugyanabban a tranzakcióban (a) `BookingRescheduled` outbox-eseményt ír (payload: `bookingId`, `previousSlotId`, `previousStartsAt`), és (b) `BOOKING_RESCHEDULED` levelet tesz az `email_outbox`-ba a vendégnek. A régi és az új időpont, valamint a kezelő hivatkozás küldéskor kerül a szövegbe (`BookingEmailRenderer`). A `NotificationInbox` az eseményből csak a szolgáltatónak ír értesítést (a vendég a levélsorból kapja). A `RecommendationEventHandler` az eseményre frissíti a vetületet.
- **Indoklás**: ugyanaz a minta, mint a megerősítésnél (vendég: `email_outbox`; szolgáltató: eseményalapú értesítés). A vendéglevél így akkor is kimegy, ha az eseményalapú értesítés ki van kapcsolva.
- **Korábbi időpont**: a foglalás `previous_starts_at` és `rescheduled_at` oszlopot kap (V17), hogy a levél és a szolgáltatói lista a korábbi időpontot is mutassa.

## 10. Publikus szolgáltatáslista

- **Döntés**: új `GET /api/providers/{id}/services`, amely egy közzétett szakember aktív szolgáltatásait adja (azonosító, név, leírás, időtartam, kategórianév). Ez a mobilkliensnek kell a szabad időpontok lekéréséhez (`serviceId`).
- **Indoklás**: a meglévő szabad időpont végpont `serviceId`-t vár, ami eddig csak HTML-ből derült ki. A `PublicServiceCatalog` újrahasznosítható.

## 11. Teszteszközök

- **Döntés**: JUnit 5 + MockMvc + Testcontainers PostgreSQL, a `GuestBookingIntegrationTest` mintáját követve. Párhuzamossághoz `ExecutorService` + `CountDownLatch` (mint a `BookingConcurrencyIntegrationTest`-ben). Új függőség nincs.
- **Megjegyzés**: Docker nélkül ezek a tesztek csendben kimaradnak; ezt a futtatás eredményében jelezni kell.
