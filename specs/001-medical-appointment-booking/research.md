# Research: Orvosi időpontfoglaló rendszer

## Döntések és indoklás

### Java és Spring
- **Döntés**: Java 21 LTS és az implementációkor támogatott, Java 21-kompatibilis Spring Boot stabil kiadás; a patch verzió Mavenben rögzítendő.
- **Indoklás**: A Java 21 LTS alapot nyújt, a Spring Boot egységes integrációkat ad a webhez, biztonsághoz, validációhoz és adatkezeléshez. A patch implementáció előtti rögzítése csökkenti az elavult függőségek kockázatát.
- **Alternatívák**: Java 17 a kompatibilitásért; több különálló szolgáltatás. Utóbbiak az MVP-hez szükségtelen üzemeltetési összetettséget jelentenének.

### Rétegzett, moduláris monolit és eseményvezérelt mellékhatások
- **Döntés**: Egy telepíthető alkalmazás domain modulokra bontva; modulonként web, application, domain és infrastructure rétegek. Események választják le a foglalás után futó értesítést és ajánlási vetületet.
- **Indoklás**: A rétegek tiszta függőségi irányt és tesztelhető felelősségeket adnak. A moduláris monolit fenntartja a határokat, de nem követel több szolgáltatást. A foglalás szinkron visszaigazolása független marad az aszinkron mellékhatásoktól.
- **Alternatívák**: Csak szinkron rétegzett alkalmazás esetén a mellékhatások lassítanának és összekötnék a foglalást; mikroszolgáltatásoknál külön telepítés, hálózati hibák és elosztott tranzakciók terhe az MVP-ben aránytalan.

### Eseménykézbesítés és konzisztencia
- **Döntés**: PostgreSQL tranzakcióban mentett outbox-rekord, amelyet relay továbbít RabbitMQ-ba. Legalább egyszeri kézbesítés, fogyasztói idempotencia `eventId` szerint, újrapróbálással és hibás üzenetek elkülönítésével.
- **Indoklás**: Az outbox miatt adatbázisban sikeres foglalás után a közzéteendő esemény folyamatleállás esetén is megmarad. A foglalás marad a hiteles forrás; az ajánlási vetület eventual consistency mellett épül, foglaláskor újbóli ellenőrzéssel.
- **Alternatívák**: Tranzakció közbeni közvetlen broker-küldésnél nincs közös atomi tranzakció; minden fogyasztó általi DB-pollolás kevésbé választja le a részeket; Kafka az MVP üzemeltetési igényéhez túlméretezett.

### Adatbázis és foglalási versenyhelyzet
- **Döntés**: PostgreSQL; szolgáltatónkénti időintervallum-ütközést tiltó exclusion constraint (GiST `tstzrange`, `btree_gist`, csak aktív foglalásokra), tranzakció és idempotenciakulcs.
- **Indoklás**: A foglalási invariáns párhuzamos kérések esetén sem függhet csupán alkalmazásmemóriában végzett ellenőrzéstől. A relációs tranzakció a foglalás és outbox együttes mentését biztosítja.
- **Alternatívák**: Pusztán alkalmazásszintű elérhetőség-ellenőrzés TOCTOU versenyhelyzetet enged; dokumentumadatbázis itt nem ad előnyt. Slot-egyediség önmagában nem tiltja az eltérő hosszúságú intervallumok átfedését.

### Webes felület és API
- **Döntés**: Spring MVC + Thymeleaf; REST végpontok ugyanabban az alkalmazásban; munkamenet-alapú bejelentkezés és CSRF védelem.
- **Indoklás**: Egy build és telepítési egység, külön frontend és CORS nélkül; a térképes felülethez kis kliensoldali JavaScript elég.
- **Alternatívák**: Külön React SPA több build/telepítés és session/CORS egyeztetést kíván, ami az MVP-hez kevés üzleti értéket ad.

### Ajánlások
- **Döntés**: Az MVP ajánlása determinisztikus és magyarázható: szolgáltatás, dátum/idősáv és maximális távolság szűrőként működik; a találatok távolság, majd legkorábbi elérhető idő szerint rendeződnek. Minden találat megjeleníti a fő rendezési okot.
- **Indoklás**: Nincs szükség feketedobozos modellre vagy egészségügyi adatokból képzett profilra. A felhasználó látja, miért kapta az ajánlást, és a rangsor stabil marad.
- **Alternatívák**: Gépi tanulásos személyre szabás érzékeny adatot, magyarázhatósági és adatvédelmi kockázatot hozna, és nem szükséges az első kiadáshoz.

### Térkép
- **Döntés**: Leaflet és OpenStreetMap attribúciójú csempék; a cím és koordináták a térképszolgáltatástól függetlenek, szöveges cím mindig elérhető.
- **Indoklás**: Célzott térképfelületre könnyű kliensoldali megoldás. Külső csempe-szolgáltató hibája nem állítja le a foglalást.
- **Alternatívák**: Fizetős kereskedelmi szolgáltatás kulcs- és költségkezeléssel; saját csempeszolgáltatás, ami MVP-ben nem indokolt. OSM nyilvános tile szerverére nem szabad korlátlan éles forgalmat terhelni; éles használatra megfelelő szolgáltató választandó.

### Tesztelés és migrációk
- **Döntés**: JUnit/Spring Boot Test; Testcontainers PostgreSQL/RabbitMQ integrációs tesztek; Playwright fő útvonalakhoz; ArchUnit vagy Spring Modulith modulhatárokhoz; Flyway migrációkhoz.
- **Indoklás**: A foglalási garanciát valódi adatbázis-kényszeren és párhuzamos teszten kell ellenőrizni; a broker fogyasztói viselkedést nem bizonyítja mock. A migrációk megismételhető sémaváltozást adnak.
- **Alternatívák**: Csak mock-alapú tesztek nem bizonyítják a DB-kényszert, tranzakciót vagy broker viselkedést; kézi sémafrissítés nem reprodukálható.

## Megoldatlan kérdések

Nincs a tervezést blokkoló kérdés. Konkrét függőségi patch verzió, térképcsempe- és e-mail-szolgáltató az implementációs/telepítési környezet ismeretében választható ki; adapter mögött cserélhetők.
