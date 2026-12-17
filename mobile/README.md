# Időpontfoglaló – páciensalkalmazás (Expo)

Egy kódbázis három platformra: **web**, **Android**, **iOS**. Expo (React Native, expo-router, TypeScript), a backend
publikus, fiók nélküli REST API-ját használja (spec 009 és 010). A szolgáltatói és kezelői portál továbbra is a
backend Thymeleaf-felülete.

Tudás: keresés és szakember-adatlap (szabad időpontok, vélemények, fotók, térképhivatkozás), vendégfoglalás
e-mailes megerősítéssel, foglalás kezelése (módosítás, lemondás), Foglalásaim (az eszközön tárolt kezelő
hivatkozások), ajánlás település és időszak szerint, vélemény írása és megerősítése.

## Indítás

Előfeltétel: Node.js 20+ és a futó backend (`cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`).

```powershell
cd mobile
npm install
npx expo start --web        # http://localhost:8081
npx expo start              # Expo Go (QR-kód) vagy emulátor
```

## Backend címe

| Környezet | Alapértelmezett cím | Mikor kell `EXPO_PUBLIC_API_URL` |
|---|---|---|
| Web, iOS-szimulátor | `http://localhost:8080` | – |
| Android-emulátor | `http://10.0.2.2:8080` | – |
| Valódi telefon (Expo Go) | – | mindig: `http://<a gép LAN IP-címe>:8080` |

```powershell
$env:EXPO_PUBLIC_API_URL="http://192.168.1.10:8080"; npx expo start
```

A `.env.example` mintája szerint `.env` fájlban is megadható (a `.env` nincs verziókezelve). Böngészőből a backend csak
a `BOOKING_API_CORS_ALLOWED_ORIGINS` listában szereplő eredetet engedi; a `dev` profil a `http://localhost:8081` és
`http://localhost:19006` címet tartalmazza.

## Levélhivatkozások

Az alkalmazás útvonalai megegyeznek a levelekben lévő hivatkozások útjával (`/bookings/confirm`, `/bookings/manage`,
`/reviews/confirm`). Ha a backendben be van állítva a `BOOKING_APP_BASE_URL` (dev: `http://localhost:8081`), a levél
egy „Megnyitás az alkalmazásban: …” sort is tartalmaz. Telefonon a levélből másolt hivatkozás a **Foglalásaim** fülön
illeszthető be. A natív séma: `idopontfoglalo://`.

## Ellenőrzés

```powershell
npm run typecheck
npx expo lint
npm test
npx expo export --platform web   # statikus webes build a dist/ mappába (egyoldalas, minden útvonal az index.html-re)
```

A webes build kiszolgálásakor minden ismeretlen útvonalat az `index.html`-re kell irányítani, hogy a levélhivatkozások
közvetlenül megnyíljanak.

## Buktatók

- A `@testing-library/react-native` 14-es verziójában a `render` és a `fireEvent.*` Promise-t ad vissza: `await` kell.
- A `jest.mock()` gyárfüggvénye csak `mock` előtagú külső változóra hivatkozhat.
- Az útvonalak a `src/app/` alatt vannak; az útvonalfájlból csak az alapértelmezett export lehet képernyő, a közös
  képernyők a `src/screens/` alatt vannak.
- Az Expo-API-kat a telepített SDK (58) dokumentációja szerint használjuk (lásd `AGENTS.md`), csomagot `npx expo install`
  paranccsal adunk hozzá.
