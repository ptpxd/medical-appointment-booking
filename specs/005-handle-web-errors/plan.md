# Implementation Plan: Érthető webes hibák és jogosultsági navigáció

**Branch**: main (nem jött létre új ág) | **Date**: 2026-12-16 | **Spec**: [spec.md](spec.md)

## Summary

A tényleges szerepkör-ellenőrzés megtartásával a HTML-hibák kapjanak magyar, alkalmazásba illő hibaoldalt. A közös navigáció a hitelesítési állapotra és szerepkörre épüljön. A gépi végpontok státuszai és válaszai ne változzanak.

## Technical Context

**Language/Version**: Java 21, HTML, CSS, JavaScript.
**Dependencies**: meglévő Spring Boot 3.4.5, Security, MVC és Thymeleaf; új függőség nélkül.
**Storage**: PostgreSQL; sémamódosítás nem szükséges.
**Testing**: JUnit, MockMvc, valós HTTP-s Spring Boot/Tomcat és PostgreSQL tesztkonténer; külön Chrome billentyűzetes és nézetszélességi teszt.
**Target Platform**: böngésző és Java-szerver.
**Project Type**: moduláris monolit webalkalmazás és REST API.
**Performance Goals**: az eredeti felület működése és hibastátusza maradjon meg.
**Constraints**: 401/403/404/5xx nem lehet ál-siker; CSRF és tulajdonosi védelem változatlan; belső hibadetailok nem jelenhetnek meg; API és HTML szétválasztandó.
**Scale/Scope**: közös navigáció, filterből és szerveres hibadispatchből érkező hibák, kapcsolódó felületi és gépi regresszió.

## Constitution Check

- I–IV: a meglévő biztonsági láncot, sablont és hibakezelési mintákat használjuk; új függőség és adatmodell nincs.
- V: tényleges megjelenítést, jogosultságot és negatív eseteket vizsgáló tesztek szükségesek; a MockMvc önmagában nem bizonyítja a konténer hibadispatchét.
- Hibákat nem szabad sikernek álcázni, a részletes kivételeket nem szabad a felületre adni.
- Tervezés utáni kapu: ismert alkotmánysértés és tisztázatlan technikai döntés nincs.

## Project Structure

```text
backend/src/main/java/hu/medicalappointment/booking/
  identity/infrastructure/SecurityConfiguration.java
  common/web/
backend/src/main/resources/templates/layout.html
backend/src/main/resources/templates/error/
backend/src/test/java/hu/medicalappointment/booking/
backend/src/test/js/
specs/005-handle-web-errors/
```

**Structure Decision**: a meglévő MVC és Security határokon belüli változtatás; a státusz szerinti webes hibaoldalak és a szerepkörös menü az aktuális folyamatba illeszkednek.

## Complexity Tracking

Nincs indokolt alkotmányos kivétel.
