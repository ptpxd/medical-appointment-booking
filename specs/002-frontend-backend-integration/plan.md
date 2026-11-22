# Implementation Plan: Frontend és foglalási élmény

**Branch**: `N/A` (nem futott branch-létrehozó hook; feature: `002-frontend-backend-integration`) | **Date**: 2026-11-22 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/002-frontend-backend-integration/spec.md`

## Summary

A meglévő magyar nyelvű webes felületet teljes, használható páciens- és szolgáltatói útvonalakká kell kiegészíteni. A kezdőoldal fogadja a látogatót, a nyilvános keresés és részletek tényleges szolgáltatói, szolgáltatási és elérhetőségi adatokat mutassanak, a foglalás a meglévő üzleti szabályokkal történjen, és a térkép, ajánlások, illetve szolgáltatói kezelőfelületek is elérhetőek legyenek. A megvalósítás a projekt meglévő Spring MVC/Thymeleaf webalkalmazásában marad; nem készül külön frontend projekt és nem duplikálódik a foglalási üzleti logika.

## Technical Context

**Language/Version**: Java 21 (Maven projektben rögzítve)

**Primary Dependencies**: Spring Boot 3.4.5; Spring MVC, Thymeleaf, Spring Security, Spring Data JPA és Bean Validation; meglévő CSS/JavaScript és Leaflet térkép. Új futásidejű függőség nem indokolt.

**Storage**: Meglévő PostgreSQL 17 adatbázis; új üzleti entitás vagy migráció nem várható.

**Testing**: JUnit 5, Spring Boot Test, Spring Security Test és a meglévő Maven Wrapper; webes útvonalak és szerepkörök MockMvc/integrációs tesztekkel, kritikus foglalási viselkedés meglévő szolgáltatásteszttel ellenőrizhető.

**Target Platform**: Böngészőből használható, magyar nyelvű, mobilra alkalmazkodó webalkalmazás; a jelenlegi Spring Boot szerverkörnyezet.

**Project Type**: Szerveroldali webalkalmazás egy alkalmazáson belüli REST-végpontokkal.

**Performance Goals**: A látogató az első képernyőn felismeri az alkalmazás célját és a keresés indítását; a specifikáció szerinti keresési és foglalási használhatósági célok teljesülnek.

**Constraints**: A foglalási szabályok forrása a meglévő alkalmazási szolgáltatás marad. A szerepköröket a szerver is ellenőrzi. A térképszolgáltatás kiesése nem akadályozhatja a cím megtekintését vagy a foglalást. A felület elsődleges nyelve magyar.

**Scale/Scope**: A kezdőoldal, nyilvános szolgáltató-/szolgáltatáskeresés, részletek, szabad időpontok, foglalás és saját foglalások, ajánlások és térkép, valamint a meglévő szolgáltatói profil-, szolgáltatás-, elérhetőség- és foglaláskezelés felületi elérése. Fizetés, új hitelesítési rendszer és klinikai funkciók nem részei.

## Constitution Check

- **I. Tiszta és olvasható kód**: a meglévő modulok és nézetek felelősségeinek megtartása, a felületi útvonalak célzott bővítése; megfelel.
- **II. Egyértelmű felelősségi körök**: webes vezérlők a megjelenítésért, meglévő alkalmazási szolgáltatások az üzleti műveletekért felelnek; megfelel.
- **III. Egyszerűség**: nincs külön SPA, új keretrendszer, adatmodell vagy üzleti réteg bevezetve; megfelel.
- **IV. Következetesség**: Spring MVC, Thymeleaf, meglévő CSS/JS, szolgáltatói modulok és projektbeli hibakezelési minták követése; megfelel.
- **V. Tesztelhetőség**: webes útvonalak, szerepkörök, foglalási eredmény és hibaállapot ellenőrizhető a meglévő JUnit/Spring tesztekkel; megfelel.
- **További minőségi korlátok**: minden művelet eredménye látható; foglalás sikere csak backend-megerősítés után jelezhető; megfelel.

**Gate result**: PASS. Nem azonosítottam alkotmánytól való eltérést.

## Project Structure

### Documentation (this feature)

```text
specs/002-frontend-backend-integration/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/ui-flows.md
└── tasks.md
```

### Source Code (repository root)

```text
backend/src/main/java/hu/medicalappointment/booking/
├── provider/web/                 # kezdőoldal, nyilvános keresés/részletek, térkép
├── catalog/                      # nyilvánosan megjelenő szolgáltatások lekérdezése
├── availability/web/             # nyilvános elérhetőségek és szolgáltatói kezelés
├── booking/web/                   # páciens- és szolgáltatói foglalási nézetek
├── recommendation/web/            # ajánlási nézet
└── common/web/                    # közös felületi hiba-visszajelzés, ha szükséges
backend/src/main/resources/
├── templates/                     # közös elrendezés, keresés, részletek, foglalás, szolgáltatói nézetek
└── static/{css,js}/               # visszafogott, adaptív megjelenés és térkép-hozzákötés
backend/src/test/java/hu/medicalappointment/booking/
└── {provider,catalog,availability,booking,recommendation}/web/
```

**Structure Decision**: A UI a backend alkalmazásban marad. Az oldalakat Spring MVC vezérlők és Thymeleaf nézetek szolgálják ki; a vezérlők a meglévő alkalmazási szolgáltatásokat használják írási műveletekre. A nyilvános olvasási műveletek a meglévő modulok lekérdezéseit/repository-it használják, a szolgáltatások megjelenítéséhez pedig csak a hiányzó publikus lekérdezés kerül be a catalog modulba. A tényleges szerveroldali jogosultság-ellenőrzés és a meglévő domain szabályok változatlanul érvényesek.

## Complexity Tracking

Nincs alkotmánytól való eltérés; külön komplexitási tétel nem szükséges.