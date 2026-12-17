# Research: Ajánlás rendelőnként csoportosítva

## R1 – Hol történjen a csoportosítás?

- **Decision**: az alkalmazásrétegben (`NearbyRecommendations.findByProvider`), a meglévő rangsorolt eredményből.
- **Rationale**: a web és a gépi felület ugyanazt kapja (spec 010 elve); nincs új SQL; a szűrési és rangsorolási szabályok egy helyen maradnak (spec 012).
- **Alternatives**: SQL-ben ablakfüggvénnyel (`row_number() over (partition by provider)`) – gyorsabb nagy adatnál, de megkettőzné a szűrést és a távolságszámítást; kliensoldali csoportosítás – a web és a mobil kétszer valósítaná meg.

## R2 – Régi végpont módosítása vagy új végpont?

- **Decision**: új végpont (`/api/recommendations/nearby/providers`), a régi változatlan.
- **Rationale**: a telepített alkalmazásverziók a régi alakra épülnek; a változás így visszafelé kompatibilis.
- **Alternatives**: a régi alak cseréje (törné a régebbi klienseket); lekérdezési paraméter (`groupBy=provider`) – egy végpont két különböző válaszalakkal, nehezebben dokumentálható.

## R3 – Hová vigyen az időpontgomb a weben?

- **Decision**: a rendelő adatlapjára a nap és az időpont előválasztásával (`day`, `slotId`).
- **Rationale**: a foglalási űrlap az adatlapon van (vendégfoglalás, adatvédelmi elfogadás, idempotenciakulcs); külön foglalóoldal megkettőzné. A spec 011 naptára már kezeli a `day` paramétert.
- **Alternatives**: közvetlen POST a kártyáról (név/e-mail nélkül nem lehetséges); új foglalóoldal (felesleges kód).

## R4 – Hány időpont, és honnan tudjuk, hogy van-e több?

- **Decision**: 3 időpont; a csoport a feltételeknek megfelelő összes időpont számát (`totalSlots`) is visszaadja, így a kliens „Összes időpont” hivatkozást mutathat.
- **Rationale**: a szám a meglévő listából ingyen adódik; a hivatkozás csak akkor jelenik meg, ha van értelme.
