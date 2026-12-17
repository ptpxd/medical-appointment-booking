# Tasks: Pontos rendelőhely és naptáras időpontválasztó

**Input**: [spec.md](spec.md), [plan.md](plan.md)

## Phase 1: Setup

- [X] T001 Fiktív nevek és utcák a tesztrendelőknek: `scripts/seed-dev-providers.sql` (FR-008)

## Phase 2: User Story 1 – Pontos hely megjelölése (P1)

- [X] T002 [US1] `V18__provider_location_precise.sql`: `location_precise boolean NOT NULL DEFAULT false`; `ProviderProfile`: mező, `isLocationPrecise()`, `pinpoint(lat, lng)`; a `locate(...)` a pontosságot törli
- [X] T003 [US1] `ProviderPortalViewController`: `ProfileForm` `latitude`/`longitude` mezői; jelölővel → 25 km-es ellenőrzés (`AppointmentRanker.distanceKm`) → `pinpoint`; túl messze → „A megjelölt hely túl messze van a kiválasztott településtől (legfeljebb 25 km).”, a profil nem változik; jelölő nélkül → település középpontja
- [X] T004 [US1] `profile-edit.html` + `static/js/location-picker.js`: Leaflet-térkép (pontos helynél jelölő, egyébként település vagy országnézet), kattintás/húzás → rejtett mezők, „Jelölő törlése” gomb, magyarázó szöveg; JS nélkül a mezők változatlanok
- [X] T005 [US1] Tesztek: portál-kontrollerteszt (mentés jelölővel, túl messze, jelölő nélkül), integráció a `location_precise` oszlopra (Testcontainers)

## Phase 3: User Story 2 – Pontosság megjelenítése (P1)

- [X] T006 [US2] `map.html` + `provider-map.js`: `data-precise`; pontos → jelölő, 17-es nagyítás; közelítő → kör (1,5 km), 13-as nagyítás, magyarázó szöveg; `provider-map.test.js` bővítése
- [X] T007 [US2] `PublicProviderView.locationPrecise` + szerződés + `OpenApiContractTest` + `PatientAppApiIntegrationTest`; app: `PublicProvider.locationPrecise`, `domain/map.ts` `addressSearchUrl`, adatlap gomb („Megnyitás térképen” / „Cím keresése a térképen”) + teszt

## Phase 4: User Story 3 – Naptáras időpontválasztó (P1)

- [X] T008 [US3] Web: `provider/web/SlotCalendar.java` (hónaprács hétfői kezdéssel, napi darabszám, kiválasztott nap, előző/következő hónap a szabad időpontok tartományán belül, óránkénti csoportok) + `SlotCalendarTest`
- [X] T009 [US3] Web: `PublicProviderViewController.detail` `day`/`month` paraméterekkel, `detail.html` naptár (hivatkozások, felolvasható címkék) és a kiválasztott nap óránkénti rádiógombjai; CSS; kontrollerteszt
- [X] T010 [US3] App: `components/SlotCalendar.tsx` (napi szám, kiválasztott nap, óránkénti csoportok, csak olvasható mód), `format.ts` segédfüggvények; csere az adatlapon, a `BookingForm`-ban és a `ManageBooking`-ban; Jest-tesztek (`slotCalendar.test.tsx`, a meglévő képernyőtesztek igazítása)

## Phase 5: Polish

- [X] T011 Dokumentáció: README (helyjelölés, naptár), `CLAUDE.md` (hely pontossága), hiánylista
- [X] T012 Teljes ellenőrzés: `mvnw test` Dockerrel (0 kihagyás), `node --test` térképteszt, mobil typecheck/lint/test/export; kézi próba böngészőben (portál jelölő → nyilvános térkép; naptár weben és az alkalmazásban)
