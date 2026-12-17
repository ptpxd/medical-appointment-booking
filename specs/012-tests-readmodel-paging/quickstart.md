# Quickstart / ellenőrzés: spec 012

1. `docker compose up -d postgres rabbitmq mailpit`
2. `cd backend; .\mvnw.cmd test` – Dockerrel; elvárt: 0 hiba, 0 kihagyás.
3. Kézi próba (`.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`):
   - Portál (`provider@example.test` / `local-dev-only`): új időpont létrehozása → `/recommendations` a rendelő településével és kategóriájával azonnal mutatja.
   - Az időpont lezárása → az ajánlás azonnal nem mutatja.
   - `/provider/bookings`: közelgő/korábbi nézet, lapozás 20 tétel felett (`.\scripts\seed-dev-providers.ps1` után a tesztrendelőkhöz nincs foglalás; foglalást a weben lehet létrehozni).
   - RabbitMQ felület (http://localhost:15672, ha engedélyezett): a `booking.events` sornak van fogyasztója, nem halmozódik.
4. `node --test backend/src/test/js/provider-map.test.js backend/src/test/js/location-picker.test.js`; `cd mobile; npm run typecheck; npx expo lint; npm test` – változatlanul zöld.
