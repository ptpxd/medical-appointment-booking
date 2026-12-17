# Research: spec 012

## R1 – Vetület használata vagy törlése
- **Decision**: használat olvasómodellként, élő végső ellenőrzéssel.
- **Rationale**: a szakdolgozati terv javaslata (eseményvezérelt CQRS-szerű olvasómodell); a jelöltválasztás egyetlen indexelt lekérdezés a kategória összes szolgáltatására (eddig szolgáltatásonként több lekérdezés); az élő ellenőrzés miatt soha nem ad hamis találatot.
- **Alternatives**: törlés (egyszerűbb, de a dolgozat eseményvezérelt része gyengül); csak a vetületre hagyatkozás (hamis találatot adhatna lemaradás esetén – elvetve).

## R2 – A vetület frissítésének forrásai
- **Decision**: alkalmazásesemény AFTER_COMMIT (szolgáltatói műveletek) + RabbitMQ foglalási események (idempotens) + 30 s-os teljes újraépítés.
- **Rationale**: a szolgáltató által létrehozott időpont azonnal ajánlható; a foglalás lejárta/lemondása miatt felszabaduló időpont legkésőbb 30 s múlva; az újraépítés minden kimaradt eseményt pótol.
- **Alternatives**: minden időpont-állapotváltásnál outbox-esemény (sok érintett hely, könnyű kihagyni egyet); csak újraépítés (új időpont 30 s-ig hiányozna).

## R3 – Az olvasatlan sorok (H1)
- **Decision**: a sorok és kötéseik a fogyasztó kapcsolójához kötve; a foglalásiesemény-fogyasztó alapból bekapcsolva.
- **Rationale**: az outbox „mandatory” kézbesítést használ, ezért legalább egy kötött sor kell; a gyűjtősor csak akkor létezik, ha van fogyasztója. A sor argumentumai nem változnak, így a meglévő RabbitMQ-telepítésben nincs PRECONDITION_FAILED.
- **Alternatives**: TTL/max-length a meglévő soron (argumentumváltozás miatt a meglévő sor újradeklarálása hibát adna); alternate-exchange (ugyanez a probléma).

## R4 – Rangsor
- **Decision**: a szabály marad (távolság ↑, kezdés ↑), holtversenyben időpont-azonosító ↑.
- **Rationale**: a mobil-szerződés (spec 010) erre épül; súlyozott pontszám termékdöntés.
- Referenciaértékek a tesztekhez (haversine, R = 6371 km): Budapest (47.4979, 19.0402) – Debrecen (47.5316, 21.6273) ≈ 194,3 km; Budapest – Szeged (46.2530, 20.1414) ≈ 161,8 km.

## R5 – AFTER_COMMIT figyelő tranzakciója
- **Decision**: `@TransactionalEventListener(phase = AFTER_COMMIT)` + `@Transactional(propagation = REQUIRES_NEW)`, a hiba elkapva és naplózva.
- **Rationale**: AFTER_COMMIT fázisban az eredeti tranzakció már lezárult; új tranzakció kell az íráshoz. A kivétel nem juthat vissza a már sikeres szolgáltatói művelethez.

## R6 – Tesztek konfigurációja
- **Decision**: `src/test/resources/config/application.yml` (a Spring a `classpath:/config/` alatti fájlt a gyökérbeli `application.yml` után, nagyobb elsőbbséggel tölti be).
- **Rationale**: egy helyen kapcsolja ki a RabbitMQ-fogyasztót és az ütemezett újraépítést minden tesztben; a profil-specifikus (`dev`) tesztek saját tulajdonságot kapnak.
