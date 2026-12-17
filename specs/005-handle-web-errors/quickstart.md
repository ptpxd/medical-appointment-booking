# Ellenőrzési útmutató

Java 21, Docker és a meglévő Maven Wrapper szükséges; a külön böngészőpróbához Node.js 22+ és Chrome is kell.

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot'
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
$env:TESTCONTAINERS_RYUK_DISABLED='true'
$env:TESTCONTAINERS_CHECKS_DISABLE='true'
$env:CHROME_BIN='C:\Program Files\Google\Chrome\Application\chrome.exe'
Set-Location backend
.\mvnw.cmd --offline '-Dapi.version=1.44' '-Dtest=*Test,BrowserJourneyCheck' test
```

2026-12-16: **105 teszt sikeres, 0 hiba, 0 kihagyás**, köztük valós HTTP és Chrome. A HTTP-tesztek a szerepköröket, a tulajdonosi elutasításokat, a CSRF-védelmet, a 404/500 oldalakat és az API 401/403/404/500 válaszait is ellenőrzik. Chrome 360, 768 és 1280 px szélességen ellenőrizte a 403/404 szöveget, a vízszintes túlcsordulás hiányát és a főoldal billentyűzetes elérését.

A parancs a helyi környezet már rendelkezésre álló függőségeit és Docker-image-eit használta; az útvonalakat és a Docker API verzióját szükség szerint módosítani kell. A Ryuk nélküli futtatás után ellenőrizni kell, nem maradtak-e tesztkonténerek.

A gyökérkönyvtárból a térkép JavaScript-regressziója is lefutott:

```powershell
node --test backend\src\test\js\provider-map.test.js
```

Eredmény: **3 teszt sikeres**.
