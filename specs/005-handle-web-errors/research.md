# Kutatási döntések

## 403 és szerepkörök

- **Döntés**: az oldalvédelmet nem bővítjük; a navigáció a tényleges jogosultságot követi, közvetlen tiltott kérés pedig 403-as, érthető weboldalt kap.
- **Indok**: a képen páciensszerepkörhöz kötött útvonalak láthatók, de a felhasználó fiókja nem ismert. A közös fejléc jelenleg minden szerepkörnek mutatja a védett linkeket.
- **Elvetve**: a PROVIDER szerep PATIENT jogosultsággal való felruházása megváltoztatná az üzleti hozzáférést.

## Webes és gépi hibák

- **Döntés**: a webes hibák szerveres hibadispatchét alkalmazásos sablon kezeli; az API 401/403 és meglévő gépi hibái nem kapnak HTML-t. Meg kell őrizni az eredeti státuszt és nem szabad kivételt vagy kérési adatot megjeleníteni.
- **Indok**: a Security filterből kiadott `sendError` hibát a konténer külön dispatchként kezeli; MockMvc önmagában nem bizonyítja a tényleges weboldalt.
- **Elvetve**: kizárólag vezérlőtanácsban fogott kivétel, mivel a filter hibája nem a vezérlőben keletkezik.

## Navigáció és validáció

- **Döntés**: a meglévő Security hitelesítési adatokból képzett, közös MVC-modell alapján jelenjenek meg a linkek; új függőség nélkül. Valós HTTP és külön billentyűzetes Chrome-próba is kell.
- **Indok**: a sablonokban jelenleg nincs Security Thymeleaf-integráció; az alkalmazásnak saját tesztelhető jogosultsága van.
- **Elvetve**: pusztán kliensoldali elrejtés vagy csak státuszkódot vizsgáló teszt.
