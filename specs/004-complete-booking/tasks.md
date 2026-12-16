# Tasks: Megbízható és teljes időpontfoglalás

**Input**: [spec.md](spec.md), [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/flows.md](contracts/flows.md)

**Tests**: A specifikáció viselkedésalapú és integrációs ellenőrzést követel. Az új regressziós tesztek a javítás nélkül bukjanak; kihagyott integrációs teszt nem jelent teljesítést.

## Phase 1: Setup

- [X] T001 Ellenőrizd a Java 21-et, a Docker elérhetőségét és a meglévő Maven-alapállapotot; rögzítsd a parancsokat és korlátokat a `specs/004-complete-booking/quickstart.md` fájlban.

## Phase 2: Foundational

- [X] T002 Készíts adatmegőrző migrációt a `backend/src/main/resources/db/migration/V6__booking_lifecycle.sql` fájlban: egy slothoz legfeljebb egy `CONFIRMED` foglalás, a történeti foglalások megmaradnak; az átfedő `OPEN`/`BOOKED` slotokat védő korlát a meglévő adatütközéseket láthatóan utasítsa el.
- [X] T003 Egészítsd ki a slotok tranzakciós zárolását és esedékes outbox-lekérdezését a `backend/src/main/java/hu/medicalappointment/booking/availability/infrastructure/AvailabilitySlotJpaRepository.java` és `backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/OutboxEventRepository.java` fájlokban.

## Phase 3: US1 - Biztonságos belépés és időpontfoglalás (P1, MVP)

**Cél**: tartós szerepkörös hozzáférés, biztonságos foglalás és kérelemismétlés.
**Független teszt**: jogosult felhasználó foglal, jogosulatlan nem; 100 párhuzamos kérésből legfeljebb egy aktív foglalás; azonos/eltérő tartalmú ismétlés helyes választ kap.

- [X] T004 [P] [US1] Írj bukó idempotencia-, publikáltsági, lejárt slot és 100 párhuzamos kéréses teszteket a `backend/src/test/java/hu/medicalappointment/booking/booking/application/CreateBookingServiceTest.java` és `backend/src/test/java/hu/medicalappointment/booking/booking/integration/BookingConcurrencyIntegrationTest.java` fájlokban.
- [X] T005 [P] [US1] Írj bukó éles hitelesítési, inaktív fiókos, páciensregisztrációs, jelszó-visszaállítási és szolgáltatói jóváhagyási teszteket a `backend/src/test/java/hu/medicalappointment/booking/identity/infrastructure/ProductionSecurityIntegrationTest.java` fájlban.
- [X] T006 [US1] Valósítsd meg a slotzáras foglalást, payloadlenyomat-ellenőrzést, szolgáltató- és szolgáltatásállapot-ellenőrzést a `backend/src/main/java/hu/medicalappointment/booking/booking/application/CreateBookingService.java` fájlban.
- [X] T007 [US1] Egységesítsd a 200/201/409 választ és alternatívákat a `backend/src/main/java/hu/medicalappointment/booking/booking/web/BookingController.java`, `backend/src/main/java/hu/medicalappointment/booking/booking/web/PatientBookingViewController.java` és `backend/src/main/java/hu/medicalappointment/booking/common/web/ApiExceptionHandler.java` fájlokban.
- [X] T008 [US1] Készíts biztonságos, adatbázisos aktív fiókos hitelesítést a `backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/SecurityConfiguration.java`, `backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/UserJpaRepository.java` és `backend/src/main/java/hu/medicalappointment/booking/identity/domain/User.java` fájlokban a dev profil megőrzésével.
- [X] T009 [US1] Valósítsd meg a páciensregisztrációt, normalizált egyedi e-mailt, BCrypt jelszót és lejáró, egyszer használatos jelszó-visszaállítást a `backend/src/main/java/hu/medicalappointment/booking/identity/` és `backend/src/main/resources/db/migration/V7__identity_lifecycle.sql` fájlokban.
- [X] T010 [US1] Valósítsd meg a szolgáltatói jóváhagyási kérelmet és kezelői jóváhagyást a `backend/src/main/java/hu/medicalappointment/booking/identity/` és `backend/src/main/resources/templates/identity/` fájlokban úgy, hogy regisztráció önmagában ne adjon szolgáltatói szerepet.
- [X] T011 [US1] Kapcsold össze a regisztrációt, belépést és jelszó-visszaállítást a `backend/src/main/resources/templates/identity/` és `backend/src/main/java/hu/medicalappointment/booking/identity/web/` fájlokban fióklétezést nem felfedő válaszokkal.

## Phase 4: US2 - Lemondás és újrafoglalás (P1)

**Cél**: megőrzött történet, tranzakciós lemondás és ténylegesen újrafoglalható jövőbeli slot.
**Független teszt**: foglalás, mindkét jogosult fél lemondása, újrafoglalás, jogosulatlan és ismételt lemondás ellenőrzése.

- [X] T012 [P] [US2] Írj bukó páciens-/szolgáltatói lemondás, újrafoglalás, tulajdonosi tiltás és esemény JSON integrációs teszteket a `backend/src/test/java/hu/medicalappointment/booking/booking/integration/BookingCancellationIntegrationTest.java` fájlban.
- [X] T013 [US2] Vezess be közös zárolt, tranzakciós lemondást és lemondási időbélyeget a `backend/src/main/java/hu/medicalappointment/booking/booking/application/CancelProviderBookingService.java` és `backend/src/main/java/hu/medicalappointment/booking/booking/domain/Booking.java` fájlokban; csak érvényes jövőbeli slot nyitható újra.
- [X] T014 [US2] Kösd a páciens- és szolgáltatói végpontokat a közös lemondáshoz és érvényes JSON-eseményhez a `backend/src/main/java/hu/medicalappointment/booking/booking/web/PatientBookingController.java` és `backend/src/main/java/hu/medicalappointment/booking/booking/web/ProviderBookingController.java` fájlokban.
- [X] T015 [US2] Adj CSRF-védett pácienslemondó műveletet és visszajelzést a `backend/src/main/java/hu/medicalappointment/booking/booking/web/PatientBookingViewController.java` és `backend/src/main/resources/templates/bookings/mine.html` fájlokban.
- [X] T016 [US2] Jelenítsd meg a páciens- és szolgáltatói foglalásokat a szolgáltató időzónájában a `backend/src/main/resources/templates/bookings/confirmation.html`, `backend/src/main/resources/templates/bookings/mine.html` és `backend/src/main/resources/templates/provider/bookings.html` fájlokban.

## Phase 5: US3 - Valós keresés, ajánlás és térkép (P1)

**Cél**: pontos profil–slot megfeleltetés, preferenciák és biztonságos térkép.
**Független teszt**: két profil eltérő slotjaival és címben szereplő HTML-lel nem keverednek az adatok és nem fut kód.

- [X] T017 [P] [US3] Írj bukó többprofilos, inaktív profil/szolgáltatás, határérték és múltbeli slot teszteket a `backend/src/test/java/hu/medicalappointment/booking/recommendation/integration/RecommendAppointmentsIntegrationTest.java` fájlban.
- [X] T018 [P] [US3] Írj térképes felugróablak-biztonsági és külső térképhibás regressziós tesztet a `backend/src/test/java/hu/medicalappointment/booking/provider/web/ProviderMapViewTest.java` és `backend/src/main/resources/static/js/provider-map.js` kapcsolatához.
- [X] T019 [US3] Javítsd a profil–szolgáltatás–slot kapcsolatot és a célzott lekérdezéseket a `backend/src/main/java/hu/medicalappointment/booking/recommendation/application/RecommendAppointmentsService.java` és `backend/src/main/java/hu/medicalappointment/booking/availability/infrastructure/AvailabilitySlotJpaRepository.java` fájlokban.
- [X] T020 [US3] Adj közös ellátási kategóriát és megőrző migrációt a `backend/src/main/resources/db/migration/V8__service_category.sql` és `backend/src/main/java/hu/medicalappointment/booking/catalog/` fájlokban, a bizonytalan régi egyezések automatikus összevonása nélkül.
- [X] T021 [US3] Támogasd és validáld az ellátás-, hely-, sugár- és időablak-preferenciákat a `backend/src/main/java/hu/medicalappointment/booking/recommendation/web/RecommendationViewController.java` és `backend/src/main/resources/templates/recommendations/index.html` fájlokban.
- [X] T022 [US3] Használj szöveges DOM-csomópontot és látható térképhibát a `backend/src/main/resources/static/js/provider-map.js` és `backend/src/main/resources/templates/providers/map.html` fájlokban.
- [X] T023 [US3] Egyeztesd a keresési/availability paramétereket, válaszalakokat és státuszokat a `backend/src/main/java/hu/medicalappointment/booking/provider/web/PublicProviderController.java`, `backend/src/main/java/hu/medicalappointment/booking/availability/web/PublicAvailabilityController.java` és `specs/001-medical-appointment-booking/contracts/openapi.yaml` fájlokban.

## Phase 6: US4 - Szolgáltatói működés és értesítés (P2)

**Cél**: teljes szolgáltatói életciklus és megbízhatóan követhető eseményfeldolgozás.
**Független teszt**: szolgáltató adatait kezeli, átfedő slotot nem hozhat létre, átmeneti kézbesítési hiba után az esemény újrapróbálható.

- [X] T024 [P] [US4] Írj bukó slotátfedés-, időtartam-, múltbeli és DST-rés/átfedés teszteket a `backend/src/test/java/hu/medicalappointment/booking/availability/integration/ProviderAvailabilityIntegrationTest.java` és `backend/src/test/java/hu/medicalappointment/booking/availability/application/ProviderTimeZoneTest.java` fájlokban.
- [X] T025 [P] [US4] Írj outbox-megerősítés-, routinghiba-, retry-, duplikáció- és értesítési teszteket a `backend/src/test/java/hu/medicalappointment/booking/notification/integration/NotificationDeliveryIntegrationTest.java` fájlban.
- [X] T026 [US4] Érvényesítsd a jövőbeli időt, a szolgáltatás időtartamát és minden érintett szolgáltatás nyitott/foglalt slotjainak átfedés-tilalmát a `backend/src/main/java/hu/medicalappointment/booking/availability/application/ManageAvailabilityService.java` fájlban.
- [X] T027 [US4] Utasítsd el az egyértelműtlen vagy nem létező helyi időt a `backend/src/main/java/hu/medicalappointment/booking/provider/web/ProviderPortalViewController.java` fájlban.
- [X] T028 [US4] Készíts szolgáltatásmódosítási/inaktiválási, profil-visszavonási és időpontmódosítási műveleteket a `backend/src/main/java/hu/medicalappointment/booking/catalog/`, `backend/src/main/java/hu/medicalappointment/booking/provider/` és `backend/src/main/resources/templates/provider/` fájlokban, aktív foglalások megőrzésével.
- [X] T029 [US4] Készíts tartós értesítési állapotot és konfigurálható e-mail-kézbesítést a `backend/src/main/java/hu/medicalappointment/booking/notification/`, `backend/src/main/resources/db/migration/V9__notification.sql` és szükség esetén `backend/pom.xml` fájlokban.
- [X] T030 [US4] Valósíts meg pozitív broker-megerősítéshez kötött publikálást, esedékességet, backoffot és többpéldányos eseményfoglalást a `backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/OutboxPublisher.java` és `backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/AmqpConfiguration.java` fájlokban.
- [X] T031 [US4] Kösd be a deduplikált értesítési és ajánlási fogyasztást, vetületfrissítést és újraépítést a `backend/src/main/java/hu/medicalappointment/booking/notification/` és `backend/src/main/java/hu/medicalappointment/booking/recommendation/infrastructure/RecommendationEventHandler.java` fájlokban.

## Phase 7: US5 - Ellenőrizhető és üzemeltethető rendszer (P2)

**Cél**: mérhető működés, perzisztencia, visszaállíthatóság és szerződésteljesítés.
**Független teszt**: hiba látható, tesztmentésből visszaállított adatok ellenőrizhetők, kontraktus és jogosultsági tesztek sikeresek.

- [X] T032 [P] [US5] Cseréld a típuslétezést vizsgáló ál-integrációkat valódi HTTP, szerepkör- és OpenAPI-szerződés tesztekre a `backend/src/test/java/hu/medicalappointment/booking/contract/OpenApiContractTest.java` és `backend/src/test/java/hu/medicalappointment/booking/booking/web/BookingControllerIntegrationTest.java` fájlokban.
- [X] T033 [US5] Vezesd be a konfliktus-, retry- és backlogmetrikák valódi frissítését, védett eléréssel a `backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/ObservabilityConfiguration.java` és `backend/src/main/resources/application.yml` fájlokban.
- [X] T034 [US5] Készíts perzisztens, nem éles alapértelmezésű szolgáltatási tárolókat a `compose.yaml` fájlban, és dokumentáld az alkalmazás telepítését és titkait a `README.md` fájlban.
- [X] T035 [US5] Készíts mentési, visszaállítási, migrációs és incidenskezelési útmutatót, majd végezz visszaállítási próbát a `README.md` és `specs/004-complete-booking/quickstart.md` fájlok alapján.
- [X] T036 [US5] Készíts Java 21 buildet és releváns teszteket futtató CI-t a `.github/workflows/ci.yml` fájlban.
- [X] T037 [US5] Dokumentáld a hozzáférési, adatmegőrzési, törlési és külső jogi/biztonsági jóváhagyási előfeltételeket a `README.md` fájlban, megfelelőséget nem állítva szakértői bizonyíték nélkül.

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T038 Frissítsd a tényleges konfigurációt, architektúrát, könyvtárakat és felhasználói folyamatokat a `README.md` fájlban.
- [X] T039 Futtasd a teljes Maven-tesztcsomagot és a PostgreSQL/RabbitMQ integrációkat a `backend/mvnw.cmd` és `specs/004-complete-booking/quickstart.md` alapján; a hiányzó előfeltételeket külön rögzítsd.
- [ ] T040 Ellenőrizd a 360/768/1280 px, billentyűzetes és end-to-end forgatókönyveket, az SC-006–SC-009 mérési célokat és a mentés visszaállítását a `specs/004-complete-booking/quickstart.md` alapján.
- [X] T041 Vezesd át a valódi API-alakokat és hibákat a `specs/001-medical-appointment-booking/contracts/openapi.yaml` fájlba, majd futtasd a szerződésteszteket.

## Dependencies & Execution Order

- T001 → T002–T003 → US1 alapfoglalás; T004/T005 előbb készül és bukik, mint a kapcsolódó implementáció.
- US2 T002, T003, T006 után; US3 T003 és a hiteles foglalhatósági szabályok után; US4 slot- és eseménykezelése T002–T003 után.
- A jelszó-visszaállítás és a foglalási értesítések teljes végponti működése a T029–T031 kézbesítési infrastruktúrától függ. US5 a kapcsolódó implementációra és valódi infrastruktúrára épül.
- T038–T041 az érintett történetek lezárása után. A külső e-mail-szolgáltató, adatvédelmi/jogi és biztonsági jóváhagyások, valamint Docker hiánya külön blokkolóként kezelendő.

## Parallel Opportunities

- T004 és T005 eltérő tesztfájlokban párhuzamosan készíthető.
- T017 és T018, illetve T024 és T025 független tesztfeladatok.
- T032 a többi US5-implementációval párhuzamosan tervezhető; közös fájlok esetén soros végrehajtás szükséges.

## Implementation Strategy

Először a biztonságos hozzáférés és a foglalási invariánsok adják az MVP-t (US1); utána US2–US3, majd US4–US5. A teljes megvalósítást csak a felhasználói folyamatok, integrációs kapuk, külső jóváhagyások és mérési célok igazolt teljesítése után szabad késznek nevezni.

## Phase 9: Convergence

- [X] T042 CRITICAL Tedd biztonságossá a `backend/src/main/resources/static/js/provider-map.js` felugróablakának felhasználói címét és ellenőrizd böngészőben a T018/T022 részeként, Constitution V és FR-004 szerint (contradicts).
- [X] T043 CRITICAL Javítsd a `backend/src/main/java/hu/medicalappointment/booking/booking/web/PatientBookingController.java` lemondási állapotkezelését és a `backend/src/main/resources/db/migration/V3__availability_and_booking.sql` történeti újrafoglalási korlátját adatmegőrző migrációval a T012–T015 részeként, Constitution hibák láthatósága és FR-008–010 szerint (contradicts).
- [X] T044 CRITICAL Készíts tartós, inaktív fiókot tiltó hitelesítést, páciensregisztrációt, jelszó-visszaállítást és kezelői szolgáltatói jóváhagyást a `backend/src/main/java/hu/medicalappointment/booking/identity/` területen a T005/T008–T011 részeként, FR-001–003 szerint (missing).
- [X] T045 CRITICAL Ellenőrizd és utasítsd el az eltérő payloadú idempotens ismétlést a `backend/src/main/java/hu/medicalappointment/booking/booking/application/CreateBookingService.java` és `backend/src/main/java/hu/medicalappointment/booking/booking/web/BookingController.java` fájlban a T004/T006/T007 részeként, FR-006 és US1/AC2 szerint (partial).
- [X] T046 CRITICAL Csak a megfelelő szolgáltatóhoz és szolgáltatáshoz tartozó slotot ajánld a `backend/src/main/java/hu/medicalappointment/booking/recommendation/application/RecommendAppointmentsService.java` fájlban a T017/T019 részeként, FR-014 és US3/AC1 szerint (contradicts).
- [X] T047 Valósíts meg valódi PostgreSQL-alapú, 100 alkalmazáskéréses versenytesztet és következetes konfliktusválaszt a `backend/src/test/java/hu/medicalappointment/booking/booking/integration/BookingConcurrencyIntegrationTest.java` fájlban a T004/T006/T007 részeként, FR-005 és SC-001 szerint (partial).
- [X] T048 Egységesítsd a jövőbeli, aktív, közzétett és nem átfedő foglalhatósági szabályokat a `backend/src/main/java/hu/medicalappointment/booking/availability/application/ManageAvailabilityService.java` és `backend/src/main/java/hu/medicalappointment/booking/booking/application/CreateBookingService.java` fájlban a T002/T006/T026 részeként, FR-007/FR-012 szerint (partial).
- [X] T049 Jelenítsd meg minden érintett foglalás helyi időzónáját és kezeld az időátállítási kétértelműséget a `backend/src/main/resources/templates/bookings/` és `backend/src/main/java/hu/medicalappointment/booking/provider/web/ProviderPortalViewController.java` területen a T016/T024/T027 részeként, FR-013 és US4/AC3 szerint (partial).
- [X] T050 Egészítsd ki a profil, szolgáltatás és időpont módosítását/visszavonását a `backend/src/main/java/hu/medicalappointment/booking/provider/` és `backend/src/main/java/hu/medicalappointment/booking/catalog/` területen a T028 részeként, FR-011 szerint (partial).
- [X] T051 Add hozzá a közös ellátáskategóriát és a hely-, sugár- és időbeli preferenciákat a `backend/src/main/java/hu/medicalappointment/booking/catalog/` és `backend/src/main/resources/templates/recommendations/index.html` területen a T020/T021 részeként, FR-015–016 szerint (missing).
- [X] T052 Készíts ténylegesen bekötött, tartós és újrapróbálható értesítési fogyasztót a `backend/src/main/java/hu/medicalappointment/booking/notification/` területen a T025/T029/T031 részeként, FR-018 és US4/AC2 szerint (missing).
- [X] T053 Egészítsd ki a `backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/OutboxPublisher.java` megerősítését, esedékes retry-ját és a `backend/src/main/java/hu/medicalappointment/booking/recommendation/infrastructure/RecommendationEventHandler.java` fogyasztói bekötését a T030/T031 részeként, FR-019 és plan eseménykezelési döntése szerint (partial).
- [X] T054 Egyeztesd a keresési, időablak-, jogosultsági és hibaszerződéseket a `backend/src/main/java/hu/medicalappointment/booking/availability/web/PublicAvailabilityController.java` és `specs/001-medical-appointment-booking/contracts/openapi.yaml` fájlban a T023/T032/T041 részeként, FR-020 szerint (partial).
- [X] T055 Kösd be és védd a `backend/src/main/java/hu/medicalappointment/booking/common/infrastructure/ObservabilityConfiguration.java` metrikáit a T033 részeként, FR-022 szerint (partial).
- [X] T056 Biztosíts perzisztens tárolást és dokumentált, igazolt helyreállítást a `compose.yaml` és `README.md` fájlokhoz kapcsolódva a T034/T035 részeként, FR-023 és SC-009 szerint (missing).
- [ ] T057 Egészítsd ki a `backend/src/test/java/` viselkedésalapú és integrációs tesztjeit, és rögzítsd a mért böngészős, teljesítmény- és helyreállítási eredményeket a `specs/004-complete-booking/quickstart.md` fájlban a T032/T039/T040 részeként, Constitution V, FR-021/FR-025 és SC-001–009 szerint (partial).
- [ ] T058 Rögzítsd az adatmegőrzési, hozzáférési, törlési és incidenskezelési eljárásokat és a tényleges külső jóváhagyási kapukat a `README.md` fájlban a T037 részeként, FR-024 szerint (missing).

## Phase 10: Convergence

- [X] T059 Valósíts meg és ellenőrizz éles környezetben alkalmazható, megkerülést és fiókfelfedést elkerülő belépési, regisztrációs és jelszó-visszaállítási visszaélésvédelmet és sebességkorlátozást FR-003 és plan: biztonságos hozzáférés szerint (partial).
- [ ] T060 Dolgozd ki és próbáld ki az üzemeltető konkrét megőrzési, törlési vagy anonimizálási, mentéskezelési és visszaállítás utáni törlésérvényesítési eljárását, majd szerezz független adatvédelmi és biztonsági jóváhagyást FR-024 szerint (partial).
- [ ] T061 A kiválasztott külső SMTP-szolgáltatóval, engedélyezett tesztcímeken ellenőrizd a foglalási, lemondási és jelszó-visszaállítási kézbesítést, valamint a hiba és helyreállítás kezelését FR-018 és plan: külső kézbesítési kapu szerint (partial).
- [X] T062 Ellenőrizd a szolgáltatói és fiókkezelési felhasználói folyamatokat is billentyűzettel és 360/768/1280 px-en, és javítsd a feltárt akadályokat FR-021 és FR-025 szerint (partial).
- [ ] T063 Végeztesd el és dokumentáld a független résztvevős, segítség nélküli foglalási használhatósági próbát, a háromperces és 90%-os küszöb mérésével a T040 és plan: felhasználói elfogadási kapu szerint (partial).

## Phase 11: Convergence

- [ ] T064 Véglegesítsd és próbáld ki az üzemeltetőre szabott megőrzési, törlési vagy anonimizálási és visszaállítás utáni törlésérvényesítési eljárást, majd dokumentáld a független adatvédelmi és biztonsági jóváhagyást a T058/T060 részeként, FR-024 szerint (partial).
- [ ] T065 Ellenőrizd a kiválasztott külső SMTP-szolgáltatóval engedélyezett címeken a foglalási, lemondási és jelszó-visszaállítási levelek kézbesítését, a hibát és helyreállítást a T061 részeként, FR-018 és plan: külső kézbesítési kapu szerint (partial).
- [X] T066 Egészítsd ki a 360/768/1280 px-es billentyűzetes böngészőpróbát időpont létrehozásával és módosításával, szolgáltatói lemondással és a jelszó-visszaállítás befejezésével; javítsd a feltárt akadályokat a T057/T062 részeként, FR-021 és FR-025 szerint (partial).
- [ ] T067 Végeztesd el a független résztvevős, segítség nélküli foglalási próbát, és dokumentáld a háromperces és 90%-os küszöb tényleges mérését a T040/T063 részeként, SC-007 szerint (partial).

## Phase 12: Convergence

- [ ] T068 Az üzemeltetővel véglegesítsd és próbáld ki az adatmegőrzési és törlési eljárást, beleértve a visszaállítás utáni törlésérvényesítést, és szerezz független adatvédelmi és biztonsági jóváhagyást a T060/T064 részeként, FR-024 szerint (partial).
- [ ] T069 Hajtsd végre a kiválasztott külső SMTP-szolgáltatóval és engedélyezett címekkel a kézbesítési, hiba- és helyreállítási próbát a T061/T065 részeként, FR-018 és plan: külső kézbesítési kapu szerint (partial).
- [ ] T070 Mérd és dokumentáld független résztvevőkkel a segítség nélküli foglalás háromperces és 90%-os követelményét a T040/T063/T067 részeként, SC-007 szerint (partial).
