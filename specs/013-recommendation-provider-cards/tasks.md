# Tasks: Ajánlás rendelőnként csoportosítva

**Input**: `specs/013-recommendation-provider-cards/` (spec, plan, research, data-model, contracts)
**Tests**: a spec kéri (SC-001, SC-004) – minden történethez tartozik teszt.

## Phase 1: Setup

- [X] T001 `.specify/feature.json` → `specs/013-recommendation-provider-cards` (nincs új függőség, nincs migráció)

## Phase 2: Foundational

- [X] T002 `backend/src/main/java/hu/medicalappointment/booking/recommendation/application/NearbyRecommendations.java`: `record ProviderRecommendation(ProviderProfile provider, double distanceKm, List<Result> slots, int totalSlots)`, `SLOTS_PER_PROVIDER = 3`, `findByProvider(categoryId, settlement, from, to, radiusKm)` – a `find` eredményét rendelőnként csoportosítja (legfeljebb 3 legkorábbi időpont, kezdés szerint), rendezés: távolság → első időpont kezdése → rendelőazonosító; magyar Javadoc
- [X] T003 Egységteszt `backend/src/test/java/hu/medicalappointment/booking/recommendation/application/NearbyRecommendationsGroupingTest.java`: 10 időpontos rendelő → 1 csoport 3 időponttal és `totalSlots = 10`; két rendelő távolság szerint; azonos távolságnál a korábbi első időpont előbb; teljes holtversenyben rendelőazonosító; több szolgáltatás egy rendelőnél egy csoportban; üres eredmény

## Phase 3: User Story 1 – Áttekinthető ajánlás a weben (P1)

**Independent Test**: két rendelő, az egyiknek 10 időpontja; az ajánlóoldal két kártyát mutat legfeljebb 3 időponttal, a közelebbi elöl.

- [X] T004 [US1] `recommendation/web/RecommendationViewController.java`: `nearby.findByProvider(...)` a `recommendations` modellattribútumba
- [X] T005 [US1] `templates/recommendations/index.html`: rendelőnként egy kártya – név (adatlapra, a legkorábbi időpont szolgáltatásával), cím, távolság; időpontgombok (`/providers/{id}?serviceId&day&slotId`, a gomb szövege a nap és az óra, alatta a szolgáltatás neve); „Összes időpont (N)” hivatkozás, ha `totalSlots > slots.size()`; a rendezést leíró szöveg frissítése („rendelőnként a legkorábbi 3 szabad időpont”); csak `th:text`
- [X] T006 [US1] `static/css/application.css`: `.slot-links` (sorba törő időpontgombok), `.slot-link` (gombszerű hivatkozás, a szolgáltatásnév kisebb betűvel)
- [X] T007 [US1] `provider/web/PublicProviderViewController.java`: opcionális `slotId` paraméter – ha a kiválasztott szolgáltatás szabad időpontjai közt van és nincs `day`, a nap az időpont napja; `preselectedSlotId` a modellben, ha az időpont a megjelenített napon van, egyébként `calendar.firstSlotId`; `templates/providers/detail.html` a rádiógombnál ezt használja
- [X] T008 [US1] Tesztek: `RecommendationViewControllerTest` igazítása a `findByProvider`-hoz (mock); új integrációs teszt `backend/src/test/java/hu/medicalappointment/booking/recommendation/web/RecommendationPageIntegrationTest.java` – két rendelő (egyiknek 5 időpont): az oldalon 2 kártya, a közelebbi elöl, 3 + 1 időpontgomb, „Összes időpont (5)”; az időpontgomb hivatkozása `slotId`-t és `day`-t tartalmaz; az adatlap ezzel a hivatkozással az adott időpontot jelöli be (`checked`); érvénytelen `slotId` mellett az oldal 200 és a nap első időpontja van bejelölve

## Phase 4: User Story 3 – Csoportosított gépi felület (P2)

- [X] T009 [US3] `recommendation/web/RecommendationController.java`: `GET /api/recommendations/nearby/providers` → `List<NearbyProviderRecommendation(providerId, providerName, address, BigDecimal distanceKm, int totalSlots, List<RecommendedSlot(slotId, serviceId, serviceName, OffsetDateTime startsAt)>)>`; a régi `/nearby` változatlan
- [X] T010 [US3] `identity/infrastructure/SecurityConfiguration.java`: az új útvonal a `SESSIONLESS_API` és a `permitAll` listában
- [X] T011 [US3] Tesztek: `RecommendationControllerIntegrationTest` – új eset: két rendelő, csoportosított válasz alakja és sorrendje, legfeljebb 3 időpont, `totalSlots`; hibás kérés → 400 problem+json mezőhibákkal; a régi `/nearby` ugyanazon adatra továbbra is időpontonként listáz; `OpenApiContractTest` – a `NearbyProviderRecommendation` és `RecommendedSlot` mezői egyeznek a `contracts/nearby-providers.yaml`-lal

## Phase 5: User Story 2 – Páciensalkalmazás (P1)

- [X] T012 [US2] `mobile/src/api/types.ts` (`NearbyProviderRecommendation`, `RecommendedSlot`) és `mobile/src/api/endpoints.ts` (`nearbyProviderRecommendations`)
- [X] T013 [US2] `mobile/src/app/(tabs)/recommendations.tsx`: rendelőkártyák – név (adatlapra: `/providers/[id]`), cím, távolság, időpontgombok (foglalásra: `/book` `providerId`, `serviceId`, `slotId`), „Összes időpont (N)” az adatlapra, ha `totalSlots > slots.length`; akadálymentes címkék magyarul
- [X] T014 [US2] `mobile/__tests__/recommendations.test.tsx` igazítása: csoportosított válasz → kártyák; időpontra koppintás → `router.push` a foglalásra; névre koppintás → adatlap; „Összes időpont” csak több időpont esetén

## Phase 6: Polish

- [X] T015 Dokumentáció: README (ajánlás rendelőnként, új gépi végpont a táblában), CLAUDE.md (`recommendation` sor), `mobile/README.md` ha említi az ajánlás alakját
- [X] T016 Teljes ellenőrzés: `mvnw test` Dockerrel (0 kihagyás), JS-tesztek, mobil typecheck/lint/test; kézi próba (web és gépi végpont) külön adatbázissal a 8090-es porton

## Dependencies

- T002 → T003, T004–T005, T009; T007 független; T009 → T012 → T013 → T014; T015–T016 a végén.
- US1 és US3 a T002 után párhuzamosan haladhat; US2 az US3 végpontjától függ.

## Implementation Strategy

MVP: Phase 2 + US1 (a weben javul a bejelentett hiba). Ezután US3 + US2 (alkalmazás), végül dokumentáció és teljes ellenőrzés.
