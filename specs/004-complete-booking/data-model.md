# Adatmodell: Megbízható időpontfoglalás

## Felhasználó és hozzáférés

- `User`: egyedi normalizált e-mail, BCrypt jelszóhash, `PATIENT`/`PROVIDER`, `ACTIVE`/`DISABLED`; kizárólag aktív fiók hitelesíthető.
- `PasswordResetToken`: véletlen egyszeri token biztonságos lenyomata, felhasználó, lejárat, felhasználási állapot; lejárt vagy használt token nem fogadható el.
- `ProviderApproval`: jóváhagyásra váró kérelem, kezelői döntés és időbélyeg; az önkiszolgáló regisztráció nem biztosít szolgáltatói szerepet.

## Kínálat és időpont

- `ServiceCategory`: közös, egyértelműen azonosítható ellátástípus. `ServiceOffering` hozzá kapcsolódik, és továbbra is egy profil tulajdona; meglévő adatok migrációja nem feltételezhet téves egyezést.
- `ProviderProfile`: tulajdonos, publikáció, cím, opcionális koordináták és IANA időzóna. Inaktív vagy visszavont profil nem jelenhet meg foglalhatóként.
- `AvailabilitySlot`: profilhoz és annak aktív szolgáltatásához tartozó jövőbeli, pozitív hosszúságú intervallum. Ugyanazon profil `OPEN` vagy `BOOKED` slotjai nem fedhetik egymást.
- `Booking`: páciens, profil, szolgáltatás, slot, létrehozáskori intervallum, státusz, lemondás ideje, páciensenként egyedi idempotenciakulcs és payloadlenyomat. Egy slotnak legfeljebb egy `CONFIRMED` foglalása lehet, de több történeti foglalása.

## Állapotváltások

1. Jövőbeli `OPEN` slot → `BOOKED` és új `CONFIRMED` foglalás; foglalás és esemény azonos tranzakcióban.
2. `CONFIRMED` → `CANCELLED`, lemondási idő rögzítése; a jövőbeli, továbbra is érvényes slot `OPEN` állapotú, egyébként nem lesz foglalható. Az előző rekord megmarad.
3. Szabad slot → `CLOSED`; aktív foglalás közvetlen slotlezárással nem törölhető.
4. Ismétlés azonos kulccsal és lenyomattal az eredeti eredményt adja; eltérő lenyomat konfliktus.

## Esemény és értesítés

- `OutboxEvent`: egyedi eseményazonosító, aggregátum, típus, érvényes JSON, keletkezés, esedékesség, próbálkozások és publikálás.
- `ProcessedEvent`: egyedi fogyasztó–esemény pár; csak az üzleti változással együtt válhat feldolgozottá.
- `Notification`: eseményhez és címzetthez kötött állapot, próbálkozás és hiba; nem tartalmaz felesleges egészségügyi adatot.
- Ajánlási olvasási modell esetén az hiteles adatokból újraépíthető; foglaláskor nem helyettesíti a hiteles slotellenőrzést.

## Migrációs követelmény

A meglévő foglalások és azonosítóik megmaradnak. Mielőtt a slotátfedésre szigorúbb korlát kerül, a migráció ellenőrzi a meglévő sértéseket, és értelmes hibával megáll; nem töröl adatot automatikusan. Éles migráció előtt mentés és helyreállítási próba szükséges.
