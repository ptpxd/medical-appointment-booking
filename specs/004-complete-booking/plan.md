# Implementation Plan: Megbízható és teljes időpontfoglalás

**Branch**: Nem jött létre új git-ág | **Date**: 2026-12-16 | **Spec**: [spec.md](spec.md)

**Input**: A gyökérkönyvtári kódfelderítés és a 004-es specifikáció.

## Summary

A meglévő moduláris monolit megőrzésével azonosítási, foglalási, lemondási, keresési, ajánlási, értesítési és üzemeltetési hiányokat kell javítani. Az adatbázis a foglalhatóság hiteles forrása; a tranzakciók és korlátok érvényesítik a versenyhelyzeti szabályokat. Az eseményfeldolgozás és a külső kézbesítés külön ellenőrzendő; emberi jogi és üzemeltetői jóváhagyást a kód nem helyettesít.

## Technical Context

**Language/Version**: Java 21, HTML, CSS, JavaScript.

**Primary Dependencies**: A meglévő Spring Boot 3.4.5, Security, JPA, MVC, Thymeleaf, AMQP, Actuator, Flyway, Leaflet; e-mailhez Spring Mail függőség, ha ténylegesen bevezetésre kerül.

**Storage**: PostgreSQL 17, Flyway migrációk; RabbitMQ 4, adatbázisban tartós outbox és feldolgozási állapotok.

**Testing**: JUnit, MockMvc, ArchUnit, PostgreSQL/RabbitMQ integrációs tesztek, böngészős és teljesítmény-/használhatósági próbák. A Docker démon jelenleg nem érhető el; kihagyás nem bizonyít sikerességet.

**Target Platform**: Böngésző és Java 21-et futtató szerver; helyi fejlesztés Windows PowerShellből is.

**Project Type**: Szerveroldali webalkalmazás és REST API egy telepítési egységben.

**Performance Goals**: 100 párhuzamos foglalási kérésből legfeljebb 1 aktív foglalás; keresési és ajánlási p95 legfeljebb 1 másodperc a dokumentált MVP-terhelésen.

**Constraints**: Történeti adatok megőrzése; időzóna és DST biztonságos kezelése; szerepkörös hozzáférés, adatminimalizálás; térképtől és e-mail-szolgáltatótól elkülönített foglalási tranzakció; nincs hamis kézbesítési siker.

**Scale/Scope**: A specifikáció FR-001–FR-025 és SC-001–SC-009 pontjai; az éles jogi jóváhagyás, levelezési infrastruktúra és szolgáltatói ellenőrzés üzemeltetői függőség.

## Constitution Check

- **I–IV**: A meglévő modulok és minták újrafelhasználása; üzleti szabályok és eseménykezelés elkülönítése; migrációk visszamenőleges adatmegőrzéssel; csak indokolt függőségek. Megfelel, ha a megvalósítás során is teljesül.
- **V**: Viselkedést, negatív eseteket és valós tranzakciókat vizsgáló célzott tesztek szükségesek; a Docker-, böngészős, teljesítmény- és felhasználói teszt hiánya nyitott kiadási kapu.
- A hibák láthatók; a közvetlenül érintett működés dokumentálandó. Az üzemeltetés vagy jogi megfelelés nem állítható késznek hiányzó külső bizonyíték mellett.
- **Tervezés utáni kapu**: Nincs szándékolt alkotmánysértés; a fenti teszt- és jóváhagyási kapukat végrehajtáskor kell teljesíteni.

## Project Structure

### Documentation

```text
specs/004-complete-booking/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── contracts/
├── quickstart.md
└── tasks.md
```

### Source Code

```text
backend/src/main/java/hu/medicalappointment/booking/
├── identity/                 # fiókok, hitelesítés, jogosultság
├── provider/  catalog/       # szolgáltató és ellátások
├── availability/  booking/   # foglalhatóság és életciklus
├── recommendation/          # keresés és rangsor
├── notification/            # értesítési feldolgozás
└── common/                  # outbox, hibák, megfigyelhetőség
backend/src/main/resources/{db/migration,templates,static}/
backend/src/test/
compose.yaml
README.md
```

**Structure Decision**: A meglévő egyalkalmazásos szerkezetet megtartjuk; nincs új mikroszolgáltatás vagy külön frontend.

## Complexity Tracking

Az outbox és a tartós fogyasztói állapot a foglalástól leválasztott, újrapróbálható mellékhatások miatt szükséges; a külső e-mail-kézbesítés pontosan egyszeri megérkezése nem garantálható kizárólag helyi deduplikációval. Azonosítható eseményekkel és kézbesítési állapottal a duplikáció kockázatát kezelni kell.
