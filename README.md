# Orvosi időpontfoglaló rendszer

## Előfeltételek
- Java 21 JDK
- Docker és Docker Compose

## Helyi indítás
```powershell
docker compose up -d postgres rabbitmq
cd backend
.\mvnw.cmd spring-boot:run
```

## Teszt
```powershell
cd backend
.\mvnw.cmd test
```

## Technológia
- Java 21 / Spring Boot 3.4.5: web, biztonság, JPA és AMQP
- PostgreSQL 17: hiteles foglalási állapot és kizáró átfrfedési constraint
- Flyway: verziózott séma
- RabbitMQ 4: aszinkron értesítési és vetületi események
- Thymeleaf / Leaflet: szerveroldali és térképes felület
- Testcontainers / JUnit: integrációs és versenytesztek

A részletes terv és API-szerződés a `specs/001-medical-appointment-booking/` könyvtárban található.