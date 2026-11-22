# Implementation Plan: Orvosi időpontfoglaló rendszer

**Branch**: Git-ág nem jött létre; funkcióazonosító: `001-medical-appointment-booking` | **Date**: 2026-11-19 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/001-medical-appointment-booking/spec.md`

## Summary

Orvosi szolgáltatói profilok, elérhetőségek, pácienskeresés és ütközésbiztos foglalás; ehhez magyarázható ajánlások és térképes helyszínnézet társul. A backend Java 21 és Spring Boot alapú, rétegzett moduláris monolit. A foglalás szinkron, adatbázis-tranzakcióban dől el, míg az értesítések és ajánlási frissítések PostgreSQL outboxból RabbitMQ-ra továbbított eseményekből futnak. A webes felület Spring MVC/Thymeleaf, a térképet Leaflet és OpenStreetMap adja.

## Technical Context

**Language/Version**: Java 21 LTS; a tervezés/implementáció idején támogatott, Java 21-gyel kompatibilis Spring Boot stabil verzió, pontos patch Mavenben rögzítve.

**Primary Dependencies**: Spring Boot Web MVC, Thymeleaf, Spring Security, Spring Data JPA, Bean Validation, Spring AMQP, Spring Modulith (modulhatárok ellenőrzése), Flyway; Leaflet a térképhez.

**Storage**: PostgreSQL 17+ (tranzakciók, időintervallum-ütközést tiltó adatbázis-korlátok, outbox); RabbitMQ 4.x aszinkron eseményekhez. Klinikai karton és diagnózis nem tárolódik.

**Testing**: JUnit Jupiter, Spring Boot Test, Testcontainers (PostgreSQL és RabbitMQ integrációs tesztek), ArchUnit vagy Spring Modulith modulhatár-ellenőrzés, Playwright böngészős főfolyamatokhoz.

**Target Platform**: Böngészőből használható, mobilra alkalmazkodó webalkalmazás; Java 21-et futtató konténeres szerverkörnyezet és helyi fejlesztői gép.

**Project Type**: Szerveroldali webalkalmazás Spring MVC-vel; HTML-felület és REST végpontok egy alkalmazáson belül.

**Performance Goals**: 100 párhuzamos, azonos időpontra irányuló foglalási kérésből legfeljebb 1 sikeres aktív foglalás; keresési és ajánlási válaszok p95 értéke legfeljebb 1 másodperc a tervezett MVP-terhelésen, térképcsempék betöltését nem számítva.

**Constraints**: A foglalhatóságot kizárólag PostgreSQL-tranzakció és adatbázis-kényszer igazolhatja; az aszinkron fogyasztóknak idempotensnek kell lenniük. A térképszolgáltatás elérhetetlensége nem akadályozhatja a foglalást; a cím szövegként elérhető. Külső térképcsempe esetén attribúció és a szolgáltató feltételeinek betartása szükséges. Szerepkör-alapú hozzáférés, minimális egészségügyi adatkezelés.

**Scale/Scope**: MVP: páciens- és szolgáltatói szerepkör, profilok és szolgáltatások, konkrét foglalható időpontok, foglalás/lemondás, preferenciaalapú rangsorolás, térkép, értesítési események. Fizetés, telemedicina, klinikai karton és mikroszolgáltatásos telepítés nem része a kiadásnak.

## Constitution Check

- **Clean és olvasható kód**: olvasható üzleti szabályok és megnevezett modulfelelősségek; megfelel.
- **Egyértelmű felelősségi körök**: web, alkalmazási, domain és infrastruktúra réteg elkülönül; megfelel.
- **Egyszerűség és szükségesség**: moduláris monolit, nem mikroszolgáltatás; a RabbitMQ csak aszinkron mellékhatások miatt indokolt; megfelel.
- **Következetes projektminták**: Spring-konvenciók, verziózott migrációk és egységes API hibaválaszok; megfelel.
- **Tesztelhetőség**: egységtesztek, valódi PostgreSQL-lel futó versenyhelyzet-teszt, fogyasztói idempotencia- és böngészős teszt; megfelel.
- **Minőségi korlátok**: hibák láthatók; lemondás és elérhetőség-visszavonás foglalást nem törölhet csendben; megfelel.

**Gate result**: PASS. Az eseményszerkezet többlete indokolt és a Complexity Tracking részben dokumentált.

## Project Structure

### Documentation (this feature)

```text
specs/001-medical-appointment-booking/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/openapi.yaml
└── tasks.md
```

### Source Code (repository root)

```text
backend/
├── pom.xml
├── Dockerfile
├── src/main/java/hu/medicalappointment/booking/
│   ├── MedicalAppointmentBookingApplication.java
│   ├── common/{domain,application,infrastructure}/
│   ├── identity/{web,application,domain,infrastructure}/
│   ├── provider/{web,application,domain,infrastructure}/
│   ├── catalog/{web,application,domain,infrastructure}/
│   ├── availability/{web,application,domain,infrastructure}/
│   ├── booking/{web,application,domain,infrastructure}/
│   ├── recommendation/{web,application,domain,infrastructure}/
│   └── notification/{application,domain,infrastructure}/
├── src/main/resources/{application.yml,db/migration/,templates/,static/}
└── src/test/{java/hu/medicalappointment/booking/,resources/}
README.md
compose.yaml  # helyi PostgreSQL és RabbitMQ
```

**Structure Decision**: Egy Spring Boot alkalmazás adja a szerveroldali felületet és REST API-t. Modulonként a függőségi irány `web → application → domain`; az infrastruktúra az alkalmazási/domain portokat implementálja. A domain nem függ Springtől, JPA-tól vagy AMQP-től. Modulok közötti szinkron hívás alkalmazási interfészen, késleltethető mellékhatás domain eseményen történik. A gyökér README rögzíti az előfeltételeket, konfigurációt, futtatási és tesztparancsokat, architektúra-rétegeket és eseményfolyamot, továbbá minden felhasznált könyvtár verzióját, szerepét és választásának indokát.

## Complexity Tracking

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|--------------------------------------|
| PostgreSQL outbox + RabbitMQ | Foglalás utáni értesítés és ajánlási vetület megbízható, leválasztott feldolgozása. | Közvetlen broker-küldésnél a DB és broker tranzakciója szétválhat; szinkron mellékhatások lassítanák a foglalást. |
| Rétegzett domain modulok | A foglalási invariánsok, jogosultság és eseménykezelés külön tesztelhető és bővíthető. | Egyetlen réteg nélküli csomag összefonná a megjelenítést, üzleti szabályokat és infrastruktúrát. |
