# Data Model: Ajánlás rendelőnként csoportosítva

Nincs sémaváltozás. Új, nem tárolt (számolt) értékobjektumok:

## ProviderRecommendation (alkalmazásréteg)

| Mező | Típus | Szabály |
|---|---|---|
| provider | ProviderProfile | közzétett rendelő |
| distanceKm | double | a választott település középpontjától, légvonalban; rendelőn belül azonos |
| slots | List<Result> | 1–3 elem, kezdés szerint növekvő; a `Result` a meglévő `NearbyRecommendations.Result` |
| totalSlots | int | a rendelő feltételeknek megfelelő összes szabad időpontja (≥ slots.size()) |

Rendezés: `distanceKm` ↑, `slots[0].startsAt` ↑, `provider.id` ↑.

## NearbyProviderRecommendation (gépi válasz)

Lásd [contracts/nearby-providers.yaml](contracts/nearby-providers.yaml): `providerId`, `providerName`, `address`, `distanceKm` (1 tizedes), `totalSlots`, `slots[]` (`slotId`, `serviceId`, `serviceName`, `startsAt`).
