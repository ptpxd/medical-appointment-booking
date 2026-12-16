# Szerződések: Foglalás és üzemeltetés

Az [eredeti OpenAPI](../../001-medical-appointment-booking/contracts/openapi.yaml) a kiindulópont; a megvalósítással együtt módosítandó és HTTP-tesztekkel ellenőrzendő, nem önmagában bizonyíték.

## Foglalás és lemondás

- Foglalás: páciens, érvényes slot és UUID idempotenciakulcs; új kérés `201`, azonos tartalmú ismétlés `200`, eltérő tartalom vagy foglaltság `409`. Konfliktusnál a válasz a jelenleg elérhető alternatívákat is tartalmazza.
- Lemondás: tulajdonos páciens vagy szolgáltató; csak jövőbeli aktív foglalás; a válasz a tartósan mentett lemondott állapotot adja. Idegen foglalás `403`, hiányzó `404`, nem lemondható `409`.
- A HTML-felületen ugyanazok az üzleti szabályok érvényesek; bizonytalan eredmény nem jelenik meg sikeresként.

## Keresés és ajánlás

- Nyilvános keresés közzétett profilokra; időablakban csak jövőbeli, ténylegesen szabad slotok; a `from < to`, koordináta- és sugárhatárok validálandók.
- Ajánlási eredmény: egyazon szolgáltatóhoz tartozó profil, ellátás és slot; időpont, zóna és rangsorolási ok. A visszaadott ajánlás nem foglalás.
- A térkép nem szükséges a szöveges címhez és a foglaláshoz; felhasználói szöveg nem futtatható tartalom.

## Események és üzemeltetés

- `BookingConfirmed` és `BookingCancelled`: eseményazonosító, foglalásazonosító, típus és időbélyeg; érzékeny részlet nem kerül az üzenetbe.
- Csak pozitívan megerősített és routolt üzenet jelölhető publikáltnak; átmeneti hiba esetén késleltetett újrapróbálás és látható hiba.
- Értesítés: eseményenként és címzettenként nyilvántartott kézbesítési kísérlet; a szolgáltató által elfogadott és a címzetthez megérkezett e-mail állapota nem azonos.
