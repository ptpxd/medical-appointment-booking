# Webes hibák és navigáció

- Vendég védett weboldalon: meglévő bejelentkezési átirányítás.
- Bejelentkezett, de nem jogosult webes kérés és hibás CSRF: 403, magyar hibaoldal, főoldal-hivatkozás.
- Nem létező weboldal: 404; váratlan webes hiba: 5xx, általános magyar szöveg; az eredeti státusz megmarad.
- API: a korábbi 401/403 és dokumentált JSON/üres hibatest megmarad; a webes HTML-hibaoldal nem kerül az API válaszába.
- Navigáció: nyilvános linkek mindenkinek; pácienslinkek PATIENT, szolgáltatólink PROVIDER szerepkörben; bejelentkezés vendégnek, kijelentkezés hitelesítettnek.
- Tiltott erőforrás és hibaoldal sem jeleníthet meg kivételt, érzékeny adatot vagy más felhasználó adatait.
