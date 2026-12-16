# Kódfelderítés, architektúra és hiánylista

Állapotfelmérés: 2026. december 16. A dokumentum a munkakönyvtárban ekkor látható, nem commitolt változtatásokat is figyelembe veszi.

## Vezetői összefoglaló

Az alkalmazás egy **Java/Spring Boot alapú, szerveroldali webfelületet és REST API-t tartalmazó moduláris monolit**. A szolgáltatói profil, szolgáltatás, időpont, foglalás, keresés, térkép és egyszerű ajánlás jelentős része már létezik. Az adatbázis PostgreSQL, az eseményközvetítéshez RabbitMQ és tranzakciós outbox alapjai vannak jelen.

**Nem tekinthető kész, éles egészségügyi foglalórendszernek.** A legfontosabb akadályok: éles felhasználókezelés hiánya; hibás/hiányos lemondási és újrafoglalási életciklus; a párhuzamos foglalási hiba és az idempotencia hiányos kezelése; hibás szolgáltató–időpont párosítás az ajánlásokban; valamint az értesítés és az eseményvezérelt ajánlási vetület tényleges fogyasztójának hiánya. A kritikus végpontok és a 100 párhuzamos kérés követelménye nem kellően bizonyított tesztekkel.

Az „alkalmazás teljes” nincs egyértelműen definiálva, ezért alább külön szerepelnek az **eredeti specifikáció szerinti MVP-hiányok**, illetve az **éles üzemhez javasolt**, termék- vagy üzemeltetési döntést igénylő feladatok. A lista a vizsgált állapot legfontosabb, forrással alátámasztott megállapításait tartalmazza; statikus felderítés nem bizonyíthatja minden lehetséges hiba hiányát.

## Hatókör és bizonyítékok

- Elvárások: [eredeti specifikáció](specs/001-medical-appointment-booking/spec.md), [architektúraterv](specs/001-medical-appointment-booking/plan.md), [eredeti feladatlista](specs/001-medical-appointment-booking/tasks.md), [frontend-specifikáció](specs/002-frontend-backend-integration/spec.md), [fejlesztői belépés terve](specs/003-development-login-guide/tasks.md) és [OpenAPI-szerződés](specs/001-medical-appointment-booking/contracts/openapi.yaml).
- Megvalósítás: a [Java-forrás](backend/src/main/java/hu/medicalappointment/booking/), a [sablonok és statikus állományok](backend/src/main/resources/), a [migrációk](backend/src/main/resources/db/migration/), a [tesztek](backend/src/test/java/) és a [Maven-konfiguráció](backend/pom.xml).
- Graphify: a meglévő [gráfjelentés](graphify-out/GRAPH_REPORT.md) és egy architektúra-lekérdezés segítette a navigációt. A jelentés 2026. december 11-i, `637f3db2` commitot és 1142 csomópontot jelez; a munkafa nem tiszta, ezért a gráf frissessége a helyi változtatásokra nem garantált. A gráf **EXTRACTED** és **INFERRED** kapcsolatokat is tartalmaz; a lenti megállapítások az ellenőrzött fájlokon alapulnak, nem kizárólag következtetett gráféleken.
- A `backend/target/` buildkimenet, nem forrás; az ottani régi tesztjelentés csak történeti információ. Ebben a felderítésben nem történt alkalmazásindítás, új tesztfuttatás, terhelési, biztonsági, böngészős vagy felhasználói teszt. A helyi Docker démon a vizsgálatkor nem volt elérhető.

## 1. Felépítés és technológiák

```text
Böngésző
  ├─ HTML / űrlapok ──> Spring MVC kontrollerek ──> Thymeleaf + CSS/JS
  ├─ REST /api/** ────> REST kontrollerek
  └─ Leaflet ─────────> külső OpenStreetMap-csempék
                            |
                 alkalmazási szolgáltatások
                            |
             Spring Data JPA / Hibernate
                            |
                PostgreSQL + Flyway
                  └─ outbox tábla ──> ütemezett kiadó ──> RabbitMQ
                                                            └─ tervezett fogyasztók
```

Egyetlen Spring Boot alkalmazás és telepítési egység van, **nem mikroszolgáltatás-rendszer**. A HTML-kontrollerek több helyen közvetlenül JPA-repozitóriumot is használnak; az alkalmazási szolgáltatások más modulok infrastruktúráját is közvetlenül elérik. A domainosztályok JPA-annotált entitások: a megvalósítás tehát nem tiszta hexagonális/Clean Architecture, és nem teljesíti maradéktalanul a [terv](specs/001-medical-appointment-booking/plan.md) JPA- és infrastruktúrafüggetlen domainre, illetve modulok közti alkalmazási interfészekre vonatkozó elképzelését. Az [ArchUnit-teszt](backend/src/test/java/hu/medicalappointment/booking/architecture/ModuleBoundaryTest.java) csak a domain Spring-függőségét ellenőrzi, minden modulhatárt nem.

| Terület | Konkrét megvalósítás és szerep |
|---|---|
| Nyelv és build | Java 21 célverzió, Maven Wrapper; Spring Boot 3.4.5, [pom.xml](backend/pom.xml). |
| Web | Spring MVC, Thymeleaf szerveroldali renderelés, saját CSS és kevés JavaScript. Nincs külön SPA vagy külön frontend build. |
| Biztonság | Spring Security, munkamenetes űrlapos bejelentkezés, CSRF, `PATIENT` / `PROVIDER` szerepkörök; fejlesztői profilban memóriabeli hitelesítés. |
| Adatok | Spring Data JPA/Hibernate; PostgreSQL 17 a Compose-ban; Flyway V1–V5 migrációk. |
| Üzenetek | Spring AMQP, RabbitMQ 4, adatbázisos outbox és dead-letter infrastruktúra; a teljes fogyasztói folyamat még nincs kész. |
| Térkép | Leaflet CDN-ről, OpenStreetMap csempék; a cím szövegesen is megjelenik. |
| Tesztelés | JUnit, Spring Test/MockMvc, Mockito, ArchUnit és PostgreSQL Testcontainers függőség. |
| Megfigyelhetőség | Actuator `health`, `info`, `metrics`; két deklarált Micrometer-számláló. |

### Modulok és felelősségük

| Modul | Jelenlegi szerep | Fontos kapcsolatok |
|---|---|---|
| `identity` | Felhasználómodell, szerepkörös védelem, fejlesztői felhasználók. | A kontrollerek e-mail alapján keresik az adatbázisbeli felhasználót; a dev bejelentkezés külön memóriabeli felhasználókat használ. |
| `provider` | Profil létrehozása, mentése, közzététele, nyilvános keresés és szolgáltatói portál. | Profilhoz szolgáltatások, helyszín, időzóna, időpontok és foglalások tartoznak. |
| `catalog` | Szolgáltatások létrehozása és közzétett profilok aktív szolgáltatásainak lekérdezése. | A szolgáltatás egy konkrét szolgáltatói profilhoz tartozik, nem általános szakterületi katalóguselem. |
| `availability` | Konkrét nyitott/foglalt/lezárt időablakok létrehozása és lezárása. | Egy slot szolgáltatóhoz és szolgáltatáshoz tartozik; az átfedésekhez adatbáziskorlát is van. |
| `booking` | Foglalás létrehozása, listázása, páciens- és szolgáltatói lemondás részleges megvalósítása. | Slotot, pácienst és szolgáltatót kapcsol össze; létrehozáskor outbox-eseményt ír. |
| `recommendation` | Távolság és időpont szerinti rangsor, HTML- és REST-végpont. | Jelenleg közvetlen adatbázis-olvasást használ, nem a tervezett eseményvezérelt vetületet. |
| `notification` | Tervezett értesítési felelősség. | A fő forrásfában nincs benne Java-implementáció. |
| `common` | Outbox, RabbitMQ-konfiguráció, feldolgozott események, metrikák, API-hibakezelés. | Az eseménykiadó ütemezett; tényleges, bekötött fogyasztót nem találtam. |

## 2. A fő folyamatok jelenleg

### Keresés és szolgáltatói kezelés

1. A látogató a `/` vagy `/providers` oldalról indul. A HTML-keresés a közzétett profilok nevében, címében, leírásában és szolgáltatásaiban keres; a részletoldal az adott szolgáltatáshoz tartozó jövőbeli, `OPEN` slotokat jeleníti meg ([PublicProviderViewController](backend/src/main/java/hu/medicalappointment/booking/provider/web/PublicProviderViewController.java)).
2. A szolgáltató mentheti és publikálhatja profilját, új szolgáltatást és slotot hozhat létre, nyitott slotot lezárhat, valamint foglalásait listázhatja és lemondhatja ([ProviderPortalViewController](backend/src/main/java/hu/medicalappointment/booking/provider/web/ProviderPortalViewController.java)).
3. A nyilvános térkép a profil koordinátáira épít, és a címet külön is mutatja ([térképsablon](backend/src/main/resources/templates/providers/map.html), [térképkód](backend/src/main/resources/static/js/provider-map.js)).

### Foglalás és védelem

1. A páciens kiválaszt egy slotot; az űrlap idempotenciakulcsot küld. A [CreateBookingService](backend/src/main/java/hu/medicalappointment/booking/booking/application/CreateBookingService.java) tranzakcióban ellenőrzi az állapotot, `BOOKED` állapotba teszi a slotot, foglalást és `BookingConfirmed` outbox-eseményt ment.
2. A [V3 migráció](backend/src/main/resources/db/migration/V3__availability_and_booking.sql) egyedi slotfoglalást, páciensenkénti egyedi idempotenciakulcsot és PostgreSQL GiST kizáró korlátot ad az átfedő aktív foglalások ellen. Ez fontos adatbázis-védelmi réteg, **de nem bizonyítja önmagában**, hogy az összes versenyhelyzet felhasználóbarát 409-es választ és alternatívákat eredményez.
3. A páciens saját foglalást listázhat; az API-n lemondhatja. A szolgáltatónak külön lemondási útvonala van. A két útvonal viselkedése és az újrafoglalás jelenleg nem konzisztens.

### Ajánlás és események

Az [ajánlószolgáltatás](backend/src/main/java/hu/medicalappointment/booking/recommendation/application/RecommendAppointmentsService.java) koordináták és sugár alapján szűr, Haversine-távolság szerint, majd idő szerint rendez ([AppointmentRanker](backend/src/main/java/hu/medicalappointment/booking/recommendation/domain/AppointmentRanker.java)). Ez **szabályalapú keresés**, nem gépi tanulás vagy orvosi diagnózis. A valós idejű foglalhatóságot mindig a foglalási tranzakciónak kell újra ellenőriznie.

Az [OutboxPublisher](backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/OutboxPublisher.java) egy másodperces késleltetéssel RabbitMQ-ra küldi a nem publikált eseményeket. A [RecommendationEventHandler](backend/src/main/java/hu/medicalappointment/booking/recommendation/infrastructure/RecommendationEventHandler.java) önmagában csak feldolgozottsági rekordot ír; nincs Rabbit-listenerhez és vetületfrissítéshez kötve. Az adatbázisban létrehozott ajánlási vetület nem az aktuális ajánlási lekérdezés adatforrása.

## 3. Kritikus hiányosságok – az MVP és a biztonságos használat akadályai

| Prioritás | Megállapítás és bizonyíték | Szükséges teendő / elfogadási feltétel |
|---|---|---|
| P0 | **Nincs éles felhasználó-életciklus és adatbázis-alapú hitelesítés.** A két szerepkörös belépés kizárólag `dev` profilban, memóriában van; a dev adatbázisrekordok jelszava helyőrző. Nincs alkalmazásspecifikus regisztráció, jelszó-visszaállítás vagy fiókkezelés. Forrás: [dev security](backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/DevelopmentSecurityConfiguration.java), [initializer](backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/DevelopmentUserInitializer.java), [security](backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/SecurityConfiguration.java). | Ki kell választani és biztonságosan implementálni az éles identitásszolgáltatót/fióklétrehozást, jelszó- és státuszkezelést, szerepkör-kiosztást és a szolgáltatók jogosultságának ellenőrzését. Dev profil és tesztfiókok ne kerüljenek nyilvános környezetbe. Negatív szerepkör- és inaktívfiók-tesztek szükségesek. |
| P0 | **Tárolt XSS-kockázat a térképes felugró ablakban.** A szolgáltató által megadott címet a [térképkód](backend/src/main/resources/static/js/provider-map.js) stringként adja a Leaflet `bindPopup` metódusának, amely HTML-tartalomként kezeli; a [profilvalidáció](backend/src/main/java/hu/medicalappointment/booking/provider/application/ManageProviderProfileService.java) a címet nem HTML-szövegként semlegesíti. A támadás gyakorlati kihasználhatóságát itt nem teszteltük. | A felugró tartalom szöveges DOM-csomópontként történő létrehozása és böngészős regressziós biztonsági teszt szükséges; a többi felhasználói tartalom megjelenítését is át kell tekinteni. |
| P0 | **Pácienslemondás után a slot nem szabadul fel, és nincs lemondási esemény.** Az [API-kontroller](backend/src/main/java/hu/medicalappointment/booking/booking/web/PatientBookingController.java) csak a foglalás állapotát menti; a páciensoldalon lemondógomb sincs. | Közös, tranzakciós lemondási üzleti folyamat kell jogosultság-, állapot- és meghatározott időbeli szabályokkal, slotkezeléssel és outbox-eseménnyel; HTML-felületi művelet és tesztek is kellenek. |
| P0 | **A szolgáltatói lemondás újranyitja a slotot, de az ugyanazon slotra vonatkozó `UNIQUE` foglalási korlát a lemondott rekord után is megmarad.** Ez megakadályozza, hogy ugyanarra a slotra új foglalási rekord készüljön. A szolgáltatói eseményként összeállított karakterlánc idézőjelei ráadásul túl vannak escape-elve, így nem érvényes JSON objektumszöveg ([lemondási szolgáltatás](backend/src/main/java/hu/medicalappointment/booking/booking/application/CancelProviderBookingService.java), [V3 séma](backend/src/main/resources/db/migration/V3__availability_and_booking.sql), [outbox JSONB](backend/src/main/resources/db/migration/V2__event_outbox.sql)). | A történet és újrafoglalás adatmodelljét és migrációját együtt kell javítani; kizárólag egy aktív foglalás maradjon megengedett. JSON-szerializálóval létrehozott eseményt, teljes DB-tranzakciót és sikeres lemondás–újrafoglalás folyamatot kell PostgreSQL-lel tesztelni. |
| P0 | **Idempotenciakulcs eltérő kéréssel is visszajátssza a régi foglalást.** A mentett `payloadHash` nincs összehasonlítva sem a [kontrollerben](backend/src/main/java/hu/medicalappointment/booking/booking/web/BookingController.java), sem a [szolgáltatásban](backend/src/main/java/hu/medicalappointment/booking/booking/application/CreateBookingService.java). A HTML új oldalbetöltéskor új kulcsot generál, ezért bizonytalan hálózati eredmény utáni újrapróbálás kezelése külön vizsgálandó. | Azonos kulcs és azonos payload adja vissza az eredetit; más payload esetén 409. A párhuzamos azonos kulcsú kérést és a bizonytalan válasz utáni ismétlést is tesztelni kell. Az eredeti feladatlistában T071 is nyitott. |
| P0 | **Ütközéskezelés nem teljes a DB-s versenyben.** Nincs sloton látható optimista verzió vagy explicit lock; a tranzakciók között az adatbázis-egyediség/kizáró korlát dönthet. Az általános [API-hibakezelő](backend/src/main/java/hu/medicalappointment/booking/common/web/ApiExceptionHandler.java) a DB-kényszersértést nem alakítja általánosan üzleti konfliktussá és alternatívákká; a HTML `DataAccessException` esetén bizonytalan eredményt jelez. | Valódi PostgreSQL-en 100 egyidejű, alkalmazáson át érkező kérés: legfeljebb egy aktív foglalás, a vesztesek helyes 409/használható alternatíva, nem hamis siker; zárolás, tranzakció és kényszersértés leképezése legyen konzisztens. |
| P0 | **Az ajánlás összekeverheti a szolgáltatót és másik szolgáltató slotját.** A [ciklus](backend/src/main/java/hu/medicalappointment/booking/recommendation/application/RecommendAppointmentsService.java) minden publikált profil mellett az összes slotot vizsgálja, de nem ellenőrzi, hogy `slot.providerProfileId == profile.id`. A felhasználó így téves szolgáltatót, címet, távolságot vagy időzónát láthat egy slothoz. | Profil–szolgáltatás–slot kapcsolatot a lekérdezésben és tesztben érvényesíteni, több szolgáltatós negatív esettel. Csak valós, jogosult és nyitott jövőbeli slot legyen ajánlható; foglaláskor újra kell ellenőrizni. |
| P0 | **Nincs tényleges értesítési fogyasztó/csatorna.** A foglalási esemény önmagában nem e-mail/SMS vagy más kézbesítés; a `notification` forrásmodul üres. Szolgáltatói lemondásról a páciens automatikus értesítése nem igazolt, ami az FR-007 szempontjából különösen fontos. | El kell dönteni a csatornát és üzleti szabályt; a lemondásról és visszaigazolásról tartós, idempotens, hibát és újrapróbálást kezelő kézbesítést kell készíteni és végponttól végpontig ellenőrizni. |

## 4. További specifikációs és működési hiányok

### Foglalhatóság, időpontok és adatkonzisztencia

- **A nyitott és már foglalt slotok átfedése külön kezelést igényel.** A slotokra vonatkozó adatbázis-kizárás csak az `OPEN` állapotra érvényes, az alkalmazási ellenőrzés pedig csak azonos szolgáltatású nyitott slotokat vizsgál ([ManageAvailabilityService](backend/src/main/java/hu/medicalappointment/booking/availability/application/ManageAvailabilityService.java), [V3](backend/src/main/resources/db/migration/V3__availability_and_booking.sql)). Egy új slot így foglalt időintervallummal is átfedhet; az aktív foglalásokat védő másik DB-korlát később blokkolhatja a foglalást. Az elérhetőség létrehozásakor és ajánlásakor is ki kell zárni a nem foglalható átfedést; versenytesztek szükségesek.
- **Múltbeli slot létrehozása nincs kifejezetten tiltva**, a szolgáltatás-időtartam és a slot hossza közti üzleti szabály sincs ellenőrizve. Tisztázandó az elvárás, majd szerveroldali validáció és teszt szükséges.
- **Közzététel/aktivitás ellenőrzése foglaláskor:** a létrehozási szolgáltatás a slot állapotát és idejét vizsgálja, de nem ellenőrzi kifejezetten a profil publikált és szolgáltatás aktív állapotát. A publikus elérhetőségi API sem szűri kifejezetten a profil státuszát és a múltbeli slotokat ([PublicAvailabilityController](backend/src/main/java/hu/medicalappointment/booking/availability/web/PublicAvailabilityController.java)). A publikus láthatósági és foglalhatósági szabályokat központilag kell tisztázni és tesztelni.
- **Időzóna és óraátállítás:** a részletoldal és az időpontkezelés használja a szolgáltató zónáját, de a [pácienslista](backend/src/main/resources/templates/bookings/mine.html), [visszaigazolás](backend/src/main/resources/templates/bookings/confirmation.html) és [szolgáltatói foglaláslista](backend/src/main/resources/templates/provider/bookings.html) közvetlenül a tárolt `startsAt` értéket írja ki, explicit helyi zóna nélkül. A `LocalDateTime.atZone` átállítási rés/átfedés esetére nem kér felhasználói döntést. Következetes helyi megjelenítés és DST-tesztek kellenek.
- **Lemondási szabály és időbélyeg:** az eredeti specifikáció a határidőt külön döntésre hagyja; az entitás `cancel()` csak státuszt állít, miközben a sémában `cancelled_at` is létezik ([Booking](backend/src/main/java/hu/medicalappointment/booking/booking/domain/Booking.java), [V3](backend/src/main/resources/db/migration/V3__availability_and_booking.sql)). Szabályt, auditálható időbélyeget és a múltbeli időpontok kezelését kell meghatározni.
- **Foglalási UX:** a HTML-konfliktus visszairányít másik időpont keresésére, de nem jeleníti meg közvetlenül a kivételben lévő alternatívákat. A bizonytalan művelet után a saját foglalások ellenőrzését javasolja, ami jó alap, de a teljes hálózati újrapróbálás és idempotencia UX még igazolandó.
- **Szolgáltatói naptár és életciklus:** külön nyitott slotlista és foglaláslista van, nem egyesített naptár; szolgáltatásmódosítás/inaktiválás, profil visszavonása, illetve slot módosítása nincs teljes kezelési útvonalként megvalósítva. Ezeket a termékszabályokkal és az eredeti FR-006 / US2 alapján kell pontosítani.

### Ajánlás, keresés és térkép

- **Preferenciák hiányos felületi támogatása:** az API elfogad időablakot, helyet és sugarat, de az [ajánlási űrlap](backend/src/main/resources/templates/recommendations/index.html) csak szolgáltatást kér; alapértelmezés a budapesti koordináta és 500 km. A páciens nem tudja a fő rangsorolási preferenciáit ott megadni. A koordináták, sugár és időablak határértékeit szerveroldalon is validálni kell.
- **Szolgáltatásmodell-korlát:** a választott `serviceId` egy konkrét szolgáltató saját szolgáltatása; nincs közös szakterület-/szolgáltatástípus, amely alapján több szolgáltató azonos ellátását természetesen össze lehetne hasonlítani. A közös katalógus termék- és adatmodell-döntés; addig nem szabad általános, több szolgáltatós ajánlónak nevezni a jelenlegi szűrést.
- **Teljesítmény:** az ajánló minden közzétett szolgáltatóhoz újra lekéri az összes slotot; a szolgáltatói foglalásnézet minden foglalást beolvas és memóriában szűr ([ajánló](backend/src/main/java/hu/medicalappointment/booking/recommendation/application/RecommendAppointmentsService.java), [portál](backend/src/main/java/hu/medicalappointment/booking/provider/web/ProviderPortalViewController.java)). Célzott, indexelt és lapozható adatbázis-lekérdezések, valamint p95-mérés kellenek.
- **Térképfallback:** a szöveges cím létezik, de a külső CDN/csempe hibáinak teljes böngészős kezelése és tesztje nem bizonyított. A Leaflet URL nem rögzít konkrét verziót; külső szolgáltatási, adatvédelmi és rendelkezésre állási feltételeket tisztázni kell.

### REST-szerződés és hibakezelés

- A [nyilvános provider API](backend/src/main/java/hu/medicalappointment/booking/provider/web/PublicProviderController.java) listát ad és nem alkalmazza az OpenAPI-ban megadott `q`, `service`, koordináta és sugár szerinti szűrést; a szerződés `{items: [...]}` formát ír le. A HTML-keresés ettől külön valóban szűr.
- A publikus availability végpont nem kezeli a szerződésben kötelező `from`/`to` paramétereket; a `/api/bookings/me` sem használja a megadott státusz- és időszűrőket. A service-létrehozás ténylegesen `profileId`-t is vár, ami eltér a bemutatott szerződés törzsétől. A foglalás részletei a szerződésben a tulajdonos szolgáltatónak is láthatók, míg a jelenlegi `/api/bookings/**` szabály pácienshez köti a hozzáférést.
- A hiányzó erőforrások, jogosultsági hibák, validáció, DB-konfliktusok és szolgáltatói `ManageAvailabilityService.ConflictException` nem egységes, szerződés szerinti HTTP-hibatestet/státuszt kapnak minden útvonalon. Szükséges a kontraktus és implementáció tudatos egyeztetése, DTO-k, egységes hibamodellek és valódi HTTP-szerződéstesztek.

### Üzenetek és megfigyelhetőség

- **A tervezett ajánlási vetület nem élő:** nincs bekötött `@RabbitListener`, provider-/slot-/booking-vetületfrissítés és újraépítés. Az eseménykezelő csak deduplikációs rekordot ment; önmagában nem dolgoz fel üzleti eseményt. Az eredeti T074 nyitott.
- **Outbox megbízhatósága nincs végig biztosítva:** a kiadó minden nem publikált eseményt lekér, nem szűr `nextAttemptAt` szerint; a küldést követően azonnal publikáltnak jelöli, a forrásban nincs látható publisher-confirm/return alapú igazolás vagy több példány közti eseményfoglalás. A küldés utáni DB-hiba duplikációt, a brokerrel kapcsolatos sikertelen kézbesítés felismerésének hiánya eseményvesztési kockázatot jelenthet. Megerősítések, időzített retry/backoff, többpéldányos koordináció, DLQ-üzemeltetés és idempotens fogyasztók integrációs tesztje szükséges.
- **Metrikák csak deklarálva vannak:** a [két számláló](backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/ObservabilityConfiguration.java) növelését a fő forrásban nem találtam. A hibák, outbox-hátralék, feldolgozási késés, 409-esek és elérhetőség mérését, riasztásait és biztonságos metrika-hozzáférését ki kell alakítani.

## 5. Tesztek és ellenőrizetlen követelmények

- Vannak értékes MVC-, profil-, katalógus-, rangsorolási, hibakezelési és fejlesztői bejelentkezési tesztek a [tesztforrásban](backend/src/test/java/), de a fájl nevéből nem következik teljes integrációs lefedettség.
- A [BookingConcurrencyIntegrationTest](backend/src/test/java/hu/medicalappointment/booking/booking/integration/BookingConcurrencyIntegrationTest.java) nem indít 100 párhuzamos alkalmazáskérést; egy külön teszttáblát hoz létre és egy rekordot szúr be. A SQL-stringek idézőjelezése is felülvizsgálandó, mielőtt Dockerrel futtatott bizonyítéknak tekintenénk.
- A [BookingControllerIntegrationTest](backend/src/test/java/hu/medicalappointment/booking/booking/web/BookingControllerIntegrationTest.java), [ProviderWorkflowIntegrationTest](backend/src/test/java/hu/medicalappointment/booking/provider/web/ProviderWorkflowIntegrationTest.java) és [RecommendationEventHandlerIntegrationTest](backend/src/test/java/hu/medicalappointment/booking/recommendation/integration/RecommendationEventHandlerIntegrationTest.java) jelenleg típusok létezését ellenőrzi, nem a nevükben sugallt teljes működést. Az [OpenApiContractTest](backend/src/test/java/hu/medicalappointment/booking/contract/OpenApiContractTest.java) csak a fájl meglétét vizsgálja.
- A meglévő, korábban generált Surefire XML-ek összesen **45 tesztet, 0 hibát és 2 kihagyást** jeleztek; ez nem friss futás, a kihagyottak a concurrency és a dev-login integrációs teszt. Az eredeti feladatlista T075 is nyitott. A riportok származása/időpontja és a jelenlegi forráshoz való pontos megfelelés nincs itt igazolva.
- Pótlandó: teljes PostgreSQL/Flyway integráció és 100 kéréses versenyteszt; idempotencia és lemondás/újrafoglalás; valós HTTP-szerepkörök és kontraktus; RabbitMQ-publikálás, retry, duplikáció, DLQ és fogyasztók; több szolgáltatóhoz tartozó ajánlás; DST; teljes böngészős keresés–foglalás–lemondás és szolgáltatói útvonal.
- Az eredeti sikerkritériumok 90%-os/3 perces használhatósága, 95%-os ajánlás- és térképcélja, illetve a terv szerinti keresési/ajánlási **p95 ≤ 1 másodperc** nincs a jelen felderítés során mérve. A frontend-specifikáció 360/768/1280 px és billentyűzetes követelményeihez a feladatlista korábbi ellenőrzést említ, de jelen jelentés nem ismételte meg; automatizált és manuális akadálymentességi/használhatósági vizsgálat javasolt.

## 6. Éles üzemhez szükséges további döntések és munka

Az alábbiak nem mind szerepelnek kötelező első kiadásbeli funkcióként a specifikációban, de valós személyes adatokat kezelő szolgáltatás előtt jellemzően szükségesek:

1. **Adatvédelem és jog:** adatkezelési célok és jogalap, tájékoztató, megőrzési/törlési idők, érintetti jogok, adatfeldolgozók és incidenskezelés; egészségügyi adatok tényleges körének és kockázatainak szakértői felülvizsgálata. A foglalás ténye és a kapcsolódó szolgáltatás is érzékeny következtetésre adhat alapot; jogi minősítéshez szakértő kell.
2. **Üzemeltetési biztonság:** TLS és proxybeállítások, környezetfüggő titkok, erős DB/broker-hitelesítés, jogosultságminimalizálás, rate limiting, biztonságos session/cookie és naplózás; megfelelő biztonsági és függőségi vizsgálat. Az [application.yml](backend/src/main/resources/application.yml) és [Compose](compose.yaml) helyi alapértelmezett kapcsolati adatai nem éles konfigurációk.
3. **Telepítés és mentés:** jelenleg a Compose csak PostgreSQL-t és RabbitMQ-t indít, alkalmazáskonténer/Dockerfile és verziókövetett CI workflow nem található a vizsgált fában; nincs definiált perzisztens Compose-volume. Konténer újralétrehozásakor az adatok megtartása nem biztosított. Kell éles telepítési terv, perzisztens tárolás, rendszeres mentés és helyreállítási próba, migrációs és rollback terv.
4. **Üzletmenet:** monitorozás, riasztás, naplómegőrzés, hozzáférési/auditnapló, rendelkezésre állás, incidenskezelés, kapacitás és üzemeltetési felelősök; elérhetőségi és helyreállítási célok megállapítása.
5. **Termékdöntések:** szolgáltatók hitelesítése és moderálása, lemondási határidő és felelősség, értesítési csatorna, közös szakterületi katalógus, keresési preferenciák, adminisztráció és támogatási folyamat. Fizetés, telemedicina, klinikai karton és útvonaltervezés az eredeti tervben nem része az MVP-nek; csak új igény esetén kell hozzáadni.

## 7. Javasolt megvalósítási sorrend

1. **Biztonságos hozzáférés és üzleti szabályok:** éles identitás, szerepkörök és szolgáltatói jogosultság; lemondási szabály, közös katalógus és értesítési csatorna eldöntése.
2. **Foglalási invariánsok:** idempotencia, tranzakció, párhuzamosság, slotátfedés, foglalhatósági és tulajdonosi ellenőrzés, lemondás/újrafoglalás, migráció. Mindenhez valódi PostgreSQL-es verseny- és életciklustesztek.
3. **Helyes keresés és ajánlás:** hibás profil–slot párosítás javítása, aktuális foglalhatóság és preferenciák, időzónák és DST, célszerű lekérdezések.
4. **Megbízható mellékhatások:** érvényes eseményséma, outbox retry/confirm, idempotens fogyasztók, értesítés és – ha továbbra is szükséges – ajánlási vetület és újraépítés; RabbitMQ-s integráció.
5. **Szerződés és felület:** OpenAPI egyeztetése, hibaválaszok, teljes páciens- és szolgáltatói életciklus, akadálymentesség, mobil és térképfallback.
6. **Kiadási kapuk:** teljes teszt- és CI-folyamat, 100 kéréses versenyteszt, mért teljesítmény és használhatóság, biztonsági/adatvédelmi felülvizsgálat, dokumentált telepítés, mentés és visszaállítás.

## 8. Fejlesztői indítás és konfiguráció – jelenlegi állapot

A részletes, aktuális helyi útmutató a [README-ben](README.md) található. Röviden Java 21 és Docker mellett: a projekt gyökeréből `docker compose up -d postgres rabbitmq`, majd a `backend` könyvtárban `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`. Üres adatbázisban a szolgáltatót, szolgáltatást és időpontot létre kell hozni; a dev fiókok csak helyi tesztelésre valók.

A [közös konfiguráció](backend/src/main/resources/application.yml) a `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` környezeti változókat és a 8080-as portot használja; a [dev konfiguráció](backend/src/main/resources/application-dev.yml) a datasource URL-t külön rögzíti. A Flyway aktív, a Hibernate a sémát validálja. A teljes teszt parancsa `.\mvnw.cmd test`; a Docker-függő esetek futásához működő daemon kell.

A README hasznos felhasználói és fejlesztői belépési útmutató, de az eredeti FR-014 szerinti részletes architektúra-indoklást, minden fontos könyvtár szerepét/verzióját és a fenti ismert korlátokat még érdemes vele összhangba hozni.
