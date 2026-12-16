# Adatmodell

## Fejlesztői felhasználó

- Meglévő `app_user` rekord: UUID, egyedi e-mail, jelszóhelyőrző, szerepkör és állapot.
- Két foglalt fejlesztői azonosító: `patient@example.test` (PATIENT), `provider@example.test` (PROVIDER).
- Hiányzó rekord jön létre; meglévő, megfelelő szerepkörű aktív rekord változatlan marad. Eltérő szerepkör vagy letiltott státusz indítási hibát okoz.
- A fejlesztői hitelesítési jelszavak csak a `dev` profilban élő, memóriában lévő fiókokhoz tartoznak; a már tárolt helyőrzők nem működő jelszavak.

## Kapcsolatok

A vezérlők az e-mail alapján azonosítják a meglévő felhasználói rekordot; a páciens foglalásai és a szolgáltatói profil továbbra is az adott UUID-hez tartoznak.
