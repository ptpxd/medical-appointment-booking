# Implementation Plan: Ajánlás rendelőnként csoportosítva

**Branch**: `013-recommendation-provider-cards` | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

## Summary

A meglévő, időpontonként rangsorolt ajánlás (`NearbyRecommendations.find`, spec 012) eredményét egy új alkalmazásszintű lépés rendelőnként csoportosítja: rendelőnként a 3 legkorábbi időpontot tartja meg, a csoportokat távolság → legkorábbi időpont → rendelőazonosító szerint rendezi. A webes ajánlóoldal és egy új gépi végpont (`GET /api/recommendations/nearby/providers`) ezt használja; a régi `/api/recommendations/nearby` változatlan. A rendelő adatlapja új, opcionális `slotId` paraméterrel előre kiválasztja az időpontot. A páciensalkalmazás az új végpontra vált, és rendelőkártyákat mutat időpontgombokkal.

## Technical Context

**Language/Version**: Java 21, Spring Boot 3.4.5; TypeScript, Expo SDK 58 (React Native, expo-router)
**Primary Dependencies**: Spring MVC, Thymeleaf; React Native, RNTL 14 / Jest
**Storage**: PostgreSQL 17 – nincs sémaváltozás, nincs új migráció
**Testing**: JUnit 5, AssertJ, MockMvc, Testcontainers; Jest + React Native Testing Library; OpenAPI-mezőellenőrzés (`OpenApiContractTest`)
**Target Platform**: szerver + web/Android/iOS kliens
**Project Type**: moduláris monolit + Expo kliens
**Performance Goals**: nincs új lekérdezés; a csoportosítás memóriában történik a már rangsorolt listán (O(n))
**Constraints**: a régi gépi végpont alakja és rendezése változatlan; a szűrési szabályok (spec 012) változatlanok
**Scale/Scope**: `recommendation` modul (application, web), `provider/web` (adatlap előválasztás), `identity` biztonsági lista, sablonok, CSS, mobil ajánlási képernyő, API-kliens, tesztek, dokumentáció

## Constitution Check

| Elv | Megfelelés |
|---|---|
| I. Olvasható kód | A csoportosítás egyetlen, dokumentált metódus (`NearbyRecommendations.findByProvider`) |
| II. Egyértelmű felelősség | Rangsor: `AppointmentRanker` (változatlan); csoportosítás: `NearbyRecommendations`; megjelenítés: kontrollerek és sablon |
| III. Egyszerűség | Nincs új lekérdezés, tábla, beállítás; a csoportosítás a meglévő eredményből számol |
| IV. Következetesség | Ugyanaz a hibakezelés (`InvalidQueryException` → problem+json), magyar szöveg, `th:text`, a régi végpont mintájára készült DTO |
| V. Tesztelhetőség | Egységteszt a csoportosításra, integrációs teszt a webre és a gépi végpontra, szerződésellenőrzés, mobil képernyőteszt |
| Hibák láthatósága | Érvénytelen előválasztás csendben az alapválasztásra esik vissza (nem hiba: a felhasználó a szabad időpontokat látja) |

Eredmény: PASS.

## Project Structure

### Documentation

```text
specs/013-recommendation-provider-cards/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md, tasks.md
├── contracts/nearby-providers.yaml
└── checklists/requirements.md
```

### Source Code (érintett fájlok)

```text
backend/src/main/java/hu/medicalappointment/booking/
├── recommendation/application/NearbyRecommendations.java   (új: findByProvider, ProviderRecommendation)
├── recommendation/web/RecommendationController.java        (új végpont: /nearby/providers)
├── recommendation/web/RecommendationViewController.java    (csoportosított eredmény a sablonnak)
├── provider/web/PublicProviderViewController.java          (új opcionális slotId előválasztás)
└── identity/infrastructure/SecurityConfiguration.java      (új végpont: nyilvános, munkamenet nélküli)
backend/src/main/resources/
├── templates/recommendations/index.html                    (rendelőkártyák időpontgombokkal)
├── templates/providers/detail.html                         (előválasztott időpont)
└── static/css/application.css                              (időpontgombok)
mobile/src/
├── api/types.ts, api/endpoints.ts                          (NearbyProviderRecommendation, nearbyProviderRecommendations)
└── app/(tabs)/recommendations.tsx                          (rendelőkártyák)
```

## Design

1. **Csoportosítás** (`findByProvider`): meghívja a `find`-ot (validálás, szűrés, rangsor változatlan), majd `LinkedHashMap` szerint rendelőnként gyűjti az időpontokat; a `find` sorrendje miatt rendelőn belül az időpontok kezdés szerint növekvők. Rendelőnként az első 3 marad. A csoportokat explicit rendezi: távolság, első időpont kezdése, rendelő azonosítója (FR-002; a `find` holtversenyben időpont-azonosító szerint rendez, ezért az explicit rendezés kell).
2. **Web**: a kártya címe az adatlapra visz (a legkorábbi időpont szolgáltatásával); minden időpont gomb: `/providers/{id}?serviceId=…&day=yyyy-MM-dd&slotId=…`; ha a rendelőnek 3-nál több szabad időpontja van a feltételeken belül, „Összes időpont” hivatkozás. Ehhez a csoport a teljes darabszámot is hordozza (`totalSlots`).
3. **Adatlap előválasztás**: ha `slotId` a kiválasztott szolgáltatás szabad időpontjai között van és `day` hiányzik, a nap az időpont napja; a sablon az előválasztott időpontot jelöli be, ha az a megjelenített napon van, egyébként a nap első időpontját (meglévő viselkedés).
4. **Gépi végpont**: `GET /api/recommendations/nearby/providers` – bemenet és hibák mint a `/nearby`-nál; válasz: [contracts/nearby-providers.yaml](contracts/nearby-providers.yaml). A biztonsági konfigurációban nyilvános és munkamenet nélküli.
5. **Mobil**: az ajánlási képernyő az új végpontot hívja; kártya: név (adatlapra visz), cím, távolság, időpontgombok (foglalásra visznek), „Összes időpont” ha `totalSlots > slots.length`.
