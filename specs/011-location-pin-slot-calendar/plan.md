# Implementation Plan: Pontos rendelőhely és naptáras időpontválasztó

**Branch**: `011-location-pin-slot-calendar` | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

## Summary

1. **Hely**: új `provider_profile.location_precise` oszlop (V18). A portál profiloldalán Leaflet-térkép kattintással/húzással áthelyezhető jelölővel, rejtett `latitude`/`longitude` mezőkkel. A szerver ellenőrzi a 25 km-es távolságot a település középpontjától. A nyilvános térkép (`provider-map.js`) pontos helynél közeli jelölőt, közelítőnél kört és magyarázó szöveget mutat. A `PublicProviderView` `locationPrecise` mezőt kap; az alkalmazás közelítő helynél az OSM címkeresést nyitja meg.
2. **Naptár**: weben szerveroldali havi naptár (`SlotCalendar` segédosztály a `provider/web` alatt, `day`/`month` lekérdezési paraméterek, JavaScript nélkül), a kiválasztott nap óránkénti csoportjai a foglalási űrlap rádiógombjai. Az alkalmazásban új `SlotCalendar` komponens (a `CalendarPicker` `monthGrid`-jét használja), ez váltja a `SlotPicker`-t az adatlapon, a foglalási űrlapon és a módosításnál.
3. **Tesztadat**: fiktív nevek és utcák a seed-szkriptben.

## Technical Context

Java 21 / Spring Boot 3.4.5 / Thymeleaf / Flyway / Leaflet 1.9.4 (webjar); Expo SDK 58 / React Native / Jest + RNTL 14. Időzóna: Europe/Budapest. Nincs új függőség.

## Constitution Check

- Egyszerűség: nincs geokódoló, nincs új könyvtár; a naptárlogika egy-egy tiszta függvény/osztály, egységtesztelve. ✅
- Meglévő minták: Flyway új migráció (V18), a portál kontrollere a meglévő minta szerint; `th:text` mindenhol. ✅
- Látható hiba: túl távoli jelölő → hibaüzenet, a profil változatlan; közelítő hely őszintén jelölve. ✅
- Tesztek: domain/egység (`SlotCalendarTest`, távolságellenőrzés), webes kontrollertesztek, JS-teszt a térképre, Jest a komponensre és képernyőkre; a teljes Docker-es futás. ✅

## Érintett fájlok

- `backend/src/main/resources/db/migration/V18__provider_location_precise.sql`
- `provider/domain/ProviderProfile.java` (`locationPrecise`, `pinpoint`)
- `provider/web/ProviderPortalViewController.java` (`ProfileForm.latitude/longitude`, ellenőrzés)
- `templates/provider/profile-edit.html`, `static/js/location-picker.js`
- `templates/providers/map.html`, `static/js/provider-map.js`, `src/test/js/provider-map.test.js`
- `provider/web/PublicProviderView.java`, `PublicProviderController.java`, szerződés: `specs/010-expo-patient-app/contracts/public-api-additions.yaml`
- `provider/web/SlotCalendar.java`, `PublicProviderViewController.java`, `templates/providers/detail.html`, `static/css/application.css`
- `mobile/src/components/SlotCalendar.tsx`, `mobile/src/domain/format.ts`, `mobile/src/domain/map.ts`, `providers/[id].tsx`, `screens/BookingForm.tsx`, `screens/ManageBooking.tsx`
- `scripts/seed-dev-providers.sql`
