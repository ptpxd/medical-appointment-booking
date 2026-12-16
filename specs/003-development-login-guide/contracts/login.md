# Belépési szerződés

- Fejlesztői módban a meglévő `GET /login` és `POST /login` űrlap két dokumentált felhasználót ismer.
- Azonosított páciens: `GET /bookings/mine`; szolgáltató: `GET /provider/profile`.
- Másik szerepkör oldala 403, hibás bejelentkezés nem hoz létre felhasználói munkamenetet.
- `POST /logout` CSRF-védelemmel kijelentkeztet.
- `dev` profil nélkül a fejlesztői hitelesítési szolgáltatás nem töltődik be.
