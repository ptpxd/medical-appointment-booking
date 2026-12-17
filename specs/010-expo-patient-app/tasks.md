---
description: "Task list – Páciensalkalmazás webre és mobilra (Expo)"
---

# Tasks: Páciensalkalmazás webre és mobilra (Expo)

**Input**: `specs/010-expo-patient-app/` (spec.md, plan.md, research.md, data-model.md, contracts/, quickstart.md)

**Tests**: kérve (spec SC-007, alkotmány V.) – kliens: Jest; backend: integrációs tesztek.

Rövidítések: `M` = `mobile/`, `B` = `backend/src/main/java/hu/medicalappointment/booking`, `BT` = `backend/src/test/java/hu/medicalappointment/booking`.

## Phase 1: Setup

- [X] T001 Expo-projekt létrehozása a gyökérben: `npx create-expo-app@latest mobile` (TypeScript, expo-router sablon), a példa-képernyők és -komponensek eltávolítása; `M/app.json`: név „Időpontfoglaló”, `scheme: "idopontfoglalo"`, `web.bundler: "metro"`, `web.output: "single"`
- [X] T002 Függőségek `M/package.json`-ban (`npx expo install`): `@react-native-async-storage/async-storage`, `expo-crypto`, `expo-linking`, `react-native-web`, `react-dom`; fejlesztői: `jest-expo`, `jest`, `@testing-library/react-native`, `@types/jest`; scriptek: `typecheck` (`tsc --noEmit`), `test` (`jest`), `web` (`expo start --web`)
- [X] T003 [P] `M/jest.config.js` (`preset: 'jest-expo'`, AsyncStorage mock a `jest.setup.ts`-ben), `M/.env.example` (`EXPO_PUBLIC_API_URL=`), `M/.gitignore` ellenőrzése (`node_modules/`, `.expo/`, `dist/`, `web-build/`, `.env*` kivéve `.env.example`)

## Phase 2: Foundational (blokkoló)

### Backend

- [X] T004 [P] `B/provider/web/PublicProviderView.java`: nyilvános nézet rekord és gyártó (`id, name, description, publicContact, address, latitude, longitude, rating{average 1 tizedes,total}|null, services[{id,name,durationMinutes,categoryId,categoryName}], photos[{id,caption,url}]`) – tilos: `status`, `timeZone`, `ownerUserId`, `settlementId`, `streetAddress`
- [X] T005 `B/provider/web/PublicProviderController.java`: `GET /api/providers` (új `categoryId` szűrő, meglévő paraméterek megmaradnak, `photos` üres) és `GET /api/providers/{id}` (fotókkal, a kép URL-je `/providers/{providerId}/photos/{photoId}` a kérés alapcímével) a `PublicProviderView`-t adja
- [X] T006 [P] `B/catalog/web/PublicCategoryController.java`: `GET /api/categories` – csak közzétett szakemberek aktív szolgáltatásaiban előforduló kategóriák, név szerint (`{id,name}`)
- [X] T007 `B/recommendation/application/NearbyRecommendations.java`: a `RecommendationViewController` ajánlási logikájának kiemelése (kategória → szolgáltatások, településfeloldás, napi időablak, `from ≤ to`, legfeljebb 366 nap, közzétett szakember koordinátával, távolság+idő rendezés); mezőhibás kivétel (`categoryId`, `settlement`, `from`, `to`); a `RecommendationViewController` ezt hívja, viselkedése változatlan
- [X] T008 `B/recommendation/web/RecommendationController.java`: `GET /api/recommendations/nearby?categoryId&settlement&from&to` → `NearbyRecommendation(providerId, providerName, address, serviceId, serviceName, slotId, startsAt, distanceKm 1 tizedes)`; a kivétel 400 + `errors` (`B/common/web/ApiProblemHandler.java` bővítése)
- [X] T009 `B/common/application/EmailLinkSigner.java`: `booking.email-links.app-base-url` (opcionális; `http(s)://host[:port]` vagy `séma://`, lekérdezés/fragmens nélkül, érvénytelen → indításkor hiba) és `Optional<String> appLink(path, purpose, id)`; `application.yml`: `${BOOKING_APP_BASE_URL:}`, `application-dev.yml`: `http://localhost:8081`
- [X] T010 `B/booking/infrastructure/BookingEmailRenderer.java` és `B/review/infrastructure/ReviewEmailRenderer.java`: ha van `appLink`, a webes hivatkozás után „Megnyitás az alkalmazásban: …” sor (megerősítő, visszaigazoló/kezelő, módosítási, vélemény-megerősítő levél)
- [X] T011 `B/identity/infrastructure/SecurityConfiguration.java`: `/api/categories` a `CORS_API`-ba és permitAll; a `/api/recommendations/nearby` a meglévő mintára elérhető
- [X] T012 [P] Backend tesztek: `BT/provider/PublicProviderApiIntegrationTest.java` (DTO mezők, tiltott mezők hiánya, categoryId szűrő, fotók az adatlapon, 404), `BT/recommendation/NearbyRecommendationsApiIntegrationTest.java` (rendezés, mezőhibák, időszak), `BT/catalog/PublicCategoryApiIntegrationTest.java`, levél alkalmazás-hivatkozás teszt (beállítva/nélküle) a meglévő e-mail renderer-tesztek mintájára; `BT/contract/OpenApiContractTest.java` kiegészítése az új sémákkal; a régi `/api/providers` entitás-mezőkre építő tesztek igazítása

### Kliens alapok

- [X] T013 [P] `M/src/api/types.ts`: a szerződés típusai (PublicProviderView, PublicService, Slot, PublicCategory, NearbyRecommendation, GuestBooking, BookingRequestAccepted, ConfirmedBooking, ReviewList, Problem) és `ApiError` (data-model.md)
- [X] T014 `M/src/api/client.ts`: alapcím (`EXPO_PUBLIC_API_URL`, különben web/iOS `http://localhost:8080`, Android `http://10.0.2.2:8080`), `request()` JSON-nal, problem+json → `ApiError` (típus az URN utolsó tagjából, `errors` → `fieldErrors`, `alternatives`), hálózati hiba → `type:'network'`, magyar alapüzenetek; `M/src/api/endpoints.ts`: minden hívott végpont függvénye (contracts/app-routes.md)
- [X] T015 [P] `M/src/domain/links.ts` (`parseAppLink`), `M/src/domain/format.ts` (hu-HU, Europe/Budapest dátum/idő, napokra csoportosítás, `yyyy-MM-dd`), `M/src/domain/validation.ts` (foglalás és vélemény űrlap), `M/src/domain/idempotency.ts` (`expo-crypto` UUID)
- [X] T016 [P] `M/src/storage/savedBookings.ts`: `list/save/update/remove/clear` (AsyncStorage `saved-bookings`, id szerinti felülírás, rendezés: jövőbeli aktívak időrendben, lezártak a végén)
- [X] T017 [P] Közös komponensek `M/src/components/`: `Screen` (görgethető, max szélesség weben), `Button`, `Field` (címke + hiba, `accessibilityLabel`), `ErrorNotice` (ApiError → magyar szöveg + Újra), `Loading`, `SlotPicker` (napokra csoportosított időpontok), `CalendarPicker` (havi rács, hétfői hétkezdés, magyar nevek), `SettlementInput` (javaslat `/api/settlements`), `RatingStars`; `M/src/hooks/useAsync.ts`
- [X] T018 `M/src/app/_layout.tsx` (Stack, magyar címek) és `M/src/app/(tabs)/_layout.tsx` (Kereső | Ajánlás | Foglalásaim)
- [X] T019 [P] Kliens alaptesztek: `M/__tests__/links.test.ts`, `format.test.ts`, `validation.test.ts`, `savedBookings.test.ts`, `client.test.ts` (problem+json leképezés, hálózati hiba, Idempotency-Key és X-Link-Token fejlécek)

**Checkpoint**: backend-végpontok zöldek, a kliens fordul és az alaptesztek zöldek.

## Phase 3: User Story 1 – Keresés és foglalás (P1) 🎯 MVP

**Independent Test**: a webes kliensből a dev szakember szabad időpontjára foglalási kérés → 202, levél a Mailpitben.

- [X] T020 [US1] `M/src/app/(tabs)/index.tsx`: kereső (szöveg + kategóriaválasztó), találati kártyák (név, cím, szolgáltatások, értékelés), „Nincs találat” csak keresés után, hibakezelés
- [X] T021 [US1] `M/src/app/providers/[id].tsx`: adatlap (leírás, elérhetőség, cím, „Megnyitás térképen” OSM-hivatkozás csak koordinátával, fotók vízszintes listában, szolgáltatásválasztó, `SlotPicker`, értékelés és vélemények, „Vélemény írása”), 404 → üzenet és vissza
- [X] T022 [US1] `M/src/app/book.tsx`: összefoglaló (szakember, szolgáltatás, időpont), név/e-mail/hozzájárulás, kliensoldali validáció, egy kérésazonosító a kísérlethez (újrapróbálás ugyanazzal, slotváltás új kulcs), a gomb a kérés alatt tiltott; 400 → mezőhibák; 409 → üzenet + alternatívák egy érintéses váltással; 503 → „most nem érhető el”; siker → `/booking-requested`
- [X] T023 [US1] `M/src/app/booking-requested.tsx`: „Nézze meg a leveleit”, határidő magyar idő szerint, tájékoztatás a hivatkozás beillesztéséről, vissza a keresőhöz
- [X] T024 [P] [US1] Képernyőtesztek: `M/__tests__/book.test.tsx` (mezőhibák, ütközés-alternatívák, egy kulcs újrapróbáláskor), `M/__tests__/search.test.tsx` („Nincs találat” csak keresés után)

## Phase 4: User Story 2 – Megerősítés és kezelés (P1)

**Independent Test**: függő foglalás megerősítése a `/bookings/confirm?id&token` képernyőn, majd módosítás és lemondás a kezelőképernyőn.

- [X] T025 [US2] `M/src/app/bookings/confirm.tsx`: paraméterek ellenőrzése, „Foglalás megerősítése” gomb → API; siker → `savedBookings.save` + átirányítás `/bookings/manage?id&token=<manageToken>`; 404/409 → érthető üzenet (lejárt/érvénytelen) + új időpont keresése
- [X] T026 [US2] `M/src/app/bookings/manage.tsx`: részletek (szakember, cím, szolgáltatás, időpont, korábbi időpont, állapot), mentés/frissítés a Foglalásaimban; módosítás: szabad időpontok (`…/availability`, a jelenlegi nélkül) → kiválasztás → megerősítés → API; 409 → változatlan foglalás, üzenet, frissített lista; lemondás megerősítő kérdéssel; érvénytelen hivatkozás → üzenet + „Új hivatkozás kérése”
- [X] T027 [US2] `M/src/app/(tabs)/my-bookings.tsx`: mentett foglalások listája (megnyitás, eltávolítás, „Összes törlése” megerősítéssel), hivatkozás beillesztése mező (`parseAppLink` → navigálás; érvénytelen → hiba), hivatkozás „Új kezelő hivatkozás kérése”-re
- [X] T028 [US2] `M/src/app/bookings/manage-request.tsx`: e-mail cím → API → mindig ugyanaz a semleges üzenet; 429 → „túl sok kérés”
- [X] T029 [P] [US2] Képernyőtesztek: `M/__tests__/manage.test.tsx` (módosítás siker/ütközés, lemondás csak megerősítés után, érvénytelen hivatkozás), `M/__tests__/myBookings.test.tsx` (beillesztés, törlés)

## Phase 5: User Story 3 – Ajánlás (P2)

- [X] T030 [US3] `M/src/app/(tabs)/recommendations.tsx`: kategória, `SettlementInput`, `CalendarPicker`-es „ettől/eddig”, keresés → `/api/recommendations/nearby`; mezőhibák; „Nincs találat” csak keresés után; találat (szakember, cím, szolgáltatás, időpont, távolság) → `/book`
- [X] T031 [P] [US3] `M/__tests__/recommendations.test.tsx` (mezőhibák megjelenítése, találat → foglalási út) és `M/__tests__/calendar.test.tsx` (hónapváltás, kiválasztás)

## Phase 6: User Story 4 – Vélemények (P3)

- [X] T032 [US4] `M/src/app/providers/[id]/review.tsx`: becenév, csillag (1–5), szöveg, e-mail; validáció; beküldés → semleges üzenet; 400 → mezőhibák; 503 → nem elérhető
- [X] T033 [US4] `M/src/app/reviews/confirm.tsx`: megerősítés gomb → eredmény (közzétéve / nem erősíthető meg), vissza az adatlapra
- [X] T034 [P] [US4] `M/__tests__/review.test.tsx` (mezőhibák, semleges üzenet)

## Phase 7: User Story 5 – Ugyanaz telefonon és böngészőben (P2)

- [X] T035 [US5] Reszponzív elrendezés és akadálymentesség átnézése: `Screen` max szélesség weben, minden `Pressable`/`TextInput` `accessibilityRole`/`accessibilityLabel`, betűnagyítás tördelés; webes billentyűzetes elérés (Pressable fókuszálható)
- [X] T036 [US5] Webes export ellenőrzése: `cd mobile; npx expo export --platform web` hiba nélkül; a `/bookings/manage?id&token` útvonal közvetlen megnyitása működik (single output + dev szerver)

## Phase 8: Polish & Cross-Cutting

- [X] T037 [P] `.github/workflows/ci.yml`: új `mobile` job (Node LTS, `npm ci`, `npm run typecheck`, `npm test -- --ci`, `npx expo export --platform web`)
- [X] T038 [P] Dokumentáció: `mobile/README.md` (indítás webre/Expo Go-ra, `EXPO_PUBLIC_API_URL`, emulátor-cím), gyökér `README.md` (páciensalkalmazás szakasz, `BOOKING_APP_BASE_URL`), `CLAUDE.md` (mobile/ mappa, parancsok, buktatók), `KODFELDERITES_ES_HIANYLISTA.md` 8. szakasz (Expo kész)
- [X] T039 Teljes ellenőrzés: `cd mobile; npm run typecheck; npm test; npx expo export --platform web`; `cd backend; .\mvnw.cmd test` Dockerrel (kihagyott Testcontainers-teszt nem fogadható el zöldként); `node --test backend/src/test/js/provider-map.test.js`
- [X] T040 Kézi ellenőrzés a `quickstart.md` szerint (dev backend + `expo start --web`, Mailpit); ha a natív futtatás (Expo Go) nem elérhető a környezetben, ezt jelezni kell — 2026-12-17: web (headless Chrome, valódi kattintásokkal) 1–11. lépés OK; natív (Expo Go/emulátor) ebben a környezetben nem volt futtatható, kézi próbát igényel

## Dependencies & Execution Order

- Setup (T001–T003) → Foundational (T004–T019) → US1 (T020–T024) → US2 (T025–T029) → US3 / US4 / US5 párhuzamosan → Polish.
- Backend (T004–T012) és kliens alapok (T013–T019) egymástól függetlenek; T005 előtt T004, T008 előtt T007, T010 előtt T009.
- US2 a US1 foglalási útját használja a kézi próbához, de a képernyők önállóan tesztelhetők.

## Parallel Example

```text
T004, T006, T013, T015, T016, T017 párhuzamosan (külön fájlok)
T024, T029, T031, T034 képernyőtesztek a saját képernyőjük után párhuzamosan
```

## Implementation Strategy

MVP = Phase 1–3 (keresés + foglalás webről). Utána US2 (megerősítés/kezelés) zárja a teljes páciensfolyamatot; US3–US5 bővítés; a Polish fázis a CI-t és a dokumentációt hozza.

## Phase 9: Convergence

- [X] T041 Az adatlap-API (`provider/web/PublicProviderView.java`, `GET /api/providers/{id}`) adja ki a `bookingEnabled` mezőt (`booking.guest-bookings.enabled`), a szerződésbe (`contracts/public-api-additions.yaml`) és a `OpenApiContractTest`-be is; a `M/src/app/providers/[id].tsx` kikapcsolt állapotban a foglalás és a „Vélemény írása” helyett „Az online foglalás jelenleg nem érhető el…” üzenetet mutat (időpontok tájékoztató jelleggel), képernyőteszttel per Edge Cases (levélküldés nincs beállítva), FR-017 (partial)
- [X] T042 A keresőképernyőn (`M/src/app/(tabs)/index.tsx`) „Szolgáltatóknak: rendelő kezelése a weboldalon” hivatkozás a backend `/login` oldalára (`apiBaseUrl()`), külső megnyitással per FR-003 (partial)
