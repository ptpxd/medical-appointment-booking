# Research: Frontend és foglalási élmény

## Döntések

### 1. A meglévő szerveroldali webalkalmazás bővítése külön frontend helyett

- **Döntés**: A felület Spring MVC és Thymeleaf használatával, a backend alkalmazáson belül készül el.
- **Indoklás**: A `backend/pom.xml` már tartalmazza a Spring MVC és Thymeleaf függőségeket; a `backend/src/main/resources/templates/` és `static/` könyvtárakban vannak meglévő oldalak, CSS és térkép JavaScript. A felhasználó egy működő felületet kér, nem új kliensalkalmazást.
- **Alternatíva**: Külön SPA vagy új frontend projekt. Elvetve, mert fölösleges második buildet, adatátadási réteget és jogosultsági konfigurációt adna a jelenlegi egyszerűbb megoldás helyett.

### 2. A meglévő alkalmazási szolgáltatások maradnak az üzleti műveletek forrásai

- **Döntés**: A webes formok a meglévő foglalási, profil-, szolgáltatás- és elérhetőség-kezelési szolgáltatásokat hívják; üzleti szabály nem kerül a sablonokba vagy kliensoldalra.
- **Indoklás**: A `CreateBookingService` tranzakcióban ellenőrzi a slot foglalhatóságát, kezeli az idempotenciát és a konfliktus alternatíváit. Hasonlóan létezik profil-, katalógus- és elérhetőség-kezelési alkalmazási szolgáltatás.
- **Alternatíva**: A már létező REST-vezérlők üzleti logikájának megismétlése külön MVC vezérlőkben. Elvetve a párhuzamos logika és eltérő hibakezelés elkerülésére.

### 3. Nyilvános, csak olvasó szolgáltatási adatlekérdezés a meglévő katalógusmodulban

- **Döntés**: A látogatói keresés csak közzétett szolgáltatóhoz tartozó szolgáltatásokat mutathat. A hiányzó publikus olvasási útvonalat a catalog modulban kell megoldani, a tulajdonosi írási művelet elkülönítésével.
- **Indoklás**: A jelenlegi `ProviderServiceController` csak szolgáltatás létrehozását kezeli; a publikus provider API és az elérhetőségi API már rendelkezésre áll, de a HTML-sablonok nem alkotnak teljes keresési folyamatot.
- **Alternatíva**: Kliensoldali statikus szolgáltatáslista. Elvetve, mert nem a tényleges backend-adatot jelenítené meg.

### 4. Hibák, üres állapotok és jogosultságok szerveroldali kezelése

- **Döntés**: A felületi műveletek az eredmény szerint jelenítsenek meg megerősítést, üres állapotot vagy hibát; a jogosultságot a szerver is ellenőrizze.
- **Indoklás**: A `SecurityConfiguration` már szerepkörökhöz rendeli a páciens- és szolgáltatói API-kat. A projekt alkotmánya kizárja a csendes hibát és a megtévesztő sikerállapotot.
- **Alternatíva**: Csak kliensoldali elrejtés/ellenőrzés. Elvetve, mert nem jogosultsági határ.

### 5. A meglévő térképes és ajánlási képességek újrafelhasználása

- **Döntés**: A Leaflet/OSM térkép, a szöveges cím fallback és az ajánlási szolgáltatás marad; a felület a valós adatokhoz köti őket.
- **Indoklás**: Létezik térképes nézet és `provider-map.js`, továbbá ajánlási API; a térképcsempe vagy koordináta hiánya nem akadályozhatja a foglalást.
- **Alternatíva**: Új térkép- vagy ajánlási szolgáltatás. Elvetve, mert nem szükséges a kért felületi integrációhoz.

## Tisztázatlan döntések

Nincs nyitott technológiai tisztázás; a funkció a jelenlegi modulokban és meglévő függőségekkel megvalósítható.