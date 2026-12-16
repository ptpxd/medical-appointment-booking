# Research: Vendégfoglalás e-mailes megerősítéssel

## D1 – Hivatkozások: HMAC tárolás nélkül

- **Döntés**: `token = base64url(HMAC-SHA256(key, cél + ":" + bookingId))`, ellenőrzés újraszámolással és konstans idejű összehasonlítással. Célok: `booking-confirm`, `booking-manage` (később `review-confirm`).
- **Indok**: nincs token-tábla; a hivatkozás nem kitalálható; a cél elválasztja a megerősítő és a kezelő jogot. Az érvényességet a foglalás állapota adja (függő + határidő; ill. létező foglalás).
- **Alternatíva**: tárolt véletlen token lenyomattal – több tábla és lejárati kezelés; a jelszó-visszaállítás ezt használja, de ott egyszeri felhasználás kell, itt az állapot ezt biztosítja.
- **Kulcscsere**: a régi kulccsal kiadott hivatkozások érvénytelenné válnak; a páciens új kezelő hivatkozást kérhet (FR-009).

## D2 – Levélsor: szöveg előállítása küldéskor

- **Döntés**: `email_outbox(kind, reference_id, recipient_email, …)`; a szöveget és a hivatkozást a küldő küldéskor állítja elő a `kind` alapján.
- **Indok**: az adatbázisban nem lesz érvényes hivatkozás; a modulok saját szövegeiket adják (`EmailMessageRenderer` implementációk).
- **Alternatíva**: kész szöveg tárolása – egyszerűbb, de az adatbázis olvasója lemondhatna foglalásokat.

## D3 – Függő foglalás és a slot

- **Döntés**: a kérés a slotot BOOKED-ra állítja (mint ma), a foglalás `PENDING_CONFIRMATION`. A részleges egyedi index és a kizáró korlát kiterjed a függő állapotra.
- **Indok**: a párhuzamossági garancia változatlan marad; nincs új slotállapot.
- **Lejárat**: ütemezett feladat percenként; `FOR UPDATE SKIP LOCKED`, a slot a lemondáshoz hasonlóan OPEN vagy CLOSED lesz.

## D4 – Konfiguráció

- `booking.guest-bookings.enabled` (alapból `false`), `booking.guest-bookings.hold-minutes` (30), `booking.email-links.hmac-key` (Base64, ≥32 bájt), `booking.email-links.public-base-url` (https; `allow-http: true` csak dev), `booking.mail.*` (meglévő).
- A kimenő levelek küldője a `booking.guest-bookings.enabled` mellett működik. Hiányos konfigurációnál induláskor hiba (nem csendes kikapcsolás), ha a funkció be van kapcsolva.
- Ha a funkció ki van kapcsolva, a részletoldal a foglalási űrlap helyett tájékoztatást mutat.

## D5 – Páciensfiók

- A HTML-oldalak (`/bookings/mine`, `/bookings/{id}`, `/bookings/{id}/cancel`) megszűnnek; a REST API (`/api/bookings`) PATIENT szerepkörrel marad gépi ügyfeleknek.
- A biztonsági tesztek, amelyek a `/bookings/mine`-t mintaoldalként használták, a szintén PATIENT-védett `/provider-approval`-ra váltanak.
- A regisztráció változatlan logikával szolgáltatói regisztrációként jelenik meg; a PATIENT szerepkör jelentése: jóváhagyásra váró fiók.

## D6 – Értesítések vendégnek

- `notification.recipient_user_id` nullable, új `recipient_email`; pontosan egy kitöltött. A deduplikáció külön részleges egyedi indexszel.
- A levél szövege tartalmazza a szakembert, a szolgáltatást és a magyar időpontot; vendégnél a kezelő hivatkozást is (FR-016, FR-007).

## D7 – Visszaélésvédelem

- Az `IdentityRateLimiter` szűrője kiterjed a `POST /bookings` és `POST /bookings/manage-request` útvonalakra (cím: 30 / 15 perc, e-mail: 5 / 15 perc). A dev profilban a szűrő nem aktív (meglévő viselkedés).
- E-mailenként legfeljebb 3 függő foglalás – szolgáltatási szabály.
