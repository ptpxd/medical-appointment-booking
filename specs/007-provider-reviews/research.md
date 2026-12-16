# Research: Vélemények

## D1 – Jogosultság

- **Döntés**: jogosult, akinek az e-mail címéhez (vendég `guest_email`, vagy fiókos páciens `app_user.email`) a szakembernél `CONFIRMED` állapotú, már elkezdődött foglalás tartozik. Ellenőrzés beküldéskor (levél kiküldése) és megerősítéskor is.
- **Indok**: nincs „teljesítve” állapotátmenet a rendszerben; a megerősített, elmúlt foglalás a legjobb közelítés.

## D2 – Egy vélemény e-mail címenként

- **Döntés**: részleges egyedi index `(provider_profile_id, email) WHERE status <> 'PENDING_EMAIL'`; megerősítéskor ugyanabban a tranzakcióban törlődik a korábbi nem függő sor, majd az új közzétetté válik.
- **Alternatíva**: a meglévő sor tartalmának felülírása – bonyolultabb állapotkezelés, a függő tartalmat külön kellene tárolni.

## D3 – Megerősítés

- `EmailLinkSigner.Purpose.REVIEW_CONFIRM`, `email_outbox` `REVIEW_CONFIRM` levéltípus; a levél szövege küldéskor készül. 48 órás határidő a `created_at` alapján; óránkénti takarítás törli a lejárt függő véleményeket.
- A megerősítő oldal (GET) összefoglalót mutat, a megerősítés POST.

## D4 – Moderálás

- A szakember jelentése `reported_at`-et állít (állapot nem változik). A kezelő `HIDDEN`/`PUBLISHED` között vált; a jelentés a visszaállításkor törlődik.

## D5 – Kapcsoló

- A funkció a `booking.guest-bookings.enabled` kapcsolót követi, mert ugyanazt a levelezési és aláírási beállítást igényli; külön kapcsoló felesleges.
