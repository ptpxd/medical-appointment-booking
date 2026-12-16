# Quickstart: Rendelőfotók ellenőrzése helyben

```powershell
docker compose up -d postgres rabbitmq mailpit
cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

1. Szolgáltatóként nyissa meg a **Profil és rendelő → Fotók** oldalt, töltsön fel egy JPEG-et képaláírással.
2. Próbáljon feltölteni egy `.jpg`-re átnevezett szövegfájlt és egy 5 MB-nál nagyobb képet: mindkettő magyar hibaüzenetet ad.
3. Rendezze át és törölje a képeket; a nyilvános oldalon (`/providers/{id}`) a galéria a sorrendet követi.
4. A képek a `backend/data/uploads` mappában vannak (beállítható: `BOOKING_UPLOADS_DIR`).

Tesztek: `.\mvnw.cmd test "-Dtest=ProviderPhotoIntegrationTest"`, majd `.\mvnw.cmd test`.
