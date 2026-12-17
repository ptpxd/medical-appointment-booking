# Data Model: Páciensalkalmazás (Expo)

Nincs új adatbázistábla vagy migráció. Az alábbiak a gépi felület új/megváltozott nézetei és a kliens saját típusai.

## Backend – nyilvános nézetek

### PublicProviderView (`GET /api/providers`, `GET /api/providers/{id}`)

| Mező | Típus | Megjegyzés |
|---|---|---|
| id | UUID | |
| name | string | `displayName` |
| description | string \| null | |
| publicContact | string \| null | |
| address | string \| null | |
| latitude, longitude | number \| null | koordináta nélkül null |
| rating | `{average: number (1 tizedes), total: int}` \| null | null, ha nincs közzétett vélemény |
| services | `PublicServiceSummary[]` | csak ACTIVE, név szerint |
| photos | `PublicPhoto[]` | listában üres; adatlapon sorrend szerint |
| bookingEnabled | boolean | `booking.guest-bookings.enabled`; false esetén az alkalmazás az időpontokat csak tájékoztatásként mutatja, foglalás és véleményírás nélkül (T041) |

Tilos: `status`, `timeZone`, `ownerUserId`, `settlementId`, `streetAddress`.

**PublicServiceSummary**: `id, name, durationMinutes, categoryId|null, categoryName|null`.
**PublicPhoto**: `id, caption|null, url` (`/providers/{providerId}/photos/{photoId}` – a meglévő nyilvános képvégpont, abszolút URL a kérés alapcímével).

### PublicCategory (`GET /api/categories`)

`id: UUID, name: string` – csak a közzétett szakemberek aktív szolgáltatásaiban előforduló kategóriák, név szerint.

### NearbyRecommendation (`GET /api/recommendations/nearby`)

| Mező | Típus |
|---|---|
| providerId | UUID |
| providerName | string |
| address | string \| null |
| serviceId | UUID |
| serviceName | string |
| slotId | UUID |
| startsAt | OffsetDateTime (Europe/Budapest eltolással) |
| distanceKm | number (1 tizedes) |

Az ajánlási jelölt nem tartalmaz befejezési időt, ezért `endsAt` nincs a válaszban (a foglalási űrlap a szakember időpontlistájából veszi). Validáció: `categoryId` kötelező és létező; `settlement` kötelező, a településlistából feloldható; `from`/`to` `yyyy-MM-dd`, opcionális; `from ≤ to`, legfeljebb 366 nap. Hiba → 400 problem+json `errors[{field,message}]`.

## Backend – beállítás

`booking.email-links.app-base-url` (opcionális, alapból üres). Érvényes: `http(s)://host[:port]` vagy `<scheme>://` alak, lekérdezés és fragmens nélkül. Üresen a levelek változatlanok.

## Kliens

### SavedBooking (AsyncStorage `saved-bookings`)

| Mező | Típus | Szabály |
|---|---|---|
| id | string (UUID) | kulcs; ugyanaz az id felülírja a régit |
| token | string | kezelő jelsor |
| providerName | string | utoljára látott |
| serviceName | string | |
| startsAt | string (ISO) | |
| status | `PENDING_CONFIRMATION` \| `CONFIRMED` \| `CANCELLED` \| `EXPIRED` | |
| savedAt | string (ISO) | rendezés: `startsAt` szerint növekvő, lezárt foglalások a végén |

Mentés: megerősítés után (válasz `manageToken`) és kezelő hivatkozás sikeres megnyitásakor; frissítés: minden sikeres lekérés/módosítás/lemondás után. Törlés: egyenként, „Összes törlése”.

### AppLink (tiszta függvény: `parseAppLink(text)`)

`{kind: 'booking-confirm' | 'booking-manage' | 'review-confirm', id: UUID, token: string}` vagy `null`. Bármely gazdanév/séma elfogadott, az útvonal vége számít (`/bookings/confirm`, `/bookings/manage`, `/reviews/confirm`); `id` UUID-formátumú, `token` nem üres, `[A-Za-z0-9_-]`.

### ApiError

`{status: number, type: 'validation'|'not-found'|'conflict'|'too-many-requests'|'unavailable'|'unauthorized'|'forbidden'|'internal'|'network', title, detail, fieldErrors: Record<string,string>, alternatives: Slot[]}` – a problem+json `type` URN utolsó tagjából; hálózati hibánál `network`.

### BookingDraft (képernyő-állapot)

`providerId, serviceId, slotId, guestName, guestEmail, privacyAccepted, idempotencyKey` – validáció: név 1–120 karakter, e-mail alapformátum, hozzájárulás kötelező (a backend a végső döntő).
