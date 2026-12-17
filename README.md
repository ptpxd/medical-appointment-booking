# Medical Appointment Booking

A Hungarian-language system for finding healthcare providers and free appointment slots, booking without an account, and managing provider practices.

## Architecture

The backend is a **modular monolith**: a single Spring Boot application (Java 21) serves both the server-rendered web UI (Spring MVC + Thymeleaf) and the REST API. Each module (`identity`, `provider`, `location`, `catalog`, `availability`, `booking`, `recommendation`, `review`, `notification`, `common`) follows a `web → application → domain ← infrastructure` layout.

- **PostgreSQL 17** (Flyway migrations) is the source of truth for bookability. A booking and its outbox event are written in the same transaction.
- **RabbitMQ 4** carries domain events (transactional outbox) to the notification and recommendation consumers. Neither the broker, SMTP nor the map is required for a booking to succeed.
- **Patient app**: an **Expo (React Native)** app in `mobile/` runs on web, Android and iOS from one codebase and uses the public REST API. The provider and operator portal stays in Thymeleaf.

The implemented flows are not a production approval: an external SMTP trial, usability and performance acceptance, operational restore drills, and an independent security and privacy review are still needed.

## Quick start (development)

Prerequisites: Java 21 JDK, Docker with Docker Compose. From the repository root, in PowerShell:

```powershell
docker compose up -d postgres rabbitmq mailpit
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Open `http://localhost:8080`. The Compose setup is for development only: default passwords, ports bound to localhost, named volumes (`docker compose down --volumes` deletes the data). Restart the application after code changes.

The `dev` profile turns on guest booking, notifications and **Mailpit**, a local mail catcher. All outgoing mail lands in Mailpit (`http://localhost:8025`) and is never delivered to real mailboxes.

Seed data: `.\scripts\seed-dev-providers.ps1` creates 16 published practices in 10 settlements with slots for the next two weeks and some reviews (`-Remove` deletes them; only `@seed.example.test` data is touched).

### Development accounts

| Role | Username | Password |
|---|---|---|
| Provider | `provider@example.test` | `local-dev-only` |
| Account awaiting provider approval | `patient@example.test` | `local-dev-only` |

These are public, local-only credentials. **Never use the `dev` profile in production or on a publicly reachable host.** Log out at `/logout` before switching roles. Booking needs no login. In `dev`, registration and password reset are disabled (they return 404).

## Features

| Page | Purpose | Access |
|---|---|---|
| **Home / Providers** | Search published providers by name, address or service; the detail page shows services, a monthly slot calendar, reviews, photos and a map. | Public |
| **Recommendations** | Within a care category, compares free slots by distance from a chosen settlement, with an optional maximum distance and date range. One card per practice with its 3 earliest slots, ordered by distance; clicking a slot opens the practice page with that slot preselected. | Public |
| **Manage my booking** | Manage or cancel a booking via the emailed link, or request a new link. | Public |
| **For providers** | Profile, services, availability, bookings, reviews and photos. | Provider |
| **Operator** | Provider approvals (`/operator/provider-approvals`) and review moderation (`/operator/reviews`). | Operator |

**Provider portal**
- **Profile**: name, description, contact, settlement (from the built-in list) and street address. The profile can be published or withdrawn; only published profiles are searchable. The provider can pin the exact location on a map within 25 km of the settlement; otherwise the public map shows an approximate circle.
- **Services**: duration and a mandatory predefined care category. Duration cannot change while future open or booked slots exist.
- **Availability**: open, edit or close future slots. Overlaps and ambiguous local times around daylight-saving changes are rejected. Time zone: Europe/Budapest.
- **Bookings**: "Upcoming" and "Past" views, 20 per page. Confirmed bookings can be cancelled.
- **Photos**: up to 10 images per practice (JPEG, PNG or WebP, max 5 MB each). The type is detected from content, and images are public only for published profiles. Files live in `BOOKING_UPLOADS_DIR` (default `./data/uploads`) and must be backed up together with the database. EXIF location data is not stripped.

### Guest booking

The patient picks a day in the calendar and a slot, then enters a name and email and accepts the privacy notice. The slot is held for 30 minutes (`BOOKING_GUEST_HOLD_MINUTES`) and becomes final only after the patient confirms it via the emailed link; otherwise it expires and the slot is released. After confirmation, the patient gets a management link for cancelling or **rescheduling**. Rescheduling moves the booking to another free slot of the same service in a single transaction; if the new slot was taken in the meantime, nothing changes. An email address may hold at most 3 unconfirmed bookings.

To enable it: `BOOKING_GUEST_BOOKINGS_ENABLED=true`, a secret Base64 `BOOKING_EMAIL_LINK_HMAC_KEY` of at least 32 random bytes, an HTTPS `BOOKING_PUBLIC_BASE_URL`, and the SMTP settings. Links are HMAC-signed and not stored, so rotating the key invalidates them. Mail goes out through the `email_outbox` table with retries.

### Reviews

Patients with a confirmed, past booking at a provider can leave a review: a nickname, 1–5 stars and text. It is published after email confirmation within 48 hours and shows only the nickname. Each email address has one review per provider; a newer confirmed review replaces the older one. Providers can report reviews, and operators can hide or restore them.

### Concurrency

Booking locks the slot row (`SELECT … FOR UPDATE`) in a fixed order: slots by UUID, then profile, then booking. This also prevents deadlocks during rescheduling. A partial unique index allows one active booking per slot, and an `EXCLUDE` constraint forbids overlapping slots. An idempotency key prevents duplicate bookings from retried requests. Integration tests cover 100 parallel requests for one slot and 50 mixed bookings and reschedules.

### Recommendation read model

Recommendations select candidates from a read model (`recommendation_slot`), which is refreshed in three ways:
- right after provider actions commit;
- by the `booking.events` consumer, deduplicated by event ID (`BOOKING_RECOMMENDATION_EVENTS_ENABLED`, default `true`);
- by a full rebuild every 30 s (`BOOKING_RECOMMENDATION_REBUILD_DELAY_MS`).

Each candidate is re-checked against the live tables, so a booked or closed slot is never recommended. Ranking: distance, then start time, then slot ID. Results are grouped per practice.

## REST API

Contracts: `specs/001-medical-appointment-booking/contracts/openapi.yaml` (original API) and `specs/009-mobile-api-reschedule/contracts/public-api.yaml` (public API). Session-based endpoints (`/api/bookings/**`, `/api/provider/**`) require a role and a CSRF token. They return 401 when unauthenticated and 403 when forbidden.

**Public API (no account), used by the patient app:**

| Endpoint | Description |
|---|---|
| `GET /api/providers?q&categoryId`, `GET /api/providers/{id}` | search and provider details |
| `GET /api/providers/{id}/services`, `…/availability?serviceId` | active services, free slots |
| `GET /api/categories` | care categories in use |
| `GET /api/recommendations/nearby/providers?categoryId&settlement&from&to` | recommended practices with distance, up to 3 earliest slots and `totalSlots` |
| `GET /api/recommendations/nearby?…` | the same, one item per slot (kept unchanged for older app versions) |
| `POST /api/guest-bookings` (`Idempotency-Key` header) | booking request → 202, confirmation email |
| `POST /api/guest-bookings/{id}/confirm` | confirm with the emailed token; returns the management token |
| `GET` / `DELETE /api/guest-bookings/{id}` | view / cancel with the management token |
| `POST /api/guest-bookings/{id}/reschedule` | reschedule with the management token |
| `POST /api/guest-bookings/manage-links` | resend management links (always 202) |
| `GET` / `POST /api/providers/{id}/reviews`, `POST /api/reviews/{id}/confirm` | list, submit, confirm reviews |

Emailed tokens are sent in the `X-Link-Token` header, not in the URL. These routes are sessionless, so they need no CSRF token.

`PUT /api/provider/profile` (session + CSRF) applies the same rules as the portal: a required `settlement` and `streetAddress`, plus an optional `latitude`/`longitude` pair within 25 km of the settlement.

**Errors** are `application/problem+json` (RFC 9457). Each has a `type` (`urn:idopontfoglalo:problem:validation|not-found|conflict|…`), a Hungarian `title`/`detail`, field `errors` for validation failures, and up to 5 `alternatives` when a slot is taken.

**CORS**: browser clients may call the public routes only from origins listed in `BOOKING_API_CORS_ALLOWED_ORIGINS` (empty by default; in `dev`: `http://localhost:8081`, `http://localhost:19006`).

**App links in emails**: when `BOOKING_APP_BASE_URL` is set (in `dev`: `http://localhost:8081`), emails also contain an "open in the app" line with the same path and token.

## Patient app (Expo)

```powershell
cd mobile; npm install; npx expo start --web   # http://localhost:8081, against the dev backend
npx expo start --android                       # Android emulator (backend at http://10.0.2.2:8080)
```

On a physical phone with Expo Go, set `EXPO_PUBLIC_API_URL` to the machine's LAN address. Details: `mobile/README.md`; manual scenario: `specs/010-expo-patient-app/quickstart.md`.

## Tests

```powershell
cd backend; .\mvnw.cmd test                                             # needs Docker
node --test backend/src/test/js/provider-map.test.js backend/src/test/js/location-picker.test.js
cd mobile; npm run typecheck; npx expo lint; npm test
```

Testcontainers tests are **silently skipped without Docker**; a run without Docker is not a green build.

## Configuration and operations

- **Connections**: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`. Supply them from a secret store in production. Build with `.\mvnw.cmd package` and run the JAR with `java -jar`.
- **Notifications** (off by default): `BOOKING_NOTIFICATIONS_ENABLED=true`, `BOOKING_MAIL_HOST`, `BOOKING_MAIL_PORT`, `BOOKING_MAIL_FROM`, optionally `BOOKING_MAIL_USERNAME`/`BOOKING_MAIL_PASSWORD`. STARTTLS with certificate checks is required unless `BOOKING_MAIL_REQUIRE_TLS=false`, which is allowed only for a local test server.
- **Password reset** (off by default): `BOOKING_PASSWORD_RESET_ENABLED=true`, a secret `BOOKING_PASSWORD_RESET_HMAC_KEY` and an HTTPS `BOOKING_PUBLIC_BASE_URL`. Tokens are single-use and valid for 30 minutes.
- **Queues**: a RabbitMQ queue is declared only for an enabled consumer (`booking.events` for recommendations, `booking.notifications` for notifications). Keep at least one consumer enabled, because the outbox treats an unroutable event as a failure and retries it. Failed messages go to `booking.events.dlq`. Queues left over from older deployments must be removed manually.
- **Rate limiting** (outside `dev`): 15-minute windows per client address and per account for login, registration and password reset. The app trusts only the direct peer address (`server.forward-headers-strategy: none`), so behind a reverse proxy, add rate limiting at the edge and set `SERVER_SERVLET_SESSION_COOKIE_SECURE=true`.
- **Monitoring**: `/actuator/health` is public; other actuator endpoints require `OPERATOR`. Metrics: `booking.conflict`, `outbox.retry`, `outbox.backlog`, `notification.failure`, `notification.backlog`, `password.reset.backlog`, `broker.queue.ready`.
- **First operator account**: there is no default operator. An authorised database administrator promotes a verified account to `OPERATOR` through an audited procedure.
- **Migrations**: Flyway runs on startup, so take a verified backup first. V6 stops if existing slots overlap; V13 loads the Hungarian settlement list (GeoNames, CC BY 4.0). Never edit the Flyway version by hand.
- **Backup**: back up the database (`pg_dump --format=custom`) together with `BOOKING_UPLOADS_DIR`. Restore only into an isolated, empty database (`pg_restore --exit-on-error`), then verify users, providers, bookings and the Flyway version.
- **Privacy**: retention, deletion and data-subject requests are not yet automated. Defining them, together with an incident-response owner and an independent security and privacy review, is required before production use.

## Technology

Java 21 · Spring Boot 3.4.5 (MVC, Security, Data JPA, AMQP) · Thymeleaf · PostgreSQL 17 · Flyway · RabbitMQ 4 · Leaflet / OpenStreetMap · Expo SDK 58 (React Native, TypeScript) · JUnit 5 · Testcontainers · Jest

Detailed specifications, plans and contracts are in `specs/`.
