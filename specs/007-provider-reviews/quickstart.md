# Quickstart: Vélemények ellenőrzése helyben

```powershell
docker compose up -d postgres rabbitmq mailpit
cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

1. Legyen egy megerősített vendégfoglalás, amelynek időpontja elmúlt (helyben: `UPDATE booking SET starts_at = now() - interval '1 day', ends_at = now() - interval '23 hours' WHERE guest_email = '...'`).
2. A szakember oldalán küldjön véleményt ugyanazzal az e-mail címmel; a Mailpitben (`http://localhost:8025`) nyissa meg a hivatkozást, és tegye közzé.
3. A vélemény a becenévvel megjelenik, az átlag frissül; ismeretlen e-mail címmel ugyanaz a válasz, de levél nem érkezik.
4. Szolgáltatóként a „Vélemények” oldalon jelentse; kezelőként az `/operator/reviews` oldalon rejtse el.

Tesztek: `.\mvnw.cmd test "-Dtest=ReviewIntegrationTest"`, majd `.\mvnw.cmd test`.
