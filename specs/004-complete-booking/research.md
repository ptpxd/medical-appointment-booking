# Research: Megbízható időpontfoglalás

## Foglalási verseny és lemondás

- **Decision**: A slot állapotát és foglalást közös tranzakcióban, sorzárral és meglévő PostgreSQL kizáró korláttal kezeljük; a slotra vonatkozó teljes egyediséget aktív foglalásra korlátozó migráció váltja fel.
- **Rationale**: A sorzár előre látható versenykezelést, a korlát végső védelmet és a részleges egyediség megőrzött történet melletti újrafoglalást ad.
- **Alternatives**: Csak alkalmazásoldali ellenőrzés nem védi a párhuzamos tranzakciókat; teljes törlés elveszíti a történetet.

## Hitelesítés

- **Decision**: Meglévő Spring Security és tartós felhasználómodell, BCrypt jelszavak, lejáró egyszer használatos visszaállító token, kezelt szolgáltatói jóváhagyás. Dev profil külön marad.
- **Rationale**: Illeszkedik a meglévő session/CSRF modellhez és nem ad önkiszolgáló szolgáltatói jogosultságot.
- **Alternatives**: Külső identitásszolgáltató üzemeltetői szerződés nélkül nem konfigurálható; a dev memóriás fiók nem alkalmas éles környezetre.

## Események és értesítések

- **Decision**: Az outbox csak pozitív broker-megerősítés és sikeres routing után legyen publikált; esedékes tételek zárolása, backoff, idempotens fogyasztók és kézbesítési állapot szükséges. E-mail a választott első csatorna, konfigurált levelezőszolgáltatással.
- **Rationale**: A DB és a broker nem alkot közös tranzakciót; legalább egyszeri kézbesítést és idempotenciát kell tervezni.
- **Alternatives**: Közvetlen küldés a foglalási tranzakcióból nem kezeli biztonságosan az egyik fél hibáját. Külső e-mailnél „pontosan egyszer” nem állítható szolgáltatói támogatás nélkül.

## Keresés, időzóna és térkép

- **Decision**: Szolgáltatóhoz kötött, indexelt lekérdezések; közös ellátási kategória a szolgáltatói kínálatok összekapcsolására; foglaláskor újraellenőrzés. A DST-rés és -átfedés explicit elutasítása, amíg a felhasználó nem ad meg egyértelmű időt. Leaflet felugróablakban DOM `textContent`.
- **Rationale**: Nem keverhetők idegen slotok, nem választható észrevétlen időeltolás, és a cím nem értelmeződik HTML-ként.
- **Alternatives**: A meglévő teljes táblás, szolgáltatónkénti beolvasás hibás és rosszul skálázódik; implicit helyiidő-konverzió félrevezető.

## Üzemeltetés és megfelelés

- **Decision**: Perzisztens tárolás, mentési/visszaállítási és migrációs leírás, titkok külső konfigurációból, védett metrikák, CI és a megállapodott kiadási kapuk.
- **Rationale**: Reprodukálható üzemeltetés és adatmegőrzés; szakértői adatvédelmi és biztonsági jóváhagyás továbbra is külső előfeltétel.
- **Alternatives**: Helyi fejlesztői alapértelmezések nyilvános éles üzemre alkalmatlanok.
