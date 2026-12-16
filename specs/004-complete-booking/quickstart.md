# Ellenőrzési útmutató

## Előfeltételek

Java 21, Maven Wrapper, működő Docker és Docker Compose; integrációs környezetben PostgreSQL és RabbitMQ. Külső levelezési szolgáltatás csak tesztcímekkel és megfelelő jogosultsággal használható. A dev fiókokat éles környezetben nem szabad használni.

## Indítás és tesztek

```powershell
docker compose up -d postgres rabbitmq
Set-Location backend
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

A parancsok a megvalósítás után értelmezendők; kihagyott teszt nem sikeres integrációs ellenőrzés. Éles fiókkezelés és SMTP-konfiguráció részleteit a kész implementáció README-je tartalmazza.

### 2026-12-16-i alapállapot

A Java 21 (Temurin 21.0.12) rendelkezésre áll. A `backend` könyvtárban futtatott `.\mvnw.cmd --offline test` eredménye 45 teszt, 0 hiba és 2 kihagyás; a Docker démon nem volt elérhető, ezért a concurrency és a fejlesztői belépés integrációs tesztje kimaradt. Helyben figyelő PostgreSQL-t vagy RabbitMQ-t sem találtunk. Ez az alapállapot nem igazolja az új követelményeket és nem helyettesíti a valós adatbázisos migrációs és versenyteszteket.

A később elindított Docker Desktop 29.7.2 esetén a meglévő Testcontainers 1.20.6 a `-Dapi.version=1.44` Maven-opcióval csatlakozott. A V6 migráció és a zárolás PostgreSQL 17-tel ellenőrizve. A helyi ellenőrzésben a Ryuk kikapcsolt állapotban futott; ilyen esetben ellenőrizni kell a tesztkonténerek eltávolítását.

A térkép regressziós tesztjei a projekt gyökeréből `node --test backend\src\test\js\provider-map.test.js` paranccsal futtathatók. A `backend\src\test\js\provider-map.browser.html` helyi Chrome-böngészőben is ellenőrzi a DOM-ba kerülő címet és a csempehiba visszajelzését; siker esetén `PASS` jelenik meg. A teszt a külső térképszolgáltatást helyettesíti, nem bizonyítja annak elérhetőségét.

A legutóbbi teljes Maven-futás a V11 migrációval Java 21-gyel, PostgreSQL 17 és RabbitMQ tesztkonténerekkel 99 tesztet futtatott, 0 hibával és 0 kihagyással. A routinghiba, újrapróbálás, visszaigazolás és párhuzamos publikálók is ellenőrizve lettek. Az elkülönített `BackupRestoreIntegrationTest` külön PostgreSQL 17 adatbázisba állított vissza tesztfelhasználókat, szolgáltatót, valamint aktív és lemondott, kapcsolódó foglalásokat. Elkülönített helyi SMTP-szerverrel levélátadás is ellenőrzött; ez nem helyettesíti a tényleges külső levelező kipróbálását. A tesztcsomag nem igazolja önmagában a felhasználói használhatóságot, a teljesítménycélt vagy az éles üzem jóváhagyását; az üzemeltető saját környezetében is rendszeresen próbáljon visszaállítást.

### MVP-teljesítménypróba

2026-12-16-án a külön indítható `SearchPerformanceCheck` valós, helyi HTTP-kapcsolaton és PostgreSQL 17 tesztkonténerrel, 10 szolgáltatóval és 50 jövőbeli slottal, végpontonként 10 bemelegítő és 100 egymás utáni kéréssel mért. A 95. percentilis keresésnél **14,62 ms**, ajánlásnál **13,36 ms** volt; mindkettő 1000 ms alatt. A próba nem tartalmaz külső térképcsempét, párhuzamos keresési terhelést vagy éles hálózati késleltetést; ezekre nem általánosítható.

Újrafuttatás a `backend` könyvtárból: `.\mvnw.cmd "-Dtest=SearchPerformanceCheck" test`. A helyi Docker Desktop/Testcontainers kombináción a fenti `-Dapi.version=1.44` és Ryuk-beállítás is szükséges lehet. A mérés külön teszt, nem része az alapértelmezett Maven-csomagnak.

### Böngészős ellenőrzés

2026-12-16-án Chrome headless, helyi alkalmazás és PostgreSQL tesztadatbázis mellett 360, 768 és 1280 px szélességen sikerült a bejelentkezés, kijelentkezés, a billentyűzetes regisztráció, jelszó-visszaállítás kérése és befejezése, keresés, foglalás, visszaigazolás és pácienslemondás. A szolgáltatói jogosultság kérelme és kezelői jóváhagyása, a profil mentése, visszavonása és közzététele, meglévő szolgáltatás mentése, új szolgáltatás létrehozása, időpont létrehozása, módosítása és lezárása, valamint szolgáltatói lemondás ugyancsak sikerült mindhárom nézetben; a vizsgált oldalakon vízszintes túlcsordulás nem volt. A teszt az adatbázisban is ellenőrizte a három új fiókot, három jóváhagyott szolgáltatói szerepet, a hat lemondott foglalást, a három új szolgáltatást, a három módosított és lezárt időpontot, a felhasznált tokeneket és az új jelszólenyomatokat, valamint a közzétett profilt. A visszaállító hivatkozások a tesztben készültek, nem valódi SMTP-kézbesítéssel érkeztek. Ez nem teljes akadálymentességi audit vagy valódi résztvevős használhatósági vizsgálat, ezért az SC-007 továbbra sem igazolt.

Újrafuttatás Node.js 22+ és Chrome mellett a `backend` könyvtárból:

```powershell
$env:CHROME_BIN="C:\Program Files\Google\Chrome\Application\chrome.exe"
.\mvnw.cmd "-Dtest=BrowserJourneyCheck" test
```

Ez a külön teszt nem része az alapértelmezett Maven-csomagnak; Docker/Testcontainers is szükséges.

## Elfogadási ellenőrzések

1. Hozzon létre két szolgáltatót, szolgáltatást és jövőbeli slotokat. Keressen hely és idő szerint; minden találat a megfelelő tulajdonosra és tényleges időpontra mutasson.
2. Küldjön 100 párhuzamos foglalási kérést ugyanarra a slotra: legfeljebb egy aktív foglalás legyen, a többire konfliktus/alternatíva érkezzen. Ismételje azonos és eltérő tartalommal ugyanazt a kérelemazonosítót.
3. Mondja le a foglalást páciensként, foglalja újra másik pácienssel, majd mondja le szolgáltatóként; a történet és értesítés állapota maradjon ellenőrizhető.
4. Ellenőrizze a szerepkörök, idegen foglalások, inaktív fiókok és a térképes felugróablakban szereplő felhasználói tartalom biztonságát.
5. Tesztelje az üzenetközvetítő/levezelő ideiglenes kiesését és helyreállását; ellenőrizze a függő és sikertelen eseményeket, a duplikációt és a szolgáltató által visszaigazolt kézbesítési állapotot.
6. Végezzen 360/768/1280 px és billentyűzetes használhatósági, DST-, p95- és mentés-visszaállítási próbát. A pontos elvárt eredményeket lásd [spec.md](spec.md) és [flows.md](contracts/flows.md).
