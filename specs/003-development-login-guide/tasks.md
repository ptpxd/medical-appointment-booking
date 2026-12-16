# Tasks: Fejlesztői belépés és használati útmutató

**Input**: [spec.md](spec.md), [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/login.md](contracts/login.md)

## Phase 1: Setup

A meglévő Maven-projekt és fejlesztői profil használható, új infrastruktúra nem szükséges.

## Phase 2: Foundational

A meglévő szerepkörös szűrőlánc és adatmodell használható.

## Phase 3: User Story 1 - Fejlesztői belépés (P1, MVP)

**Goal**: két dokumentált, csak fejlesztői módban elérhető szerepkörös fiók.
**Independent Test**: mindkét belépés és saját oldal, keresztirányú tiltás, hibás jelszó és profil nélküli viselkedés.

- [X] T001 [P] [US1] Javítsd a `backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/DevelopmentUserInitializer.java` kezdőadat-kezelést: egyedi e-mail, PATIENT/PROVIDER szerepkör, ACTIVE állapot; ütközéskor hiba, megfelelő rekord módosítása nélkül.
- [X] T002 [P] [US1] Hozz létre `backend/src/main/java/hu/medicalappointment/booking/identity/infrastructure/DevelopmentSecurityConfiguration.java` fájlban `dev` profilú két szerepkörös hitelesítést BCrypt-tel.
- [X] T003 [US1] Ellenőrizd a belépést, kijelentkezést, tiltásokat és profil-elhatárolást a `backend/src/test/java/hu/medicalappointment/booking/identity/infrastructure/DevelopmentSecurityConfigurationTest.java` fájlban.
- [X] T004 [US1] Ellenőrizd a részben feltöltött adatbázist, ismétlést és ütköző fiókot a `backend/src/test/java/hu/medicalappointment/booking/identity/infrastructure/DevelopmentUserInitializerTest.java` fájlban.

## Phase 4: User Story 2 - Használati útmutató (P2)

**Goal**: a felület és helyi belépés magyar nyelvű magyarázata.
**Independent Test**: minden navigációs fül és szolgáltatói részoldal megjelenik jogosultságával és tényleges működésével.

- [X] T005 [US2] Írd át a `README.md` indítási és felhasználói útmutatóját a tényleges nézetek és működő fejlesztői belépés alapján.

## Phase 5: Polish & Cross-Cutting Concerns

- [X] T006 Futtasd a célzott Maven teszteket, és ellenőrizd a `specs/003-development-login-guide/quickstart.md` forgatókönyveit, amennyire a környezet lehetővé teszi.

A célzott tesztek sikeresek; a Testcontainers-tesztet a helyi Docker-kompatibilitási hiba kihagyta. Külön átmeneti PostgreSQL-lel és alkalmazással mindkét valós belépés, saját oldal és keresztirányú tiltás ellenőrizve. A teljes foglalási mintaadat-folyamatot nem futtattuk.

## Dependencies & Execution Order

T001 és T002 párhuzamos; T003 T002-re, T004 T001-re, T005 a kész belépésre, T006 az összes előzőre épül.

## Parallel Example: User Story 1

Az inicializáló és a `dev` biztonsági konfiguráció külön fájlokban, párhuzamosan készíthető el.

## Implementation Strategy

Először a belépés és jogosultsági tesztek jelentik az MVP-t; ezután a valós működésnek megfelelő README és az ellenőrzés következik.
