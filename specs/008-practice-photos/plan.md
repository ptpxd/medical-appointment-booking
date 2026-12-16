# Implementation Plan: Rendelőfotók

**Branch**: main (nem jött létre új ág) | **Date**: 2026-12-16 | **Spec**: [spec.md](spec.md)

## Summary

A `provider` modul kap egy `ProviderPhoto` entitást (V16), egy fájlrendszeres `PhotoStorage`-t (`booking.uploads.dir`) és egy `ManageProviderPhotos` szolgáltatást. A típust a fájl első bájtjai (magic bytes) döntik el; a fájlnév véletlen UUID. A szakember a `/provider/photos` oldalon tölt fel, rendez és töröl; a nyilvános kiszolgálás `/providers/{id}/photos/{photoId}` alatt csak közzétett profilnál működik, `nosniff` fejléccel.

## Technical Context

**Language/Version**: Java 21, Thymeleaf.
**Primary Dependencies**: meglévő Spring Boot (multipart); új függőség nincs.
**Storage**: PostgreSQL metaadat (V16), képfájlok a `booking.uploads.dir` mappában (alapértelmezés `./data/uploads`).
**Testing**: JUnit 5, MockMvc multipart, Testcontainers PostgreSQL, ideiglenes feltöltési mappa.
**Target Platform**: Java-szerver, böngésző.
**Project Type**: moduláris monolit.
**Performance Goals**: kiszolgálás streamelve, napi gyorsítótár-fejléc.
**Constraints**: max 5 MB fájl, 10 kép rendelőnként; nem használjuk a kliens fájlnevét és típusát; nem SVG.
**Scale/Scope**: szolgáltatói oldal, nyilvános galéria, kiszolgáló végpont, konfiguráció, dokumentáció.

## Constitution Check

- I–II: a fájlkezelés (`PhotoStorage`) elkülönül az üzleti szabályoktól (`ManageProviderPhotos`).
- III: nincs képfeldolgozás, nincs külső tároló.
- IV: a szolgáltatói oldalak mintája (flash üzenetek, `ownProfile`) követve.
- V: tesztek: érvényes/érvénytelen tartalom, méret- és darabkorlát, idegen kép, nem közzétett profil, fejlécek.
- Hibák láthatók: túl nagy fájl → magyar üzenet; tárolási hiba → nincs félkész rekord.
- **Tervezés utáni kapu**: megfelel.

## Project Structure

```text
specs/008-practice-photos/ (spec, plan, research, data-model, contracts/photos-web.md, quickstart, checklists, tasks)
backend/src/main/java/hu/medicalappointment/booking/provider/
├── domain/ProviderPhoto.java
├── infrastructure/ProviderPhotoJpaRepository.java, PhotoStorage.java
├── application/ManageProviderPhotos.java
└── web/ProviderPhotoController.java, UploadLimitAdvice.java
backend/src/main/resources/db/migration/V16__provider_photos.sql
backend/src/main/resources/templates/provider/photos.html, providers/detail.html
backend/src/test/java/hu/medicalappointment/booking/provider/integration/ProviderPhotoIntegrationTest.java
```

**Structure Decision**: a fotó a szolgáltatói profil része, ezért a `provider` modulba kerül.

## Complexity Tracking

Nincs indokolandó eltérés.
