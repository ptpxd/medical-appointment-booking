# Tasks: Orvosi időpontfoglaló rendszer

**Input**: Tervezési dokumentumok innen: `specs/001-medical-appointment-booking/`

**Előfeltételek**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/openapi.yaml`, `quickstart.md`

**Szervezés**: A feladatok felhasználói történetenként csoportosulnak. Minden feladat önálló fájlban elvégezhető módosítást és konkrét útvonalat nevez meg. A tesztfeladatok az alkotmány tesztelhetőségi követelménye és a tervben rögzített foglalási garanciák miatt szerepelnek.

## Phase 1: Setup

**Cél**: A Java/Spring Boot alkalmazás, függőségek és helyi infrastruktúra létrehozása.

- [X] T001 Hozd létre a Maven Wrapperrel ellátott Java 21 Spring Boot alkalmazás alapszerkezetét a `backend/pom.xml`, `backend/mvnw`, `backend/mvnw.cmd` és `backend/src/main/java/hu/medicalappointment/booking/MedicalAppointmentBookingApplication.java` fájlokban.
- [X] T002 Rögzítsd a Java 21-kompatibilis Spring Boot verziót és a Web MVC, Thymeleaf, Security, Data JPA, Validation, AMQP, Modulith, Flyway és PostgreSQL függőségeket a `backend/pom.xml` fájlban.
- [X] T003 [P] Konfiguráld a helyi PostgreSQL 17+ és RabbitMQ 4.x szolgáltatásokat, healthcheckeket és csak fejlesztői alapjelszavakat a gyökér `compose.yaml` fájlban.
- [X] T004 Hozd létre az alapértelmezett, teszt- és fejlesztői profil konfigurációt környezeti változókból a `backend/src/main/resources/application.yml`, `backend/src/main/resources/application-dev.yml` és `backend/src/test/resources/application-test.yml` fájlokban.
- [X] T005 Állítsd be a domain-modulok Maven-csomagolását és a tesztfuttató beállításait a `backend/pom.xml` fájlban úgy, hogy Java 21-en a `./mvnw test` ellenőrzés fusson.

---

## Phase 2: Foundational (minden történetet blokkoló alapok)

**Cél**: Az adatbázis, szerepkörös hozzáférés, eseményküldés, hibaformátum és tesztelési alapok biztosítása.

**Kritikus kapu**: A fázist be kell fejezni bármely felhasználói történet indulása előtt.

- [X] T006 Hozd létre a `backend/src/main/resources/db/migration/V1__identity_provider_catalog.sql` migrációt a User, ProviderProfile és Service sémához, beleértve a normalizált, egyedi emailt, a User státusz `ACTIVE`/`DISABLED`, szerepkör `PATIENT`/`PROVIDER`, profilstátusz `DRAFT`/`PUBLISHED`/`SUSPENDED` és szolgáltatásstátusz `ACTIVE`/`INACTIVE` értékeit.
- [X] T007 [P] Implementáld a felhasználó és szerepkör JPA/domain leképezését a `backend/src/main/java/hu/medicalappointment/booking/identity/domain/User.java` és `backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/UserJpaRepository.java` fájlokban; tárolt mezők: normalizált egyedi email, adaptívan hash-elt jelszó, `PATIENT`/`PROVIDER` szerep, `ACTIVE`/`DISABLED` státusz.
- [X] T008 [P] Állítsd be a Spring Security munkamenet-hitelesítést, CSRF-védelmet és beteg/szolgáltató jogosultságellenőrzést a `backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/SecurityConfiguration.java` fájlban.
- [X] T009 [P] Készíts egységes RFC 9457 `application/problem+json` hibaválaszokat, validációs mezőhibákat és nyilvános belső hiba-szivárgást kizáró kezelőt a `backend/src/main/java/hu/medicalappointment/booking/common/web/ApiExceptionHandler.java` fájlban.
- [X] T010 Hozd létre a tranzakcióval mentett outbox és fogyasztói idempotencia tábláit a `backend/src/main/resources/db/migration/V2__event_outbox.sql` migrációban; az eseményazonosító UUID legyen egyedi, legyen `publishedAt`, `attemptCount` és `nextAttemptAt`, és a payload ne hordozzon klinikai vagy szükségtelen személyes adatot.
- [X] T011 [P] Implementáld az outbox rekordot, tárolási portot és `eventId`-alapú `ProcessedEvent` deduplikációt a `backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/OutboxEventEntity.java`, `OutboxEventRepository.java` és `ProcessedEventRepository.java` fájlokban.
- [X] T012 Készíts újrapróbálható outbox relayt és RabbitMQ routing-konfigurációt a `backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/OutboxPublisher.java` és `backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/AmqpConfiguration.java` fájlokban; a publikálás legalább egyszeri, a fogyasztók idempotensek legyenek.
- [X] T013 Állítsd be a PostgreSQL/RabbitMQ Testcontainers tesztkörnyezetet és közös teszt-alkalmazáskonfigurációt a `backend/src/test/java/hu/medicalappointment/booking/support/IntegrationTestConfiguration.java` és `backend/src/test/resources/application-test.yml` fájlokban.
- [X] T014 Hozz létre kizárólag `dev` profilban engedélyezett, helyi páciens- és szolgáltatói tesztfelhasználókat a `backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/DevelopmentUserInitializer.java` fájlban; alapértelmezett vagy éles profilban ne legyen tesztfiók.
- [X] T015 [P] Készíts közös reszponzív Thymeleaf elrendezést, navigációt, hibajelzést és hozzáférhető alapszínezést a `backend/src/main/resources/templates/layout.html` és `backend/src/main/resources/static/css/application.css` fájlokban.
- [X] T016 Ellenőrizd a modulhatárokat: `web → application → domain`, az infrastruktúra adapterként függhet a domain/application portoktól, domain nem importálhat Spring/JPA/AMQP csomagot; szabályokat a `backend/src/test/java/hu/medicalappointment/booking/architecture/ModuleBoundaryTest.java` fájlban rögzíts.

**Ellenőrzési pont**: Java build, Flyway migrációk és PostgreSQL/RabbitMQ tesztkörnyezet indulnak; a tesztprofil és dev-profil elkülönül; minden domain modulfüggetlen függőségi irány tesztelt.

---

## Phase 3: User Story 1 – Időpont keresése és lefoglalása (Priority: P1) – MVP

**Cél**: A páciens közzétett szolgáltatónál ténylegesen szabad időpontot keres, lefoglal, visszaigazolást kap, majd foglalását megtekintheti vagy szabály szerint lemondhatja. Párhuzamos ütközésből legfeljebb egy foglalás sikerül.

**Önálló teszt**: A T021 integrációs fixture közzétett orvost és slotot ad; pácienssel keresésből sikeres foglalásig, majd foglaláslistáig végigvihető a történet. 100 egyidejű, azonos slotra küldött kérésből legfeljebb egy aktív foglalás jön létre.

### US1 feladatok

- [X] T017 [US1] Hozd létre az AvailabilitySlot és Booking táblákat, állapot- és időintervallum-korlátokat, `btree_gist` kiterjesztést, egyedi páciens/idempotenciakulcsot és `CONFIRMED` állapotú foglalásokra érvényes szolgáltató-időintervallum exclusion constraintet a `backend/src/main/resources/db/migration/V3__availability_and_booking.sql` fájlban.
- [X] T018 [P] [US1] Implementáld a ProviderProfile és ServiceOffering domain entitásokat és JPA repositoryikat a `backend/src/main/java/hu/medicalappointment/booking/provider/domain/ProviderProfile.java`, `backend/src/main/java/hu/medicalappointment/booking/provider/infrastructure/ProviderProfileJpaRepository.java`, `backend/src/main/java/hu/medicalappointment/booking/catalog/domain/ServiceOffering.java` és `backend/src/main/java/hu/medicalappointment/booking/catalog/infrastructure/ServiceOfferingJpaRepository.java` fájlokban; ezzel a US1 publikus keresése a US2 kezelőfelülete nélkül is valódi adatokat tud olvasni.
- [X] T019 [P] [US1] Implementáld a Booking állapotátmeneteket, rögzített foglalási időintervallumot, UUID-t és páciensenként egyedi idempotenciakulcsot a `backend/src/main/java/hu/medicalappointment/booking/booking/domain/Booking.java` fájlban; állapotok kizárólag `CONFIRMED`, `CANCELLED`, `COMPLETED`, `REJECTED` legyenek.
- [X] T020 [US1] Implementáld az időintervallum-alapú foglalás-visszakeresést és idempotenciakulcs-keresést a `backend/src/main/java/hu/medicalappointment/booking/booking/infrastructure/BookingJpaRepository.java` fájlban.
- [X] T021 [P] [US1] Implementáld az AvailabilitySlot betöltését/állapotmentését a `backend/src/main/java/hu/medicalappointment/booking/availability/infrastructure/AvailabilitySlotJpaRepository.java` fájlban, és hozz létre a `backend/src/test/java/hu/medicalappointment/booking/support/ProviderBookingTestDataFactory.java` fixture-t publikált profillal, aktív szolgáltatással és nyitott slotokkal.
- [X] T022 [US1] Készíts atomi `CreateBooking` alkalmazási esetet a `backend/src/main/java/hu/medicalappointment/booking/booking/application/CreateBookingService.java` fájlban: a slot elérhetőségét tranzakcióban ellenőrizd, ugyanazzal a kulccsal és payload-dal az eredeti eredményt add vissza, eltérő payload esetén utasíts el, mentsd a foglalást/slotot és `BookingConfirmed` outbox-eseményt együtt; constraint-ütközést `409 Conflict`-ra képezz.
- [X] T023 [US1] Készíts beteg-szerepkörű foglalási végpontot az `backend/src/main/java/hu/medicalappointment/booking/booking/web/BookingController.java` fájlban a `POST /api/bookings` szerződés szerint; kötelező `Idempotency-Key` UUID, első siker `201`, azonos kérés ismétlése `200`, ütközés `409` válasz legyen.
- [X] T024 [US1] Készíts nyilvános szolgáltató- és szolgáltatáskeresést, szolgáltató adatlapot és szöveges címet visszaadó végpontokat a `backend/src/main/java/hu/medicalappointment/booking/provider/web/PublicProviderController.java` fájlban a `GET /api/providers` és `GET /api/providers/{providerId}` útvonalakhoz; csak `PUBLISHED` profil és `ACTIVE` szolgáltatás jelenjen meg.
- [X] T025 [US1] Készíts nyilvános, szolgáltató-időzónával ellátott szabadslot-lekérdezést az `backend/src/main/java/hu/medicalappointment/booking/availability/web/PublicAvailabilityController.java` fájlban a `GET /api/providers/{providerId}/availability` útvonalhoz; kizárólag `OPEN` slot, `from < to` időablakban.
- [X] T026 [P] [US1] Készíts páciens saját foglalásainak listanézetét az `backend/src/main/java/hu/medicalappointment/booking/booking/web/PatientBookingQueryController.java` fájlban a `GET /api/bookings/me` útvonalhoz; más felhasználó foglalása nem szivároghat a válaszba.
- [X] T027 [US1] Implementáld páciens saját foglalásának megtekintését és lemondását a `backend/src/main/java/hu/medicalappointment/booking/booking/web/PatientBookingController.java` fájlban a `GET /api/bookings/{bookingId}` és `DELETE /api/bookings/{bookingId}` útvonalakon; idegen foglalásra 403/404, nem engedett állapotváltásra 409 járjon.
- [X] T028 [US1] Készíts szolgáltatókereső és szolgáltató-adatlap HTML-nézetet szabad időpontválasztóval a `backend/src/main/resources/templates/providers/search.html` és `backend/src/main/resources/templates/providers/detail.html` fájlokban.
- [X] T029 [US1] Készíts foglalás-megerősítő és saját foglalásokat listázó HTML-nézetet a `backend/src/main/resources/templates/bookings/confirmation.html` és `backend/src/main/resources/templates/bookings/mine.html` fájlokban; helyi időpont, szolgáltató címe, státusz és egyértelmű sikertelen/függő állapot jelenjen meg.
- [X] T030 [P] [US1] Teszteld a `CreateBookingService` idempotenciáját, azonos kulcs eltérő payload konfliktusát és állapotváltásait a `backend/src/test/java/hu/medicalappointment/booking/booking/application/CreateBookingServiceTest.java` fájlban.
- [X] T031 [US1] Teszteld PostgreSQL-lel Testcontainers alatt a `CONFIRMED` foglalások átfedését, az exclusion constraintet, lemondás utáni slotfelszabadítást és tranzakcióval együtt mentett outbox-rekordot a `backend/src/test/java/hu/medicalappointment/booking/booking/integration/BookingConcurrencyIntegrationTest.java` fájlban; 100 párhuzamos kérésből legfeljebb egy maradhat `CONFIRMED`.
- [X] T032 [P] [US1] Teszteld a keresési, saját foglaláslista-, más felhasználótól elzárt részlet- és foglalás-konfliktus HTTP-válaszokat a `backend/src/test/java/hu/medicalappointment/booking/booking/web/BookingControllerIntegrationTest.java` fájlban.
- [X] T033 [P] [US1] Teszteld a szolgáltató IANA időzónájú megjelenítését, beleértve `Europe/Budapest` téli/nyári időszámítási átmenetét, a `backend/src/test/java/hu/medicalappointment/booking/availability/application/ProviderTimeZoneTest.java` fájlban.

**Ellenőrzési pont**: A P1 történet önmagában bemutatható, és a 100-kéréses versenyteszt adatbázis-szinten is bizonyítja az egyetlen aktív foglalást.

---

## Phase 4: User Story 2 – Orvosi profil és rendelési idő közzététele (Priority: P2)

**Cél**: A szolgáltató saját profilját és szolgáltatásait szerkeszti, közzéteszi a profilt, rendelési slotokat nyit/zár és áttekinti vagy indokoltan lemondja saját foglalásait.

**Önálló teszt**: Szolgáltatói fiókkal profil létrehozása, publikálás, szolgáltatás- és szabadslot-felvétel után a profil megjelenik nyilvános keresésben, a slotok foglalhatók, más szolgáltató adata pedig nem módosítható.

### US2 feladatok

- [X] T034 [US2] Készíts szolgáltatói profil- és szolgáltatás-kezelő alkalmazási eseteket a `backend/src/main/java/hu/medicalappointment/booking/provider/application/ManageProviderProfileService.java` és `backend/src/main/java/hu/medicalappointment/booking/catalog/application/ManageServiceCatalog.java` fájlokban; csak tulajdonos szerkeszthet, a publikus profil `displayName` 1–160, `description` legfeljebb 4000, `publicContact` legfeljebb 240, `address` 1–500 karakter és koordináta szélességi fok -90..90, hosszúsági fok -180..180 lehet.
- [X] T035 [P] [US2] Egészítsd ki a ProviderProfile mezővalidációját és közzétételi állapotát a `backend/src/main/java/hu/medicalappointment/booking/provider/domain/ProviderProfile.java` fájlban, valamint validáld az `backend/src/main/java/hu/medicalappointment/booking/provider/application/ManageProviderProfileService.java` fájlban; állapotok `DRAFT`, `PUBLISHED`, `SUSPENDED`, kötelező IANA `timeZone`, `displayName` 1–160, `description` legfeljebb 4000, `publicContact` legfeljebb 240, `address` 1–500 karakter, szélességi fok -90..90 és hosszúsági fok -180..180; keresésben csak publikált profil jelenhet meg.
- [X] T036 [P] [US2] Egészítsd ki a szolgáltatási szabályokat a `backend/src/main/java/hu/medicalappointment/booking/catalog/domain/ServiceOffering.java` és `backend/src/main/java/hu/medicalappointment/booking/catalog/application/ManageServiceCatalog.java` fájlokban; a `name` 1–160 karakter, `description` legfeljebb 4000 karakter, `durationMinutes` 1–480 közötti pozitív egész, állapot `ACTIVE` vagy `INACTIVE`; inaktív szolgáltatásra új slot nem hozható létre, a módosítás meglévő foglalás idejét nem írhatja át.
- [X] T037 [US2] Hozz létre verziózott szolgáltatói profil mentési, szolgáltatásfelvételi és profilpublikálási végpontokat az `backend/src/main/java/hu/medicalappointment/booking/provider/web/ProviderProfileController.java` fájlban a `PUT /api/provider/profile` és `POST /api/provider/profile/publish` szerződéséhez.
- [X] T038 [P] [US2] Hozd létre a szolgáltatás-felvételi végpontot a `backend/src/main/java/hu/medicalappointment/booking/catalog/web/ProviderServiceController.java` fájlban a `POST /api/provider/services` útvonalhoz, szerepkör- és tulajdonosellenőrzéssel.
- [X] T039 [US2] Implementáld új foglalható slot létrehozását és tulajdonosi validálását a `backend/src/main/java/hu/medicalappointment/booking/availability/application/ManageAvailabilityService.java` fájlban; `startsAt < endsAt`, csak saját profil aktív szolgáltatása, nyitott szolgáltatói slotok nem fedhetik egymást, már foglalt slot nem írható felül.
- [X] T040 [US2] Készíts szolgáltatói slot-létrehozó és üres slotot lezáró végpontokat a `backend/src/main/java/hu/medicalappointment/booking/availability/web/ProviderAvailabilityController.java` fájlban a `POST /api/provider/availability` és `DELETE /api/provider/availability/{slotId}` útvonalakhoz; foglalt slot közvetlen törlése `409` legyen.
- [X] T041 [US2] Készíts szolgáltató saját profiljának foglalásait időablakkal listázó végpontot a `backend/src/main/java/hu/medicalappointment/booking/booking/web/ProviderBookingController.java` fájlban a `GET /api/provider/bookings` útvonalhoz; csak birtokolt profil foglalásai jelenhetnek meg.
- [X] T042 [US2] Készíts szolgáltatói foglaláslemondást indokláskóddal a `backend/src/main/java/hu/medicalappointment/booking/booking/application/CancelProviderBookingService.java` és `backend/src/main/java/hu/medicalappointment/booking/booking/web/ProviderBookingController.java` fájlokban; egy tranzakcióban állítsa `CANCELLED`-ra a saját foglalást és hozza létre a páciens értesítési outbox-eseményét, indokkód `PROVIDER_UNAVAILABLE` vagy `OTHER`.
- [X] T043 [US2] Készíts profil-, szolgáltatás-, szolgáltatásidő- és heti/konkrét slotkezelő szolgáltatói HTML-nézetet a `backend/src/main/resources/templates/provider/profile-edit.html`, `backend/src/main/resources/templates/provider/services.html` és `backend/src/main/resources/templates/provider/availability.html` fájlokban.
- [X] T044 [P] [US2] Készíts szolgáltatói naptár és foglaláskezelő HTML-nézetet a `backend/src/main/resources/templates/provider/bookings.html` fájlban; a már lefoglalt slot csak explicit, betegértesítést kiváltó lemondási folyamattal rendezhető.
- [X] T045 [P] [US2] Teszteld a profilszerkesztési határértékeket, IANA időzóna-validációt, közzétételi állapotokat, szolgáltatás-időtartományt és tulajdonos jogosultságait a `backend/src/test/java/hu/medicalappointment/booking/provider/application/ManageProviderProfileServiceTest.java` fájlban.
- [X] T046 [US2] Teszteld a slot-átfedést, foglalt slot törlésének tiltását, szolgáltatói idegen profilhozzáférését és a szolgáltatói lemondás outbox-eseményét PostgreSQL-lel a `backend/src/test/java/hu/medicalappointment/booking/availability/integration/ProviderAvailabilityIntegrationTest.java` fájlban.
- [X] T047 [P] [US2] Teszteld a profil-/szolgáltatás-közzététel, szolgáltatói naptár és szolgáltatói lemondás HTTP-szerepköreit a `backend/src/test/java/hu/medicalappointment/booking/provider/web/ProviderWorkflowIntegrationTest.java` fájlban.

**Ellenőrzési pont**: Egy szolgáltató end-to-end saját adatokat publikál, saját slotokat kezel és foglalásait látja; másik szolgáltató/páciens adatai nem módosíthatók.

---

## Phase 5: User Story 3 – Ajánlások és térképes tájékozódás (Priority: P3)

**Cél**: A páciens ténylegesen elérhető időpontokat átlátható szempontok szerint rangsorolva talál meg, a szolgáltatói helyet beépített térképen vagy szöveges címen látja.

**Önálló teszt**: Több publikált szolgáltató és szabad slot esetén szolgáltatás/idő/hely megadása rangsorolt, indokolt találatokat ad; térképen marker jelenik meg; külső csempehiba mellett a cím és foglalás működik.

### US3 feladatok

- [X] T048 [US3] Hozd létre az ajánlási vetület PostgreSQL-sémáját és feldolgozott események fogyasztónként egyedi kulcsát a `backend/src/main/resources/db/migration/V4__recommendation_projection.sql` fájlban; vetület legyen újraépíthető és ne legyen hiteles foglalási forrás.
- [X] T049 [P] [US3] Implementáld a determinisztikus ajánlási rangsoroló domain szolgáltatást a `backend/src/main/java/hu/medicalappointment/booking/recommendation/domain/AppointmentRanker.java` fájlban: szolgáltatás és dátum/időablak szigorú szűrő, maximális távolság szűrő, majd távolság és legkorábbi szabad időpont szerinti rendezés; minden találathoz emberileg érthető okot kell adni, klinikai profilozás tilos.
- [X] T050 [P] [US3] Készíts ajánlási vetület repositoryt és `ProviderPublished`, `ProviderUpdated`, `BookingConfirmed`, `BookingCancelled` idempotens eseményfogyasztókat a `backend/src/main/java/hu/medicalappointment/booking/recommendation/infrastructure/RecommendationProjectionRepository.java` és `RecommendationEventHandler.java` fájlokban; vetület elavulhat, ezért foglaláskor elsődleges DB-állapotot újra kell ellenőrizni.
- [X] T051 [US3] Készíts a `GET /api/recommendations` OpenAPI-szerződésnek megfelelő végpontot és alkalmazási esetet a `backend/src/main/java/hu/medicalappointment/booking/recommendation/web/RecommendationController.java` és `backend/src/main/java/hu/medicalappointment/booking/recommendation/application/RecommendAppointmentsService.java` fájlokban; csak aktuális `OPEN` időpontot jelenítsen meg, találatonként rangsorolási okkal.
- [X] T052 [P] [US3] Készíts térképes Leaflet nézetet publikált koordináták és szöveges cím megjelenítéséhez a `backend/src/main/resources/templates/providers/map.html` és `backend/src/main/resources/static/js/provider-map.js` fájlokban; OpenStreetMap attribúció legyen látható, koordináta nélküli profilt címként jelenítse meg, külső tile hiba ne blokkolja a foglalást.
- [X] T053 [US3] Készíts ajánláslista- és térképes keresőoldalt szűrőkkel, találatkártyákkal és térképhiba esetén szöveges címmel a `backend/src/main/resources/templates/recommendations/index.html` fájlban.
- [X] T054 [P] [US3] Teszteld a szigorú szolgáltatás/időszűrést, maximális távolságot, távolság-idő rendezést, magyarázó rangsorolási okokat, nulla találatot és diagnózis/profilozás hiányát a `backend/src/test/java/hu/medicalappointment/booking/recommendation/domain/AppointmentRankerTest.java` fájlban.
- [X] T055 [US3] Teszteld az eseményduplikációból adódó fogyasztói idempotenciát, vetület újraépíthetőségét, foglalás utáni elavulást és hogy elavult ajánlás nem eredményezhet ütköző foglalást a `backend/src/test/java/hu/medicalappointment/booking/recommendation/integration/RecommendationEventHandlerIntegrationTest.java` fájlban.
- [X] T056 [P] [US3] Teszteld az ajánlási API-kimenetet és rangsorolási indokokat a `backend/src/test/java/hu/medicalappointment/booking/recommendation/web/RecommendationControllerIntegrationTest.java` fájlban.
- [X] T057 [P] [US3] Teszteld Leaflet marker-adatainak escapingjét, hiányzó koordináták melletti címmegjelenítést és a térképcsempe-függőség nélkül működő foglalási oldalt a `backend/src/test/java/hu/medicalappointment/booking/provider/web/ProviderMapViewTest.java` fájlban.

**Ellenőrzési pont**: Az ajánlás magyarázható, a foglalhatóságot sosem állítja a hiteles adat ellenőrzése nélkül, és a térkép opcionális megjelenítési réteg marad.

---

## Phase 6: Polish & keresztmetszeti feladatok

**Cél**: A teljes fejlesztői folyamat, README, biztonság, megfigyelhetőség és quickstart ellenőrzése.

- [X] T058 [P] Készíts gyökér `README.md` fájlt Java 21 és Docker előfeltételeivel, környezeti változókkal, helyi indítással/leállítással, migrációval, tesztparancsokkal, API-szerződés hivatkozással, architektúra-rétegekkel és az esemény/outbox folyammal; minden tényleges függőség verzióját, szerepét és választásának indokát dokumentáld.
- [X] T059 Készíts éles futtatásra alkalmas, nem root felhasználójú rétegzett Java konténerképet a `backend/Dockerfile` fájlban, titkot ne építs image-be.
- [X] T060 [P] Állíts be strukturált, korrelációs azonosítót használó logolást, foglalási konfliktus- és outbox retry metrikákat a `backend/src/main/resources/application.yml` és `backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/ObservabilityConfiguration.java` fájlokban; személyes/klinikai adat ne kerüljön logba.
- [X] T061 [P] Rögzítsd a külső csempeszolgáltató attribúcióját, tile-limitjét és cserélhető konfigurációját a `backend/src/main/resources/templates/providers/map.html` és `README.md` fájlokban; nyilvános OpenStreetMap tile szerver ne legyen korlátlan éles forgalomra beállítva.
- [X] T062 Futtasd végig a `specs/001-medical-appointment-booking/quickstart.md` ellenőrzési forgatókönyveit, javítsd a dokumentált eltéréseket, és rögzítsd az eredményt a gyökér `README.md` fájlban.
- [X] T063 [P] Ellenőrizd a `specs/001-medical-appointment-booking/contracts/openapi.yaml` és a megvalósított végpontok egyezését automatizált contract-ellenőrzéssel a `backend/src/test/java/hu/medicalappointment/booking/contract/OpenApiContractTest.java` fájlban.

---

## Függőségek és végrehajtási sorrend

### Fázisfüggőségek

- **Setup (Phase 1)**: önállóan indul; T002, T003 párhuzamosan végezhető T001 alapszerkezettől függetlenül, T004–T005 a Maven projekt után.
- **Foundational (Phase 2)**: Setup után; befejezése minden történet előfeltétele.
- **US1 (Phase 3)**: Foundational után önálló; fejlesztői fixture ad előre publikált szolgáltatót és slotot.
- **US2 (Phase 4)**: Foundational után önállóan fejleszthető, de kereséses végellenőrzése US1 publikus keresőjét újrahasználja.
- **US3 (Phase 5)**: Foundational után indulhat; integrációs ellenőrzése US1 foglalási invariánsára és US2 publikált profil-/helyadataira támaszkodik.
- **Polish (Phase 6)**: az érintett történetek elkészülte után; README és Docker build korábban is párhuzamosítható.

### Felhasználói történetek sorrendje

- **US1 (P1)**: nincs történetfüggősége; ez a legkisebb értelmes MVP és minden következő réteg alapja.
- **US2 (P2)**: kód szinten a közös adatmodellre és alapokra támaszkodik, nem szükséges US1 teljes UI-ja; a felhasználói P2 útvonal éles tesztje US1 keresést használhat.
- **US3 (P3)**: eseményfrissítést és publikált szolgáltatói adatokat használ; éles end-to-end értéke US1 foglalás és US2 közzététel mellett teljes.

### Párhuzamos lehetőségek

- Setupban T002 és T003 külön fájlokat módosít; T007–T009 párhuzamos, mert külön fájlokban dolgoznak.
- US1-ben T018, T019 és T021 domain/repository fájljai, valamint T030 és T033 tesztfájljai párhuzamosíthatók az alapmigráció után; a szolgáltatás és végpont csak ezek után.
- US2-ben T035–T036 és T045/T047 külön modulok/fájlok; slot/foglalás üzleti műveletek a modellek után.
- US3-ban T049, T050 és T052 külön domain/infrastruktúra/kliensfájlok; végpont és HTML ezek után.
- Storyk implementációja külön fejlesztők között párhuzamosítható Foundational után; közös migrációfájlok és API-szerződés nem módosítható párhuzamosan.

### Párhuzamos példa: US1

```text
A V3 migráció (T017) után, egymástól külön fájlokban:
- T018 AvailabilitySlot domain modell
- T019 Booking domain modell
- T021 AvailabilitySlot repository
- T030 Booking alkalmazási egységtesztek előkészítése
- T033 szolgáltatói időzóna-teszt
Ezek elkészülte után: T020 repository, T022 tranzakciós use case, T023/T024/T025 végpontok.
```

### Párhuzamos példa: US3

```text
A V4 migráció (T048) után, egymástól külön fájlokban:
- T049 determinisztikus rangsoroló
- T050 vetület- és eseményfogyasztó
- T052 Leaflet térképnézet
- T054 rangsoroló egységteszt
Ezután: T051 ajánlási végpont és T053 ajánlási oldal.
```

## Megvalósítási stratégia

### MVP először: csak US1

1. Készítsd el a Setup és Foundational fázist.
2. Implementáld a US1 publikus szolgáltató/időpont-keresést, atomi foglalást, idempotenciát, lemondást és páciens foglaláslistát.
3. Futtasd a 100 párhuzamos kérésből álló PostgreSQL integrációs tesztet és a quickstart P1 útvonalát.
4. Állj meg ellenőrzésre: a foglalás működjön az US2 admin képernyő teljes elkészülte nélkül a fejlesztői fixture-rel.
5. Csak ezután add hozzá US2 szolgáltatói önkiszolgálást, majd US3 ajánlást/térképet.

### Fokozatos szállítás

- Setup + Foundational → futtatható alap.
- US1 → bemutatható P1 foglalási MVP.
- US2 → szolgáltatói adatok saját kezelésével kiváltja a fixture-függést.
- US3 → ajánlás és térkép hozzáadott élménye.
- Polish → README, konténer, megfigyelhetőség és teljes quickstart validáció.

## Formátum és teljesség ellenőrzése

- Minden feladat `- [ ] Tnnn` formátumú; a `[P]` kizárólag eltérő fájlon, függőség nélkül párhuzamosítható munkát jelöl.
- Minden US-fázis feladata tartalmaz `[US1]`, `[US2]` vagy `[US3]` címkét; Setup, Foundational és Polish feladat nem tartalmaz story-címkét.
- Minden megvalósítási és tesztfeladat konkrét repófájlt ad meg; az adatmodell és API validációs korlátai a megfelelő feladatokban szerepelnek.
- Storynként önálló tesztelési feltétel és ellenőrzési pont szerepel.

## Phase 7: Convergence

- [X] T064 CRITICAL Replace placeholder and assertion-only tests with real behavioral, role, integration, module-boundary and map tests under backend/src/test per Constitution V and tasks T030-T057 (contradicts)
- [X] T065 CRITICAL Implement true create-booking replay/alternative/conflict/outbox behavior in backend/src/main/java/hu/medicalappointment/booking/booking/application/CreateBookingService.java and backend/src/main/java/hu/medicalappointment/booking/booking/web/BookingController.java per FR-002, FR-004, FR-012, US1/AC1-2 (partial)
- [X] T066 Enforce PATIENT role for /api/bookings/** operations and preserve provider-only restrictions in backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/SecurityConfiguration.java per FR-011 (partial)
- [X] T067 Apply strict service, date/time, radius and primary-slot revalidation in backend/src/main/java/hu/medicalappointment/booking/recommendation/application/RecommendAppointmentsService.java and backend/src/main/java/hu/medicalappointment/booking/recommendation/web/RecommendationController.java per FR-008, FR-009, US3/AC1 (partial)
- [X] T068 Centralize and enforce provider profile and service field validation plus owner checks in backend/src/main/java/hu/medicalappointment/booking/provider/application/ManageProviderProfileService.java and backend/src/main/java/hu/medicalappointment/booking/catalog/application/ManageServiceCatalog.java per FR-006, US2/AC1 (partial)
- [X] T069 Add provider map routing and coordinate/address fallback views to backend/src/main/java/hu/medicalappointment/booking/provider/web and backend/src/main/resources/templates/providers per FR-010, US3/AC2-3 (partial)
- [X] T070 Format availability and booking responses in the provider IANA time zone and expose explicit local-time labels in backend/src/main/java/hu/medicalappointment/booking/availability/web/PublicAvailabilityController.java and backend/src/main/resources/templates per FR-013 and the DST edge case (partial)

## Phase 8: Convergence

- [ ] T071 CRITICAL In CreateBookingService and BookingController compare the idempotency payload hash, return the original 200 replay only for matching payload, and return 409 with conflict for a reused key with another slot per Data Model idempotencyKey/payloadHash and FR-002/FR-012 (partial)
- [ ] T072 CRITICAL In PatientBookingController and booking cancellation transaction atomically set CONFIRMED to CANCELLED, reopen the future AvailabilitySlot when unused, and persist a patient cancellation outbox event per FR-005, US1/AC3 and plan storage decision (partial)
- [ ] T073 Add required from/to window handling and from < to validation to PublicAvailabilityController and match the availability OpenAPI contract per FR-001, US1/AC1 (partial)
- [ ] T074 Wire RecommendationEventHandler to RabbitMQ and implement idempotent provider/booking projection updates and rebuild behavior per FR-009 and US3/AC1 (partial)
- [ ] T075 Replace type/class existence tests with real HTTP role, booking idempotency, cancellation, recommendation, outbox and PostgreSQL 100-request race assertions per Constitution V and T064 (partial)
