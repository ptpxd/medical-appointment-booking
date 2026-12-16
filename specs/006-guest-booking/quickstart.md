# Quickstart: Vendégfoglalás ellenőrzése helyben

```powershell
docker compose up -d postgres rabbitmq mailpit
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

A `dev` profil bekapcsolja a vendégfoglalást, a Mailpitet (`localhost:1025`) és egy csak helyi HMAC-kulcsot.

1. Szolgáltatóként (`provider@example.test` / `local-dev-only`) legyen közzétett profil, szolgáltatás és jövőbeli időpont.
2. Jelentkezzen ki, nyissa meg a szakember oldalát, válasszon időpontot, adja meg nevét és e-mail címét, fogadja el az adatkezelést.
3. Nyissa meg a Mailpitet: `http://localhost:8025`; a levélben kattintson a megerősítő hivatkozásra, majd a „Foglalás megerősítése” gombra.
4. A kezelő oldalon mondja le a foglalást; az időpont újra megjelenik a szakember oldalán.
5. Lejárat: kérjen foglalást, ne erősítse meg; 30 perc (vagy `BOOKING_GUEST_HOLD_MINUTES=1` mellett 1–2 perc) után az időpont újra foglalható.
6. `http://localhost:8080/bookings/manage-request`: ismert és ismeretlen e-mail címre ugyanaz a válasz; levél csak ismertre érkezik.

Tesztek:

```powershell
cd backend
.\mvnw.cmd test "-Dtest=GuestBookingIntegrationTest,GuestBookingViewControllerTest,EmailLinkSignerTest"
.\mvnw.cmd test
```
