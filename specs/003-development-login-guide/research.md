# Research: Fejlesztői belépés

## Döntés: profilhoz kötött hitelesítés

- **Döntés**: A `dev` profilban külön fejlesztői hitelesítési szolgáltatás ad két rögzített, BCrypt-tel ellenőrzött tesztfiókot.
- **Indoklás**: A jelenlegi kezdőadatok jelszava helyőrző, és nincs olyan hitelesítési szolgáltatás, amely ezeket használja. Az elkülönítés megőrzi a nem fejlesztői konfigurációt.
- **Alternatíva**: Általános adatbázisos identitáskezelés; ez éles hitelesítés tervezését igényelné, és meghaladja a kérést.

## Döntés: tartós felhasználói rekordok

- **Döntés**: A kezdőadat-kezelő mindkét fejlesztői e-mailt külön ellenőrzi és csak hiány esetén hozza létre. Ütköző szerepkör vagy inaktív állapot indítási hiba.
- **Indoklás**: A kontrollerek az azonosított e-mail alapján adatbázis-azonosítót keresnek; nem szabad létező fiókot átírni vagy eltérő jogosultságot adni.
- **Alternatíva**: Minden indításkor fiókok visszaállítása; ez felülírhat meglévő adatokat.

## Döntés: grafikus helyett helyi elemzés

- **Döntés**: A Graphify csak helyi kódkivonatolást használ.
- **Indoklás**: Nem indokolt a forráskód külső szolgáltatóhoz továbbítása. A dokumentumok és SQL tartalom a gráfból kimaradhat.
