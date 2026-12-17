# Orvosi időpontfoglaló rendszer

Az alkalmazás közzétett szolgáltatók és szabad időpontok keresésére, valamint páciensi foglalásra és szolgáltatói adatkezelésre szolgál.

## Architektúra és jelenlegi állapot

Az alkalmazás moduláris monolit: a Spring MVC és a Thymeleaf ugyanabból a Java-folyamatból szolgálja ki a felületet és a REST API-t. Az identitás, szolgáltató, katalógus, elérhetőség, foglalás, ajánlás és értesítés külön csomagokban működik. A PostgreSQL a foglalhatóság hiteles forrása; a foglalás és az outbox-esemény egy tranzakcióban keletkezik. A RabbitMQ a foglalástól független értesítési és ajánlási feldolgozást támogatja. A térkép és az SMTP rendelkezésre állása nem feltétele a foglalási tranzakciónak.

A páciensoldal egy **Expo (React Native) alkalmazás** is (`mobile/`): ugyanaz a kód fut weben, Androidon és iOS-en, és a lent leírt publikus REST API-t használja. A szolgáltatói és kezelői portál a Thymeleaf-felület marad.

Az implementált folyamatok önmagukban nem jelentenek éles üzemre való alkalmasságot: a külső SMTP-próba, a használhatósági és teljesítmény-elfogadás, az üzemeltető saját helyreállítási gyakorlata, valamint a független adatvédelmi és biztonsági jóváhagyás még szükséges. A nyitott feladatokat a `specs/004-complete-booking/tasks.md` tartalmazza.

## Előfeltételek

- Java 21 JDK
- Docker és Docker Compose

## Helyi indítás fejlesztői belépéssel

A projekt gyökeréből PowerShellben:

Korábbi, kötet nélkül futtatott PostgreSQL vagy RabbitMQ esetén az új kötetek nem veszik át automatikusan a régi konténer adatait. Újralétrehozás előtt készítsen és ellenőrizzen mentést; az alábbi indítás fejlesztési környezetre vonatkozik.

```powershell
docker compose up -d postgres rabbitmq mailpit
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Nyissa meg a `http://localhost:8080` címet. Várja meg, amíg az adatbázis és az alkalmazás elindul. Az alkalmazás alapértelmezésben a helyi PostgreSQL-hez és RabbitMQ-hoz csatlakozik; ezek elérhetősége az `application.yml` környezeti változóival módosítható. A Compose fejlesztési célú: alapértelmezett jelszavakat használ, portjai csak a helyi gépen érhetők el, adatait pedig névvel ellátott kötetek őrzik. A kötetek törlése (például `docker compose down --volumes`) adatvesztést okoz.

Ha az alkalmazás már fut a 8080-as porton, előbb állítsa le, majd indítsa újra a fenti `dev` paranccsal: a korábban indított példány nem veszi át automatikusan a módosításokat.

### Fejlesztői fiókok

A **Belépés** menüpontban a felhasználónév az e-mail-cím:

| Szerepkör | Felhasználónév | Jelszó |
|---|---|---|
| Jóváhagyásra váró fiók (a régi páciensszerepkör) | `patient@example.test` | `local-dev-only` |
| Szolgáltató | `provider@example.test` | `local-dev-only` |

Ezek nyilvános, kizárólag helyi tesztelésre szánt adatok. **A `dev` profilt ne használja éles vagy nyilvánosan elérhető környezetben**, és ne kapcsolja össze éles adatokkal: a belépés nem valódi felhasználók biztonságos hitelesítésére készült. A `dev` profil nélkül e két fejlesztői belépés nem érhető el. A `dev` indításkor a rendszer csak a hiányzó fejlesztői felhasználókat hozza létre; ha valamelyik e-mailhez más szerepkör vagy inaktív állapot tartozik, az indítás hibával megáll. Más felhasználókat nem ír felül.

Szerepkörváltás előtt nyissa meg a `http://localhost:8080/logout` címet, erősítse meg a kijelentkezést, majd lépjen be a másik fiókkal. Időpontfoglaláshoz nem kell belépni; a `patient@example.test` fiók a szolgáltatói jogosultság kérésének kipróbálására szolgál.

Az `/actuator/health` nyilvános alapállapotot ad. A többi actuator-végpont `OPERATOR` szerepkört igényel. A `booking.conflict`, `outbox.retry`, `notification.failure`, `outbox.backlog`, `notification.backlog`, `password.reset.backlog` és `broker.queue.ready` metrikák az `/actuator/metrics` alatt érhetők el. A brokeres mérő a sorban készen váró, nem az éppen feldolgozás alatt álló üzenetek számát adja; elérhetetlen vagy hiányzó sor esetén nem tekinthető nullának.

A `dev` profilon kívül a belépés az adatbázis aktív fiókjait és BCrypt-jelszólenyomatait használja; a letiltott, megváltozott szerepkörű vagy visszaállított jelszavú fiók meglévő munkamenete is megszűnik. A belépési oldalon szolgáltatói fiók regisztrálható (jóváhagyásig a „Szolgáltatói jogosultság kérése” menüpont érhető el); a fejlesztői profilban a regisztráció és a jelszó-visszaállítás nem használható, mert ott csak a két rögzített fejlesztői fiók működik.

A jelszó-visszaállítás alapból ki van kapcsolva. A bekapcsolásához az SMTP-beállításokon kívül szükséges a `BOOKING_PASSWORD_RESET_ENABLED=true`, a titokkezelőből származó, legalább 32 véletlen bájtot tartalmazó Base64-kódolt `BOOKING_PASSWORD_RESET_HMAC_KEY`, és a megbízható, HTTPS-es `BOOKING_PUBLIC_BASE_URL`. Minden alkalmazáspéldány ugyanazt a kulcsot használja. A rendszer a tokent 30 percre állítja ki, egyszeri használatát zárolással ellenőrzi, és az adatbázisban csak a lenyomatát tárolja; új kérelem érvényteleníti a korábbit. A `password_reset_delivery` táblában a küldési hibák és újrapróbálások láthatók. Kulcscserekor a még nem kézbesített hivatkozások nem állíthatók elő a régi kulcs nélkül; azokat újra kell kérni. A proxy és az alkalmazásnapló ne rögzítse a visszaállító URL paramétereit.

### Fiókműveletek visszaélésvédelme

A `dev` profilon kívül az adatbázisban közösen kezelt, 15 perces fix ablak korlátozza a fiókműveleteket. Belépésnél címenként legfeljebb 60, megadott normalizált fiókazonosítónként 20 kísérlet; regisztrációnál és visszaállítás kérésénél címenként 30, azonosítónként 5; a visszaállítás befejezésénél címenként 30 kérés engedélyezett. A sikeres és sikertelen próbák egyaránt számítanak. A 429-es válasz fióklétezéstől független; az adatbázis nem elérhetősége esetén a védelem nem kerülhető meg, hanem 503-as hiba keletkezik. A V11-ben keletkező adatbázisos HMAC-kulcsot és a mentéseket titokként kell védeni; a táblában címek és e-mailek helyett kulcsolt lenyomatok vannak, a lejárt számlálók időszakosan törlődnek.

Az alkalmazás kizárólag a közvetlen hálózati partner címét használja, és a továbbított címfejléceket nem bízza meg (`server.forward-headers-strategy: none`). Fordított proxy mögött ezért annak valamennyi felhasználója közös címkorlátba kerülhet: az éles peremproxyban külön, a hiteles klienscímre épülő, elosztott visszaélésvédelmet is be kell állítani, és az alkalmazás közvetlen megkerülését hálózati szabállyal tiltani kell. A fix ablak határán és sok különböző címmel próbálkozva a védelem nem jelent teljes DDoS-védelmet; egy támadó más azonosítójának ismétlésével átmeneti tiltást is okozhat. TLS-termináló proxy mögött állítsa be a `SERVER_SERVLET_SESSION_COOKIE_SECURE=true` értéket, HTTPS-t és megfelelő cookie-/proxyvédelmet; ne kapcsolja be ellenőrzés nélkül a kliens által hamisítható továbbított fejlécek feldolgozását.

Aktív páciens a **Szolgáltatói jogosultság** oldalon kérelmet nyújthat be. A kezelő az `/operator/provider-approvals` oldalon dönt; jóváhagyásig a kérelmező páciens marad, utána újra be kell jelentkeznie. Az első kezelői fiókot csak az üzemeltetésre jogosult adatbázis-kezelő állíthatja be: előbb ellenőrzött páciensfiókot kell létrehozni, majd annak személyazonosságát és azonosítóját függetlenül ellenőrizve, ellenőrzött és naplózott eljárással `OPERATOR` szerepkörre állítani. Nincs automatikus vagy alapértelmezett kezelői fiók. A kezelő döntése nem helyettesíti a szolgáltató személyazonosságának és jogosultságának intézményen kívüli ellenőrzését.

## A felület fülei és működése

| Fül vagy oldal | Cél és működés | Hozzáférés |
|---|---|---|
| **Időpontfoglaló / kezdőlap** | Bemutatja a rendszert, és keresést kínál a szakemberek között. | Nyilvános |
| **Szakemberek** | Közzétett szolgáltatók listája; név, cím vagy szolgáltatás szerint kereshető. A részleteknél megtekinthetők a szolgáltatások, a szabad időpontok és a térképes helyszín. | Nyilvános; foglalás fiók nélkül, név + e-mail címmel |
| **Ajánlások** | Egy ellátáskategórián belül a szakemberek szabad időpontjait hasonlítja össze. Település (irányítószámmal vagy névvel), legnagyobb távolság és naptárból választott időszak adható meg; rendelőnként egy kártya jelenik meg a legkorábbi 3 szabad időponttal, a rendelők távolság szerint rendezve (spec 013). Egy időpontra kattintva a rendelő adatlapja nyílik meg, az időpont előre kiválasztva. | Nyilvános |
| **Foglalásom kezelése** | A foglalás a levélben kapott hivatkozással kezelhető és mondható le; itt kérhető új hivatkozás az e-mail címre. | Nyilvános |
| **Szolgáltatóknak** | A szolgáltatói profil szerkesztése, mentése és közzététele; innen nyílnak a kezelőoldalak. | Szolgáltató |
| **Belépés** | Bejelentkezés szakembereknek és kezelőknek; innen érhető el a szolgáltatói regisztráció. A kijelentkezéshez lásd a fenti címet. | Nyilvános |

### Szolgáltatói kezelőoldalak

- **Profil és rendelő**: név, bemutatkozás, kapcsolat, település (a beépített listából) és utcacím megadása; a térkép és a távolság a település középpontját használja, az időzóna magyarországi. Mentés után a profil közzétehető vagy visszavonható. A keresésben csak a közzétett profil jelenik meg.
- **Szolgáltatások kezelése**: a saját profilhoz szolgáltatás, időtartam és kötelezően egy előre megadott ellátáskategória (pl. Fogászat, Kardiológia) adható meg; adatai, kategóriája és aktív állapota módosítható. Jövőbeli nyitott vagy foglalt időpont mellett az időtartam nem változtatható.
- **Elérhetőségek kezelése**: jövőbeli, a szolgáltatás időtartamával egyező időpont nyitható meg, módosítható vagy zárható le. A foglalt időpont nem módosítható közvetlenül. Az átfedések és az időátállításkor nem egyértelmű helyi időpontok elutasítottak; az időpontok a profil időzónáját használják.
- **Foglalások megtekintése**: a saját szolgáltatóhoz tartozó foglalások listája „Közelgő” (kezdés szerint növekvő) és „Korábbi” (csökkenő) nézetben, oldalanként 20 tétellel; a visszaigazolt foglalás innen lemondható.

A szolgáltatások és elérhetőségek használata előtt először menteni kell a szolgáltatói profilt. Üres adatbázis esetén a rendszer nem hoz létre automatikusan szakembert vagy foglalható időpontot: szolgáltatóként hozzon létre és tegyen közzé profilt, adjon hozzá szolgáltatást, majd nyisson időpontot. Ezután kijelentkezve a szakember részleteinél név és e-mail cím megadásával foglalhat; a megerősítő levél fejlesztői környezetben a Mailpitben (`http://localhost:8025`) olvasható.

### Vendégfoglalás

A páciens fiók nélkül foglal: a szakember oldalán a havi naptárban (minden napon a szabad időpontok számával) kiválaszt egy napot, majd az aznapi, óránként csoportosított időpontok közül egyet, megadja nevét és e-mail címét, és elfogadja az adatkezelést. Az időpontot a rendszer 30 percig (`BOOKING_GUEST_HOLD_MINUTES`) félreteszi, és megerősítő levelet küld; a foglalás csak a levélben lévő hivatkozáson, a „Foglalás megerősítése” gombbal válik véglegessé. Megerősítés nélkül a foglalás lejár, az időpont felszabadul. A megerősítés után a páciens kezelő hivatkozást kap, amellyel a jövőbeli foglalás lemondható; elveszett hivatkozás a **Foglalásom kezelése** oldalon kérhető újra (a válasz nem árulja el, van-e foglalás). Egy e-mail címhez egyszerre legfeljebb 3 megerősítetlen foglalás tartozhat.

Bekapcsolás: `BOOKING_GUEST_BOOKINGS_ENABLED=true`, a titokkezelőből származó, legalább 32 véletlen bájtos Base64 `BOOKING_EMAIL_LINK_HMAC_KEY`, a HTTPS-es `BOOKING_PUBLIC_BASE_URL`, valamint az SMTP-beállítások. Bekapcsolt funkció hiányos kulccsal vagy URL-lel nem indul el. A hivatkozások a foglalás azonosítójából és a kulcsból számolódnak, az adatbázis nem tárolja őket; kulcscserekor a régi hivatkozások érvénytelenné válnak, új kezelő hivatkozás kérhető. Kikapcsolt funkciónál a szakember oldala jelzi, hogy online foglalás nem érhető el. A kimenő levelek az `email_outbox` táblán keresztül, újrapróbálással mennek ki. A korábbi, páciensfiókos `/api/bookings` REST API átmenetileg megmaradt, a felület nem használja.

**Időpont-módosítás.** A kezelő hivatkozással megnyitott oldalon a megerősített, jövőbeli foglalás áttehető ugyanannál a szakembernél ugyanarra a szolgáltatásra egy másik szabad időpontra (a következő legfeljebb 20 szabad időpont közül). A művelet egy tranzakcióban foglalja le az új időpontot és szabadítja fel a régit; ha az új időpont közben elkelt, semmi nem változik. Sikeres módosítás után „Időpontja módosult” levél megy a korábbi és az új időponttal, a szolgáltató értesítést kap (`BookingRescheduled` esemény), a kezelő hivatkozás érvényes marad. Újabb e-mailes megerősítés nem kell.

A `dev` profil a vendégfoglalást, az értesítéseket és a Mailpitet (`localhost:1025`, webes felület: `http://localhost:8025`) bekapcsolja, és nyilvános, kizárólag helyi HMAC-kulcsot használ.

### Vélemények

Véleményt (becenév, 1–5 csillag, szöveg) az írhat, akinek az adott szakembernél megerősített, már elmúlt foglalása volt; a foglaláskor használt e-mail címet kell megadnia. A válasz mindig azonos, megerősítő levél csak jogosult címre megy ki; a vélemény a levélben kapott hivatkozással, 48 órán belül megerősítve jelenik meg, kizárólag a becenévvel. Szakemberenként e-mail címenként egy vélemény látszik: az újabb megerősített vélemény felváltja a régit. A szakember a **Vélemények** oldalon jelentheti a nem megfelelőt, a kezelő a **Vélemények moderálása** oldalon (`/operator/reviews`) elrejtheti vagy visszaállíthatja. A funkció a vendégfoglalással azonos beállításokat (levelezés, hivatkozás-aláírás) használja.


### Rendelő helye a térképen

A település megadásakor a rendelő koordinátája a település középpontja; ez csak közelítő hely, ezért a nyilvános térkép ilyenkor a település környékét mutatja (kör, „A rendelő pontos helye nincs megjelölve” felirattal), az alkalmazás pedig a címre keres az OpenStreetMapen. A szakember a **Profil és rendelő** oldalon a térképre kattintva vagy a jelölőt húzva megjelölheti a rendelő pontos helyét (legfeljebb 25 km-re a kiválasztott településtől); mentés után a nyilvános térkép, az alkalmazás és a távolság szerinti ajánlás ezt használja. A jelölő törölhető; település váltásakor a régi jelölő törlődik. Külső geokódoló szolgáltatás nincs.

### Rendelőfotók

A szakember a **Profil és rendelő → Rendelőfotók** oldalon legfeljebb 10 képet tölthet fel (JPEG, PNG vagy WebP, egyenként legfeljebb 5 MB), képaláírással, sorrendbe tehetően. A típust a rendszer a fájl tartalmából állapítja meg; a feltöltött fájlnevet nem használja. A képek csak közzétett profilnál érhetők el nyilvánosan. A fájlok a `BOOKING_UPLOADS_DIR` mappában (alapértelmezés: `./data/uploads`, a `backend` könyvtárhoz képest) vannak, az adatbázisban csak a metaadatuk; **a mentésnek ezt a mappát is tartalmaznia kell**, és visszaállításkor az adatbázissal azonos időpontú állapotot kell visszatenni. A képek helyadatát (EXIF) a rendszer nem távolítja el.
### Gépi API

A `specs/001-medical-appointment-booking/contracts/openapi.yaml` tartalmazza a végpontokat és válaszokat. A nyilvános szolgáltatókeresés szöveg, szolgáltatás és koordinátapár szerinti szűrést támogat; a megadott sugárhoz koordinátapár szükséges. A foglalás és a szolgáltatói műveletek szerepkörös munkamenetet és CSRF-tokent igényelnek. API-névtérben hitelesítés hiányában 401, hibás jogosultságnál vagy CSRF-tokennél 403 a válasz; a böngészős oldalakon megmarad a bejelentkezési átirányítás.

**Publikus (fiók nélküli) API a mobilkliensnek** – szerződés: `specs/009-mobile-api-reschedule/contracts/public-api.yaml`:

| Végpont | Leírás |
|---|---|
| `GET /api/providers/{id}/services` | közzétett szakember aktív szolgáltatásai |
| `GET /api/providers/{id}/availability?serviceId=…` | szabad időpontok |
| `POST /api/guest-bookings` (`Idempotency-Key` fejléc) | foglalási kérés → 202, megerősítő levél |
| `POST /api/guest-bookings/{id}/confirm` | megerősítés a levélben kapott jelsorral; a válasz a kezelő jelsort is adja |
| `GET` / `DELETE /api/guest-bookings/{id}` | foglalás lekérése / lemondása kezelő jelsorral |
| `POST /api/guest-bookings/{id}/reschedule` | időpont-módosítás kezelő jelsorral |
| `POST /api/guest-bookings/manage-links` | kezelő hivatkozások újrakérése (mindig 202) |
| `GET` / `POST /api/providers/{id}/reviews`, `POST /api/reviews/{id}/confirm` | vélemények listája, beküldése, megerősítése |
| `GET /api/providers?q=…&categoryId=…`, `GET /api/providers/{id}` | keresés és adatlap: szolgáltatások kategóriával, értékelés, fotók, `bookingEnabled` (`PublicProviderView`, spec 010) |
| `GET /api/categories` | a közzétett szolgáltatásokban használt ellátáskategóriák |
| `GET /api/recommendations/nearby/providers?categoryId&settlement&from&to` | ajánlott rendelők település és időszak (`yyyy-MM-dd`) szerint: távolság, a legkorábbi legfeljebb 3 időpont, `totalSlots` (spec 013; ezt használja az alkalmazás) |
| `GET /api/recommendations/nearby?categoryId&settlement&from&to` | ugyanez időpontonként, csoportosítás nélkül (régebbi alkalmazásverziókhoz, változatlan) |

A levélben kapott jelsor (a hivatkozás `token` paramétere) az `X-Link-Token` fejlécben megy, nem a címben. Ezek az útvonalak nem használnak munkamenetet, ezért nem kell hozzájuk CSRF-token; a munkamenetes `/api/bookings/**` és `/api/provider/**` CSRF-védett marad. A kérésszám-korlát a webes űrlapokéval azonos (JSON-kérésnél az e-mail címet a törzsből olvassa).

A szolgáltatói gépi profilvégpont (`PUT /api/provider/profile`, munkamenettel és CSRF-tokennel) a portállal azonos szabályokat követ: `displayName`, `description`, `publicContact`, kötelező `settlement` (név, „név (irányítószám)” vagy irányítószám) és `streetAddress`, valamint opcionálisan együtt megadott `latitude`/`longitude` a pontos helyhez (legfeljebb 25 km-re a településtől). Időzónát és szabad szöveges címet nem fogad; ismeretlen településre, fél koordinátára vagy túl távoli jelölőre 400-at ad.

**Hibaválaszok.** Minden REST-végpont hibája `application/problem+json` (RFC 9457): `type` (`urn:idopontfoglalo:problem:validation|not-found|conflict|too-many-requests|unavailable|unauthorized|forbidden|internal`), magyar `title` és `detail`; érvénytelen bemenetnél `errors` (`[{field, message}]`), foglalt időpontnál `alternatives` (legfeljebb 5 szabad időpont). Az adatbázis egyediségi ütközése 409, a váratlan hiba 500 belső részlet nélkül. A HTML-oldalak hibakezelése nem változott.

**Alkalmazás-hivatkozás a levelekben.** Ha a `BOOKING_APP_BASE_URL` be van állítva (pl. `https://app.example.hu` vagy `idopontfoglalo://`), a megerősítő, kezelő és vélemény-levelek a webes hivatkozás mellett egy „Megnyitás az alkalmazásban: …” sort is tartalmaznak ugyanazzal az úttal és jelsorral. Üresen (alapérték) nincs ilyen sor; érvénytelen érték esetén az alkalmazás nem indul el. A `dev` profilban `http://localhost:8081`.

**CORS.** Böngészős kliens (pl. Expo web) a publikus útvonalakat csak a `BOOKING_API_CORS_ALLOWED_ORIGINS` (vesszővel elválasztott) listában szereplő eredetről érheti el, sütik nélkül; alapból a lista üres. A `dev` profil a `http://localhost:8081` és `http://localhost:19006` eredetet engedi.

## Páciensalkalmazás (Expo)

```powershell
cd mobile; npm install; npx expo start --web   # http://localhost:8081, a dev backend ellen
```

Tesztadatok a helyi adatbázisba: `.\scripts\seed-dev-providers.ps1` 16 közzétett rendelőt hoz létre 10 településen, különböző ellátáskategóriákkal, a következő két hét hétköznapjaira szabad időpontokkal és véleményekkel. Újrafuttatható (a korábbi tesztrendelőket előbb törli, az időpontokat a mai naptól számolja); `-Remove` kapcsolóval törli őket. Csak a `@seed.example.test` címmel jelölt adatokat érinti.

Telefonon Expo Go-val (`npx expo start`), ilyenkor az `EXPO_PUBLIC_API_URL` a gép LAN-címe legyen. Részletek, ellenőrző parancsok és buktatók: `mobile/README.md`; a kézi forgatókönyv: `specs/010-expo-patient-app/quickstart.md`.

## Tesztek

```powershell
cd backend
.\mvnw.cmd test
```

Egyes integrációs tesztekhez működő Docker szükséges. A fejlesztői belépés célzott tesztjei:

```powershell
.\mvnw.cmd "-Dtest=DevelopmentSecurityConfigurationTest,DevelopmentUserInitializerTest" test
```

A páciensalkalmazás ellenőrzése (a CI is futtatja):

```powershell
cd mobile; npm run typecheck; npx expo lint; npm test; npx expo export --platform web
```

A V6 adatbázis-migráció megőrzi a korábbi foglalásokat, és tiltja a nyitott vagy foglalt időpontok átfedését. Ha a meglévő adatokban ilyen átfedés van, a migráció megáll; az ütközéseket adatmentés után rendezni kell az újraindítás előtt.

A V7 migráció normalizálja az e-mail-címeket. Ha két korábbi cím normalizálás után egyezne, vagy egy cím üres, a migráció nem vonja össze a fiókokat: mentés után az üzemeltetőnek kell rendeznie az érintett adatokat.

A V8 minden régi szolgáltatáshoz külön kategóriát rendel, még azonos nevűeknél is. A V12 előre megadott alapkategóriákat vesz fel; új szolgáltatás csak ezek közül választhat, a régi szolgáltatás megtarthatja korábbi kategóriáját. A V13 betölti a magyar településlistát (GeoNames irányítószám-adatbázis, CC BY 4.0, https://www.geonames.org); a korábbi, település nélküli profiloknál a szolgáltatónak ki kell választania a települést.

A foglalási és lemondási esemény adatbázisba kerül; a publikáló csak sikeres, továbbítható RabbitMQ-visszaigazolás után jelöli közzétettnek, hiba esetén később újrapróbálja. Az értesítési fogyasztó eseményazonosító alapján deduplikál, a páciensnek és a szolgáltatónak külön kézbesítési sort hoz létre, és az SMTP-hibákat késleltetve újrapróbálja. Az értesítések feldolgozása alapból ki van kapcsolva; ilyenkor a `booking.notifications` sor nem jön létre, így a broker nem gyűjt fel olvasatlan eseményeket.

Az értesítések bekapcsolásához állítsa be a `BOOKING_NOTIFICATIONS_ENABLED=true`, `BOOKING_MAIL_HOST`, `BOOKING_MAIL_PORT`, `BOOKING_MAIL_FROM` és szükség esetén a titokkezelőből származó `BOOKING_MAIL_USERNAME`/`BOOKING_MAIL_PASSWORD` értékeket. Az SMTP STARTTLS és a szervertanúsítvány ellenőrzése alapértelmezésben kötelező. A `BOOKING_MAIL_REQUIRE_TLS=false` csak elkülönített helyi tesztkiszolgálóval használható, felhasználónév és jelszó nélkül.

A `notification` tábla `PENDING` státusza és `last_error`, `attempt_count`, `next_attempt_at` mezői alapján a hiba ellenőrizhető; a `SENT` csak az SMTP-szerver általi elfogadást jelenti, nem a címzetthez érkezést. SMTP-megszakadás vagy alkalmazásösszeomlás esetén az elfogadás visszaigazolása elveszhet, ezért az e-mail többször is megérkezhet; az esemény üzleti feldolgozása ettől függetlenül deduplikált. Az érvénytelen vagy sikertelenül feldolgozott brokerüzenet a tartós `booking.events.dlq` sorba kerül; jogosult üzemeltető a hiba kijavítása után az eredeti törzs és fejlécek megőrzésével juttassa vissza a megfelelő `booking.events` exchange-be, és ellenőrizze az eredményt. Valós SMTP-szolgáltatóval végzett kézbesítési és üzemeltetési próba továbbra is szükséges.

Az ajánló olvasómodellből dolgozik (spec 012): a `recommendation_slot` tábla szolgáltatásonként és kezdési idő szerint indexelve tartja a nyitott időpontokat. A szolgáltató műveletei (időpont felvétele, módosítása, lezárása; szolgáltatás módosítása; profil mentése, közzététele, felfüggesztése) a tranzakció lezárása után azonnal frissítik az érintett rendelő sorait; a foglalási és lemondási eseményeket a `booking.events` sor fogyasztója dolgozza fel eseményazonosító alapján deduplikálva (`BOOKING_RECOMMENDATION_EVENTS_ENABLED`, alapból `true`); a teljes vetületet egy időzítő is újraépíti (`BOOKING_RECOMMENDATION_REBUILD_DELAY_MS`, alapból 30 000 ms). A frissítés mindig a jelenlegi adatbázisállapotból számol, ezért egy késve érkező esemény nem állítja vissza a régi állapotot. Az olvasómodell csak jelölteket ad: a találatokat az ajánló az élő táblákon újra ellenőrzi (nyitott, jövőbeli időpont, közzétett rendelő, aktív szolgáltatás, aktuális koordináta), így foglalt vagy lezárt időpontot nem ajánl. A rangsor: távolság, majd kezdési idő, holtversenyben az időpont azonosítója. A rendelő vagy szolgáltatás törlése kaszkádolva törli a vetület sorait (V19).

A RabbitMQ-sorok csak a bekapcsolt fogyasztóhoz jönnek létre: a `booking.events` sor az ajánlási fogyasztóhoz, a `booking.notifications` sor az értesítésekhez. Mivel a publikáló a kézbesíthetetlen eseményt hibának veszi és újrapróbálja, legalább egy fogyasztónak bekapcsolva kell lennie. Egy korábbi telepítés által létrehozott, már nem használt sort a broker nem töröl magától; ezt az üzemeltető a RabbitMQ kezelőfelületén törölheti, miután meggyőződött róla, hogy üres vagy a tartalma nem kell.

## Telepítési megjegyzések

Az alkalmazás Java 21 alatt a `backend` könyvtárban a `.\mvnw.cmd package` paranccsal építhető, majd a létrejött Spring Boot JAR `java -jar` paranccsal indítható. A `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME` és `RABBITMQ_PASSWORD` környezeti változók adják meg a kapcsolódást. Éles környezetben ezeket biztonságos titokkezelőből kell biztosítani, nem a tárolóba vagy a forráskódba írni; a helyi alapértelmezett hitelesítő adatokat nem szabad használni. A Flyway indításkor futtatja a migrációkat, ezért előtte mentés és helyreállítási terv szükséges.

Ez még nem éles telepítési jóváhagyás: az adott külső levelezővel végzett próba, az üzemeltetési környezet mentési próbája és a biztonsági, adatvédelmi felülvizsgálat hiányzik.

### Mentés, migráció és visszaállítás

A feltöltött rendelőfotók mappáját (`BOOKING_UPLOADS_DIR`) az adatbázissal együtt mentse. A mentést jogosult kezelő, PostgreSQL 17 klienssel készítse a kijelölt adatbázisról; a hitelesítést például védett `PGPASSFILE`-lal biztosítsa, a fájlt pedig titkosítva, hozzáférés- és megőrzési szabállyal tárolja. A `pg_dump` bináris kimenetét PowerShellben ne irányítsa szöveges átirányítással:

```powershell
pg_dump --host=127.0.0.1 --port=5432 --username=booking --format=custom --file="C:\backup\booking.dump" booking
```

Visszaállítás előtt hozzon létre **elkülönített, üres** céladatbázist, ellenőrizze annak címét és nevét, majd például:

```powershell
pg_restore --host=127.0.0.1 --port=15432 --username=booking --dbname=booking_restore --no-owner --exit-on-error "C:\backup\booking.dump"
```

A fenti cél csak példa; éles vagy meglévő adatbázisra ne futtassa. Ellenőrizze a felhasználókat, szolgáltatókat, aktív és lemondott foglalásokat és kapcsolataikat, valamint a Flyway-verziót. A tesztelt mentés nem helyettesíti a rendszeres, naplózott üzemeltetői visszaállítási próbát. Frissítés előtt ellenőrzött mentés szükséges; ütköző V6-adatoknál az indítás megáll, az adatokat mentés után rendezni kell. Hibás frissítésnél a visszaállítási tervet kövesse; ne módosítsa kézzel a Flyway-verziót.

### Incidenskezelés

Adatbázis- vagy brokerhiba esetén ne állítson sikeres foglalást vagy kézbesítést ellenőrzés nélkül. Korlátozza az érintett hozzáférést, értesítse az üzemeltetési felelőst, vizsgálja a naplókat és az `outbox_event` publikálatlan, hibás és esedékes tételeit; a naplóba ne másoljon személyes adatot. Helyreállítás előtt őrizze meg a szükséges bizonyítékokat, majd dokumentálja a hatást, intézkedést és a próbákat. Személyesadat-incidensnél a kijelölt adatvédelmi felelőst is be kell vonni.

### Adatvédelmi és biztonsági előfeltételek

- Hozzáférés csak egyedileg azonosított, feladatra jogosult személynek; az adatbázis, a mentés, a broker és a naplók hozzáférését külön kell korlátozni és felülvizsgálni.
- Az üzemeltető adatgazdával és jogi szakértővel határozza meg a célonkénti megőrzési időket, zárolásokat és törlési határidőket, beleértve a mentéseket és naplókat is. Az alkalmazás jelenleg nem automatizálja ezek érvényesítését.
- Törlési kérelemnél jogosult kezelő ellenőrizze a személyazonosságot, a jogalapot, a megőrzési kötelezettségeket, a kapcsolódó adatokat és a mentések kezelését; az elvégzett intézkedést rögzítse. A rendszerben még nincs teljes önkiszolgáló törlési folyamat.
- A törlési vizsgálat terjedjen ki a felhasználói fiókra, szolgáltatói profilra, foglalásokra, jóváhagyásokra, visszaállító tokenekre és kézbesítésekre, értesítésekre, eseményekre, brokerre, naplókra, mentésekre és a külső levelezőnél tárolt adatokra is. A kapcsolódó idegen kulcsok és megőrzési követelmények miatt ne töröljön találomra adatbázissorokat: a jogilag jóváhagyott, ellenőrzött törlési vagy anonimizálási eljárást és a mentések lejáratának kezelését az adott üzemeltetésnek még ki kell dolgoznia és próbálnia. Visszaállítás után az érvényesített törlési kérelmeket ismét alkalmazni és ellenőrizni kell.
- Éles használat előtt független biztonsági és adatvédelmi felülvizsgálat, dokumentált incidensfelelősség, mentés-visszaállítási gyakorlat és a külső szolgáltatók megfelelő szerződéses felülvizsgálata szükséges. A fenti útmutató nem tanúsít jogi megfelelést.

## Technológia

- Java 21 / Spring Boot 3.4.5: web, biztonság, JPA és AMQP
- PostgreSQL 17 és Flyway: foglalási adatok és verziózott séma
- RabbitMQ 4: aszinkron értesítési és vetületi események
- Thymeleaf / Leaflet: szerveroldali és térképes felület
- Testcontainers / JUnit: integrációs és versenytesztek

A részletes tervek és szerződések a `specs/` könyvtárban találhatók.
