# Quickstart: Mobilkliens-képes publikus felület és időpont-módosítás

## Előfeltételek

- Docker fut (a Testcontainers-tesztekhez és a helyi PostgreSQL/RabbitMQ/Mailpit-hez).
- `docker compose up -d postgres rabbitmq mailpit`
- `cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`
- A dev szolgáltatóval (`provider@example.test` / `local-dev-only`) van közzétett profil, szolgáltatás és legalább két jövőbeli szabad időpont.

## Automatikus ellenőrzés

```powershell
cd backend; .\mvnw.cmd test
```

Várt eredmény: minden teszt zöld, köztük `GuestBookingApiIntegrationTest`, `BookingRescheduleIntegrationTest` (párhuzamosság is), `ApiProblemIntegrationTest` és `ReviewApiIntegrationTest`. **Ha a kimenetben a Testcontainers-tesztek „skipped” állapotúak, a Docker nem futott, és az ellenőrzés nem tekinthető sikeresnek.**

## Kézi forgatókönyv (gépi felület)

A Windows-os `curl` ékezetkezelése miatt a kérések ékezet nélküli nevet használnak (lásd CLAUDE.md).

1. Szolgáltatások: `GET /api/providers/{providerId}/services` → a `serviceId` kiolvasása.
2. Szabad időpontok: `GET /api/providers/{providerId}/availability?serviceId=…` → két slot-azonosító (A, B).
3. Foglalás: `POST /api/guest-bookings` `Idempotency-Key: <uuid>` fejléccel és `{"availabilitySlotId":"A","guestName":"Teszt Elek","guestEmail":"elek@example.test","privacyAccepted":true}` törzzsel → **202**, `status = PENDING_CONFIRMATION`. Ugyanaz újra → 202, ugyanaz a `bookingId`.
4. Mailpit (http://localhost:8025): a megerősítő levélből kiolvasható az `id` és a `token`.
5. Megerősítés: `POST /api/guest-bookings/{id}/confirm` `X-Link-Token: <token>` fejléccel → **200**, a válaszban `manageToken` van.
6. Lekérés: `GET /api/guest-bookings/{id}` `X-Link-Token: <manageToken>` fejléccel → **200**, `reschedulable = true`.
7. Módosítás: `POST /api/guest-bookings/{id}/reschedule` `{"availabilitySlotId":"B"}` törzzsel → **200**, `startsAt` = B, `previousStartsAt` = A. A slot újra szabad (2. lépés), és a Mailpitben megjelenik az „Időpontja módosult” levél.
8. Ütközés: egy másik vendégként lefoglalni A-t, majd az első foglalást A-ra módosítani → **409** `application/problem+json`, `type = urn:idopontfoglalo:problem:conflict`, `alternatives` mezővel. Az eredeti foglalás B-n marad.
9. Hibás bemenet: `POST /api/guest-bookings` üres névvel és `rossz-email` címmel → **400**, `errors` két elemmel (`guestName`, `guestEmail`).
10. Hamis jelsor: `GET /api/guest-bookings/{id}` `X-Link-Token: x` fejléccel → **404** problem+json, adat nélkül.
11. Lemondás: `DELETE /api/guest-bookings/{id}` → **200**, `status = CANCELLED`.
12. Vélemények: `GET /api/providers/{providerId}/reviews` → `average`, `total`, `reviews` (e-mail cím nincs benne).

## Kézi forgatókönyv (weboldal)

1. Foglalás és megerősítés a weboldalon, majd a kezelő hivatkozás megnyitása.
2. Az „Időpont módosítása” szakaszban egy másik időpont kiválasztása → sikerüzenet, az összefoglaló az új időpontot és a „Korábbi időpont” sort mutatja.
3. Szolgáltatóként a Foglalások listában az új időpont látszik.

## CORS

Dev profilban `Origin: http://localhost:8081` fejléccel a `GET /api/providers` válasza tartalmazza az `Access-Control-Allow-Origin: http://localhost:8081` fejlécet; ismeretlen eredetnél a kérés **403**-at kap, `Access-Control-Allow-Origin` fejléc nélkül.
