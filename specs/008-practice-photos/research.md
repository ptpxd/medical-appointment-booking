# Research: Rendelőfotók

## D1 – Típusellenőrzés

- **Döntés**: a fájl első bájtjai alapján: JPEG `FF D8 FF`, PNG `89 50 4E 47 0D 0A 1A 0A`, WebP `RIFF????WEBP`. A tárolt és kiszolgált `Content-Type` ebből származik.
- **Indok**: a böngésző által küldött típus és kiterjesztés hamisítható; az SVG (szkriptet tartalmazhat) így eleve kizárt.
- **Alternatíva**: dekódolás és újrakódolás – biztosabb, de a WebP-hez külső könyvtár kellene; a mostani korlát elegendő `nosniff` mellett.

## D2 – Tárolás

- **Döntés**: `booking.uploads.dir/<profileId>/<photoId>.<ext>`; írás ideiglenes fájlba, majd atomi áthelyezés. A metaadat ugyanabban a tranzakcióban kerül az adatbázisba; ha az írás sikertelen, kivétel → visszagörgetés. Törléskor a rekord törlése után a fájl törlése (sikertelen törlés naplózva).
- Az útvonal csak UUID-kből áll, a kliens fájlnevét nem használjuk.

## D3 – Méretkorlát

- `spring.servlet.multipart.max-file-size=5MB`, `max-request-size=6MB`, `server.tomcat.max-swallow-size=10MB`, hogy a túllépésnél a böngésző választ kapjon. A `MaxUploadSizeExceededException`-t egy `@ControllerAdvice` magyar üzenettel a fotóoldalra irányítja.

## D4 – Kiszolgálás

- Nyilvános: `/providers/{providerId}/photos/{photoId}` csak közzétett profilnál; a szakember előnézete `/provider/photos/{photoId}/image` (tulajdonos-ellenőrzés).
- Fejlécek: `Content-Type` az adatbázisból, `X-Content-Type-Options: nosniff`, `Cache-Control: public, max-age=86400`, `Content-Disposition: inline`.
