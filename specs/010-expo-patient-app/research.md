# Research: Páciensalkalmazás (Expo)

## R1 – Egy kódbázis webre és mobilra

- **Decision**: Expo (SDK 58, a `create-expo-app` aktuális sablonja) + expo-router + react-native-web.
- **Rationale**: A felhasználó kifejezett kérése (expo.dev, React Native); az Expo hivatalosan támogatja a webes célplatformot Metro-val, az expo-router fájlalapú útvonalai egyszerre adják a webes URL-eket és a natív deep linkeket.
- **Alternatives**: külön React (web) + RN (mobil) kliens – kétszeres munka; Thymeleaf megtartása a páciensoldalon egyedüli webként – ellentmond a kérésnek.

## R2 – Állapotkezelés és adatlekérés

- **Decision**: React state + egy kis `useAsync` hook; nincs Redux/React Query.
- **Rationale**: Néhány képernyő, egyszerű lekérések; az alkotmány III. elve. A gyorsítótárazás nem követelmény.
- **Alternatives**: TanStack Query – kényelmes, de új függőség és fogalom csekély haszonnal.

## R3 – Foglalásaim tárolása

- **Decision**: `@react-native-async-storage/async-storage` (natívan fájl/SQLite, weben localStorage), egy JSON lista `{id, token, providerName, serviceName, startsAt, status, savedAt}` elemekkel.
- **Rationale**: Minden platformon működik; a kezelő jelsor ugyanolyan érzékeny, mint a levélben lévő hivatkozás, amelyet a páciens maga is megőriz. Törlés egyenként és egyszerre (FR-011).
- **Alternatives**: `expo-secure-store` – weben nem érhető el, két tárolót igényelne.

## R4 – Térkép

- **Decision**: Az adatlapon a cím szövegesen, és „Megnyitás térképen” gomb, amely `https://www.openstreetmap.org/?mlat=…&mlon=…#map=17/…/…` címet nyit (`Linking.openURL`): mobilon a böngészőben/térképalkalmazásban, weben új lapon. Koordináta nélkül a gomb nem jelenik meg.
- **Rationale**: A `react-native-maps` Androidon Google API-kulcsot igényel és weben nem fut; a Leaflet csak weben. A spec megengedi a külső megnyitást (FR-006, Assumptions).
- **Alternatives**: WebView+Leaflet – plusz natív modul és web/natív eltérés.

## R5 – Dátumválasztás „naptárból, óra nélkül”

- **Decision**: Saját `CalendarPicker` komponens (havi rács, magyar hónap- és napnevek, hétfői hétkezdés), tiszta RN – minden platformon azonos.
- **Rationale**: `@react-native-community/datetimepicker` weben nem működik; egy egyszerű havi rács ~100 sor és tesztelhető.

## R6 – Kérésazonosító (idempotencia)

- **Decision**: `expo-crypto` `randomUUID()`; egy foglalási kísérlet (képernyő-példány + kiválasztott slot) egy kulcsot kap, újrapróbálás ugyanazzal megy; slotváltáskor új kulcs.
- **Rationale**: A backend UUID-t vár (`Idempotency-Key`); a dupla érintés és a hálózati újrapróbálás egy foglalást ad (SC-003).

## R7 – Levélbeli hivatkozások az alkalmazásban

- **Decision**: (a) Az alkalmazás útvonalai = a weboldal levél-útvonalai (`/bookings/confirm`, `/bookings/manage`, `/reviews/confirm`, `?id&token`). (b) Opcionális backend-beállítás `booking.email-links.app-base-url` (pl. `idopontfoglalo://` natívhoz vagy `http://localhost:8081` a webes klienshez); ha meg van adva, a levél a webes hivatkozás után „Megnyitás az alkalmazásban: …” sort is tartalmaz, ugyanazzal a jelsorral. (c) Beillesztés: a Foglalásaim képernyőn egy mező bármely, a fenti útvonalak egyikére mutató hivatkozást elfogad (gazdanévtől függetlenül), és a megfelelő képernyőre navigál.
- **Rationale**: Nincs szükség universal link / App Links domain-ellenőrzésre (üzemeltetési feladat lenne); a meglévő webes hivatkozások változatlanok (FR-020).
- **Alternatives**: a webes hivatkozások lecserélése az alkalmazás címére – eltörné a böngészős utat.

## R8 – Ajánlás API település alapján

- **Decision**: A `RecommendationViewController` logikáját (kategória → szolgáltatások, település feloldása, napi időablak, legfeljebb 1 év, közzétett szakember koordinátával, rendezés távolság + idő szerint) `recommendation/application/NearbyRecommendations` szolgáltatásba emeljük; a weboldal és az új `GET /api/recommendations/nearby` ugyanezt hívja. Hibák: ismeretlen település / hiányzó kategória / rossz időszak → `InvalidRequest`-szerű 400 mezőhibával (`categoryId`, `settlement`, `from`/`to`).
- **Rationale**: Nincs duplikált logika (alkotmány III), a web viselkedése változatlan.
- **Alternatives**: a meglévő koordinátás `/api/recommendations` bővítése – keveri a két szerződést.

## R9 – Nyilvános szakembernézet

- **Decision**: `PublicProviderView(id, name, description, publicContact, address, latitude, longitude, rating{average,total}|null, services[{id,name,durationMinutes,categoryId,categoryName}], photos[{id, caption, url}])`; a listában `photos` üres (csak az adatlapon töltjük). A `GET /api/providers` megtartja a `q`, `service`, `latitude/longitude/radiusKm` paramétereket, és új `categoryId`-t kap.
- **Rationale**: FR-007 / SC-005: entitás helyett csak nyilvános mezők (nincs `status`, `timeZone`).
- **Alternatives**: `@JsonIgnore` az entitáson – a webes és belső használatot is érintené, törékeny.

## R10 – API-cím beállítása a kliensen

- **Decision**: `EXPO_PUBLIC_API_URL` környezeti változó; hiányában weben `http://localhost:8080`, Android emulátoron `http://10.0.2.2:8080`, egyébként `http://localhost:8080`. Fizikai eszközhöz a gép LAN-címét kell megadni (README).
- **Rationale**: FR-004, forráskód-módosítás nélkül.

## R11 – Tesztelés

- **Decision**: `jest-expo` preset, `@testing-library/react-native`; a `fetch` és az AsyncStorage mockolva (az AsyncStorage hivatalos jest mockja). CI: új `mobile` job (`npm ci`, `npm run typecheck`, `npm test`, `npx expo export --platform web`).
- **Rationale**: Az Expo ajánlott tesztkörnyezete; a webes export igazolja a webes fordíthatóságot.
