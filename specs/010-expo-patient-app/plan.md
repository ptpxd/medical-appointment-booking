# Implementation Plan: Páciensalkalmazás webre és mobilra (Expo)

**Branch**: nincs külön ág (`main`) | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/010-expo-patient-app/spec.md`

## Summary

Új `mobile/` mappa: Expo (React Native, TypeScript, expo-router) páciensalkalmazás, amely egy kódbázisból fut Androidon, iOS-en és weben (react-native-web). Képernyők: kereső, szakember-adatlap (szolgáltatások, szabad időpontok, fotók, vélemények, térképhivatkozás), foglalási űrlap, „nézze meg a leveleit”, megerősítés, foglalás kezelése (módosítás, lemondás), Foglalásaim (eszközön tárolt kezelő adatok), kezelő hivatkozás kérése, hivatkozás beillesztése, ajánlás (kategória + település + naptári időszak), vélemény írása és megerősítése. A kliens kizárólag a spec 009 publikus API-ját és az itt pótolt végpontokat hívja.

A backend-hiányok pótlása (FR-007, FR-013, FR-015):
1. `GET /api/providers` és `GET /api/providers/{id}` nyilvános nézetet ad (DTO) entitás helyett: értékelés, szolgáltatások, fotók; új `categoryId` szűrő.
2. `GET /api/categories`: a közzétett szolgáltatásokban előforduló kategóriák.
3. `GET /api/recommendations/nearby?categoryId&settlement&from&to`: a weboldallal azonos ajánlás; a logika a webes kontrollerből közös application-szolgáltatásba (`NearbyRecommendations`) kerül.
4. `booking.email-links.app-base-url` (opcionális): ha be van állítva, a foglalási és vélemény-levelek „Megnyitás az alkalmazásban” hivatkozást is kapnak, ugyanazzal az útvonallal és jelsorral.

## Technical Context

**Language/Version**: TypeScript 5 (Expo SDK 58, React Native, React 19); backend Java 21 / Spring Boot 3.4.5 (változatlan)

**Primary Dependencies**: `expo`, `expo-router` (fájlalapú útvonalak, közös web/natív deep link), `react-native-web` + `react-dom` (webes célplatform), `expo-linking`, `@react-native-async-storage/async-storage` (Foglalásaim; weben localStorage), `expo-crypto` (kérésazonosító UUID). Térkép: OpenStreetMap-hivatkozás `Linking.openURL`-lel minden platformon (lásd research.md R4). Dátumválasztó: saját, tiszta RN naptárkomponens (R5).

**Storage**: kliensen AsyncStorage (`saved-bookings` kulcs, JSON lista); backend PostgreSQL változatlan, **nincs új migráció**.

**Testing**: kliens: `jest-expo` + `@testing-library/react-native` (API-ügyfél, hivatkozás-értelmező, űrlap-ellenőrzés, Foglalásaim tároló, fő képernyők), `tsc --noEmit`, `expo export --platform web` (fordíthatóság); backend: meglévő JUnit/Testcontainers + új integrációs tesztek az új végpontokra és a levél alkalmazás-hivatkozására, `OpenApiContractTest` bővítése.

**Target Platform**: Android, iOS (Expo Go / fejlesztői build), modern böngészők; backend: meglévő.

**Project Type**: mobile + web kliens (`mobile/`) + meglévő REST backend (`backend/`).

**Performance Goals**: listák első megjelenése tipikus hálózaton < 2 s; a kliens csak a szükséges adatot kéri (időpontok szolgáltatásonként).

**Constraints**: magyar felület; Europe/Budapest idő (`Intl.DateTimeFormat('hu-HU', {timeZone:'Europe/Budapest'})`); felhasználói adat csak `Text` elemben (nincs HTML-értelmezés); nincs fiók; CORS csak a beállított eredetekre (dev: 8081, 19006).

**Scale/Scope**: ~12 képernyő, ~4 backend-végpont/módosítás.

## Constitution Check

| Elv | Megfelelés |
|---|---|
| I. Olvasható kód | Rétegzett kliens: `src/api` (HTTP + típusok), `src/domain` (tiszta függvények: hivatkozás-értelmezés, dátumformázás, validáció), `src/storage`, `src/components`, `app/` (képernyők). |
| II. Felelősségi körök | Az ajánlási logika egy helyen (`NearbyRecommendations`), a web és az API is ezt hívja; a nyilvános szakembernézet egy DTO-gyártóban. |
| III. Egyszerűség | Nincs állapotkezelő könyvtár (React state + egy kis `useAsync` hook), nincs natív térkép-SDK, nincs külső dátumválasztó; nincs új adatbázistábla. |
| IV. Következetesség | A backend a spec 009 mintáit követi (ApiProblemHandler, `SESSIONLESS_API`/`CORS_API`, publikus DTO-rekordok, application-szolgáltatás a kontroller helyett). A kliens a meglévő API problem+json szerkezetét képezi le. |
| V. Tesztelhetőség | Kliensoldali Jest-tesztek a domain- és API-rétegre és a fő képernyőkre; backend integrációs tesztek; CI-ben is futnak. |
| Hibák láthatósága | Egységes `ApiError` a kliensen, `ErrorNotice` komponens magyar szöveggel és újrapróbálással; sikerjelzés csak 2xx után. |

Post-design újraértékelés: nincs sértés, Complexity Tracking üres.

## Project Structure

### Documentation (this feature)

```text
specs/010-expo-patient-app/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── public-api-additions.yaml
│   └── app-routes.md
├── checklists/requirements.md
└── tasks.md
```

### Source Code (repository root)

```text
mobile/
├── app.json                     # név, scheme: "idopontfoglalo", web bundler: metro
├── package.json, tsconfig.json, jest.config.js, .env.example
├── src/app/                     # expo-router képernyők (útvonalak = deep link utak)
│   ├── _layout.tsx              # Stack + fejléc, hibahatár
│   ├── (tabs)/_layout.tsx       # Kereső | Ajánlás | Foglalásaim
│   ├── (tabs)/index.tsx         # kereső
│   ├── (tabs)/recommendations.tsx
│   ├── (tabs)/my-bookings.tsx   # Foglalásaim + hivatkozás beillesztése + új hivatkozás kérése
│   ├── providers/[id].tsx       # adatlap
│   ├── providers/[id]/review.tsx
│   ├── book.tsx                 # foglalási űrlap (slot paraméterekkel)
│   ├── booking-requested.tsx    # „nézze meg a leveleit”
│   ├── bookings/confirm.tsx     # ?id&token (ugyanaz az út, mint a weboldalé)
│   ├── bookings/manage.tsx      # ?id&token
│   ├── bookings/manage-request.tsx
│   └── reviews/confirm.tsx      # ?id&token
├── src/
│   ├── api/client.ts, types.ts, endpoints.ts
│   ├── domain/links.ts, format.ts, validation.ts, idempotency.ts
│   ├── storage/savedBookings.ts
│   ├── components/ (ErrorNotice, SlotPicker, CalendarPicker, SettlementInput, RatingStars, Screen, Button, Field …)
│   └── hooks/useAsync.ts
└── __tests__/ …

backend/src/main/java/hu/medicalappointment/booking/
├── provider/web/PublicProviderController.java      # DTO + categoryId
├── provider/web/PublicProviderView.java            # új nyilvános nézet (record)
├── catalog/web/PublicCategoryController.java       # új: GET /api/categories
├── recommendation/application/NearbyRecommendations.java  # új, a webes logika kiemelve
├── recommendation/web/RecommendationViewController.java   # a közös szolgáltatást hívja
├── recommendation/web/RecommendationController.java       # + GET /api/recommendations/nearby
├── common/application/EmailLinkSigner.java          # + appLink(...)
├── booking/infrastructure/BookingEmailRenderer.java # + alkalmazás-hivatkozás sor
├── review/infrastructure/ReviewEmailRenderer.java   # + alkalmazás-hivatkozás sor
└── identity/infrastructure/SecurityConfiguration.java # CORS_API + /api/categories
```

**Structure Decision**: Mobile + API elrendezés: az Expo-kliens a gyökér `mobile/` mappájában, a backend változatlan helyén. A kliens útvonalai szándékosan megegyeznek a weboldal levél-hivatkozásainak útjaival (`/bookings/confirm`, `/bookings/manage`, `/reviews/confirm`), így ugyanaz a levélbeli út az alkalmazásban is megnyílik (az alkalmazás alapcímével).

## Complexity Tracking

Nincs alkotmánysértés.
