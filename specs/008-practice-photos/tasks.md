---
description: "Task list: Rendelőfotók"
---

# Tasks: Rendelőfotók

**Input**: `specs/008-practice-photos/`

**Tests**: kötelezők (constitution V).

Útvonal-rövidítés: `M/` = `backend/src/main/java/hu/medicalappointment/booking/`, `R/` = `backend/src/main/resources/`, `T/` = `backend/src/test/java/hu/medicalappointment/booking/`.

## Phase 1: Setup

- [X] T001 Konfiguráció: `booking.uploads.dir`, multipart-korlátok, `server.tomcat.max-swallow-size` (`R/application.yml`); `data/` a `.gitignore`-ba
- [X] T002 V16 migráció: `R/db/migration/V16__provider_photos.sql`

## Phase 2: Foundational

- [X] T003 [P] `M/provider/domain/ProviderPhoto.java`, `M/provider/infrastructure/ProviderPhotoJpaRepository.java`
- [X] T004 [P] `M/provider/infrastructure/PhotoStorage.java` (atomi írás, olvasás, törlés, UUID-útvonal)

## Phase 3: US1 – Feltöltés és kezelés (P1) 🎯 MVP

- [X] T005 [US1] `M/provider/application/ManageProviderPhotos.java`: típusfelismerés, méret- és darabkorlát, sorrend, törlés, tulajdonos-ellenőrzés
- [X] T006 [US1] `M/provider/web/ProviderPhotoController.java` + `R/templates/provider/photos.html`; hivatkozás a szolgáltatói eszközök közé
- [X] T007 [US1] `M/provider/web/UploadLimitAdvice.java`: túl nagy fájl → magyar üzenet

## Phase 4: US2 – Megjelenítés (P1)

- [X] T008 [US2] Nyilvános kiszolgálás (`/providers/{id}/photos/{photoId}`) és galéria a `R/templates/providers/detail.html`-ben

## Phase 5: Tests & Polish

- [X] T009 `T/provider/integration/ProviderPhotoIntegrationTest.java`
- [X] T010 README (mentés: feltöltési mappa), CLAUDE.md, hiánylista

## Dependencies

T001–T002 → T003/T004 → T005 → T006–T007 → T008 → T009–T010.
