<!--
Sync Impact Report
Version change: unversioned template → 1.0.0
Modified principles: template placeholders → Clean és olvasható kód; Egyértelmű felelősségi körök; Egyszerűség; Következetesség; Tesztelhetőség
Added sections: További minőségi korlátok; Fejlesztési munkafolyamat
Removed sections: none
Follow-up TODO: confirm the original ratification date.
-->
# Accommodation Booking Constitution

## Core Principles

### I. Clean és olvasható kód
A kód MUST legyen könnyen érthető és áttekinthető. A nevek MUST tükrözzék a változók,
függvények és típusok szerepét; a függvények és kódrészek MUST kerüljék a szükségtelen
bonyolultságot. A nem nyilvánvaló döntéseket röviden dokumentálni MUST. Az olvashatóság
elsőbbséget élvez a tömörséggel szemben, mert a kódot rendszeresen olvasni és módosítani kell.

### II. Egyértelmű felelősségi körök
Minden modulnak, függvénynek és típusnak MUST legyen világosan körülhatárolt felelőssége.
A kapcsolódó viselkedések MUST kerüljenek együtt elhelyezésre; a nem kapcsolódó feladatokat
MUST különválasztani. A módosítások MUST a lehető legkisebb, összetartó felületre terjedjenek ki,
hogy a változás hatása könnyen követhető és ellenőrizhető legyen.

### III. Egyszerűség és szükségesség
A megoldás MUST a feladathoz szükséges legegyszerűbb megközelítést alkalmazza. Nem kerülhet be
előrejelzésen alapuló funkcionalitás, indokolatlan absztrakció vagy duplikált logika. Ha egy
összetettség elkerülhetetlen, annak okát a kódnak vagy a kapcsolódó dokumentációnak MUST
érthetően megmagyaráznia.

### IV. Következetes projektminták
Az új és módosított kód MUST kövesse a projektben már használt elnevezési, formázási,
architekturális és hibakezelési mintákat. Új konvenció vagy segédabsztrakció bevezetése előtt
MUST meg kell vizsgálni, van-e már megfelelő megoldás. Eltérést csak dokumentált, konkrét
indokkal szabad bevezetni.

### V. Tesztelhetőség és ellenőrizhetőség
A viselkedésváltozások MUST legyenek a változás kockázatához igazodó tesztekkel ellenőrizhetők.
A tesztek MUST a megfigyelhető viselkedést és a releváns határeseteket vizsgálják, ne a belső
megvalósítás részleteit. Módosítás után MUST le kell futtatni a változásra leginkább releváns
elérhető ellenőrzéseket, és az eredményüket MUST egyértelműen jelezni.

## További minőségi korlátok

A változtatások MUST őrizzék meg a nem érintett meglévő viselkedést. A hibákat MUST láthatóan
kezelni; a hibás bemenet, sikertelen művelet vagy hiányzó előfeltétel nem eredményezhet félrevezető
sikerjelzést vagy csendes alapértelmezést. A dokumentációt MUST frissíteni, ha egy változás
módosítja a közvetlenül érintett használatot vagy fejlesztői folyamatot.

## Fejlesztési munkafolyamat

A felülvizsgálat során MUST ellenőrizni az alapelveknek való megfelelést, a változás hatókörét,
a releváns teszteredményeket és az esetleges dokumentációs igényt. A minőségi kapuknak meg kell
felelni a változtatás befejezettnek nyilvánítása előtt. Ha valamely ellenőrzés nem futtatható,
annak okát MUST közölni; az ellenőrzés kihagyása nem jelenthet sikeres validációt.

## Governance

Ez az alkotmány határozza meg a projekt kódminőségi és fejlesztési alapelveit. Módosítása
felülvizsgált dokumentumváltoztatással történik; a módosításnak meg kell őriznie az itt rögzített
alapelvek egyértelműségét és ellenőrizhetőségét. A verziózás szemantikus: MAJOR emelés szükséges
visszafelé inkompatibilis szabályváltoztatás vagy alapelv eltávolítása esetén; MINOR emelés új
alapelv vagy lényegesen kibővített követelmény esetén; PATCH emelés nem szemantikus pontosítás
vagy javítás esetén. A kódváltoztatások felülvizsgálói MUST ellenőrizzék az alkotmány releváns
követelményeit. Az eltérést csak konkrét indoklással és a felülvizsgálatban rögzítve szabad
elfogadni.

**Version**: 1.0.0 | **Ratified**: TODO(RATIFICATION_DATE): confirm original adoption date | **Last Amended**: 2026-11-19