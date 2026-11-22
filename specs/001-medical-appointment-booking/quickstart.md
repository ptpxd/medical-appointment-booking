# Quickstart: Orvosi időpontfoglaló rendszer

Ez a futtatási és validációs útmutató az implementációs fázisban megvalósítandó fejlesztői környezetet írja le.

## Előfeltételek

- Java 21 JDK.
- A backendben Maven Wrapper (`backend/mvnw` vagy `backend/mvnw.cmd`).
- Docker és Docker Compose kompatibilis futtatókörnyezet.
- Böngésző; internetkapcsolat szükséges a külső OpenStreetMap csempékhez.

## Helyi indítás

A gyökér `compose.yaml` indítja a PostgreSQL és RabbitMQ helyi példányát. A pontos környezeti változóneveket és fejlesztői alapértékeket a megvalósítás során a README rögzíti.

```powershell
docker compose up -d postgres rabbitmq
cd backend
& .\mvnw.cmd spring-boot:run
```

A migrációk induláskor Flyway segítségével futnak. Az alkalmazás indulása után a kezdőoldal `http://localhost:8080`; az API leírása a megvalósításkor rögzített OpenAPI útvonalon érhető el. Fejlesztői belépési mód csak fejlesztői profilban engedélyezhető.

## Ellenőrzési forgatókönyvek

1. Futtasd a gyors egységteszteket: `& .\mvnw.cmd test`.
2. Futtasd a PostgreSQL- és RabbitMQ-konténeres integrációs teszteket; ellenőrizd a migrációkat, a foglalási tranzakciót, az ütközési constraintet és az outbox relayt.
3. Hozz létre egy szolgáltatói profilt, szolgáltatást és legalább két szabad időpontot.
4. Pácienssel keress rá a szolgáltatásra, tekintsd meg a helyszínt és foglalj. Elvárt: visszaigazolás és foglaltnak jelölt időpont.
5. Két külön kliensből, szinkronizált indulással küldj 100 kérést ugyanarra a slotra. Elvárt: legfeljebb egy `CONFIRMED`; a többiek konfliktus eredményt és alternatív szabad slotot kapnak.
6. Ismételd meg a foglalást ugyanazzal az `Idempotency-Key`-jel. Elvárt: nem keletkezik második foglalás.
7. Állítsd le az eseményfogyasztót foglalás után, majd indítsd újra. Elvárt: az outboxból újraküldődik az esemény és a vetület végül frissül, duplikált üzleti művelet nélkül.
8. Vedd el a térképcsempék elérhetőségét. Elvárt: foglalás és a szöveges cím továbbra is működik.
9. Ellenőrizd a szerepköröket: páciens nem szerkesztheti más szolgáltató profilját, és nem kérdezheti le más páciens személyes foglalásait.

## Tervezési hivatkozások

- Entitások és invariánsok: [data-model.md](data-model.md).
- REST kérés-/válaszszerződés: [contracts/openapi.yaml](contracts/openapi.yaml).
- Architektúra- és technológiaválasztások: [research.md](research.md) és [plan.md](plan.md).
- A megvalósítás során létrehozandó gyökér [README.md](../../README.md) rögzíti a futtatást, a függőségeket és a választások indokait.
