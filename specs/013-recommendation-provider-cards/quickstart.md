# Quickstart: Ajánlás rendelőnként csoportosítva

## Előfeltételek

```powershell
docker compose up -d postgres rabbitmq mailpit
.\scripts\seed-dev-providers.ps1
cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

## Ellenőrzés

1. **Web**: http://localhost:8080/recommendations → Belgyógyászat, Debrecen, „Ajánlások megtekintése”.
   - Várt: rendelőnként egy kártya, legfeljebb 3 időpontgombbal, távolság szerint; „Összes időpont” hivatkozás, ha több van.
   - Időpontgomb → az adatlapon az adott nap és az adott időpont be van jelölve.
2. **Gépi felület**: `GET /api/recommendations/nearby/providers?categoryId=<id>&settlement=Debrecen` → [contracts/nearby-providers.yaml](contracts/nearby-providers.yaml) szerinti tömb; a `/api/recommendations/nearby` válasza változatlan.
3. **Alkalmazás**: `cd mobile; npx expo start --web` → Ajánlások lap: rendelőkártyák; időpontra koppintva a foglalási képernyő az adott időponttal.

## Automatikus ellenőrzés

```powershell
cd backend; .\mvnw.cmd test        # Dockerrel, 0 kihagyás
cd mobile; npm run typecheck; npx expo lint; npm test
```
