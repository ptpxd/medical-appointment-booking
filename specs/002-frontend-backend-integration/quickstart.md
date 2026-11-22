# Quickstart: Frontend és foglalási élmény

Ez az útmutató az implementáció elfogadási ellenőrzéséhez használható.

## Előfeltételek

- Java 21 JDK.
- Docker és Docker Compose.
- A repository Maven Wrappere (`backend/mvnw.cmd`).

## Indítás és automatizált ellenőrzés

A repository gyökeréből indítsd el az adatbázis- és üzenetközvetítő-szolgáltatást, majd a backend tesztjeit és az alkalmazást:

```powershell
docker compose up -d postgres rabbitmq
Set-Location backend
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

Elvárt eredmény: a tesztek sikeresek; az alkalmazás a `http://localhost:8080` címen elindul. A tesztadatokhoz az integrációs tesztek meglévő fixture-ei használhatók; valós páciens- vagy egészségügyi adatot ne használj.

## Elfogadási forgatókönyvek

1. Kijelentkezett látogató nyissa meg a `/` útvonalat. Ellenőrizze, hogy az első képernyő magyarul elmagyarázza a szolgáltatást, és látható keresési műveletet kínál.
2. Szolgáltatói tesztadattal keressen közzétett szolgáltatót és szolgáltatást; nyissa meg a részleteket, majd tekintse meg a szabad slotot. Üres adatoknál ellenőrizze az üresállapotot.
3. Páciens tesztfelhasználóval foglaljon szabad időpontot; a visszaigazolásnak a backend által létrehozott foglalás adatait kell mutatnia, a saját foglalások között pedig meg kell jelennie.
4. Két kéréssel próbálja ugyanazt a slotot lefoglalni. Az egyik konfliktus esetén a felület ne állítson hamis sikert, és jelezzen alternatívát vagy újrakeresést.
5. Szolgáltatói tesztfelhasználóval mentse a profil-, szolgáltatás- vagy elérhetőség-módosítást; ellenőrizze, hogy csak saját profil kezelhető, és a nyilvános nézet a közzétett adatot mutatja.
6. Hiányzó koordinátával vagy térképcsempe-elérés nélkül ellenőrizze a szöveges címet; a foglalási folyamat ettől maradjon használható.
7. Ismételje meg a kezdőoldal, keresés, részletek, foglalás és szolgáltatói nézet ellenőrzését 360, 768 és 1280 képpontos viewporton, billentyűzetes navigációval is.

## Hivatkozások

- Felhasználói követelmények: [spec.md](spec.md).
- Adat- és állapotmodell: [data-model.md](data-model.md).
- Felületi útvonalak és jogosultságok: [contracts/ui-flows.md](contracts/ui-flows.md).
- Döntések: [research.md](research.md).