# ChargeHarbour

**EV charging station reservations and capacity management**

ChargeHarbour is a full-stack application for discovering EV charging stations, checking real availability, reserving chargers, and managing station operations. It combines a Java and Spring Boot REST backend with a React frontend, PostgreSQL persistence, and authenticated WebSocket updates.

The repository has clear application boundaries:

| Directory | Contents |
| --- | --- |
| [Backend](Backend/) | Java 21, Spring Boot, Maven, PostgreSQL, Flyway, REST API, JWT security, WebSockets, and Docker Compose |
| [Frontend](Frontend/) | Vite, React JavaScript, Tailwind CSS, and daisyUI |
| [Backend/src/main/resources/db](Backend/src/main/resources/db/) | Versioned schema migrations and optional demonstration station seed |

## Product capabilities

Drivers can register, find stations, filter by connector, inspect available charging slots, create reservations, check in, and monitor or complete simulated charging sessions. They can review and cancel eligible reservations and update their account profile.

Station administrators can create and update stations and chargers, change charger operating status, review reservations, and inspect station dashboards.

The user interface uses the live backend API. Flyway seeds three demonstration stations and seven chargers across Mumbai and Pune. The demo administrator is `admin@example.test` with password `DemoAdmin-2026!`. Create driver accounts through the application.

## Run locally

Requirements include Java 21, Docker with Compose, Node.js, and npm. Start the API and PostgreSQL database from the repository root:

```bash
./Backend/scripts/start.sh
curl -fsS http://localhost:8080/actuator/health
```

Run the React application in another terminal:

```bash
cd Frontend
npm ci
npm run dev
```

Open the Vite URL printed in the terminal, usually [http://localhost:5173](http://localhost:5173). Vite forwards REST and WebSocket requests to the local API. Set `CHARGEHARBOUR_API_TARGET` if the backend runs on another host or port.

The first backend start creates `Backend/.env` with random local database and JWT secrets. The local Compose database persists in a named volume. Stop the services with `./Backend/scripts/stop.sh`.

For a production frontend bundle, run `npm run build` from `Frontend`. Serve `Frontend/dist` behind the same origin as the API and its `/ws` WebSocket endpoint.

### Connect to Supabase

The backend supports Supabase PostgreSQL through a JDBC connection. For an IPv4-only host, configure the Supabase session pooler. Copy [Backend/.env.example](Backend/.env.example) to the ignored `Backend/.env.supabase`, set the database credentials and a random Base64 JWT secret, then run:

```bash
cd Backend
docker compose --env-file .env.supabase -p chargeharbour-supabase -f compose.supabase.yaml up -d --build --wait
```

The configured database role must have permission to create and migrate the private `chargeharbour` schema. The Supabase Compose file applies the base database migrations and optionally creates an administrator when both admin variables are configured.

## Engineering highlights

### Transactional reservation and capacity allocation

Each reservation occupies a half-open time interval, `[start, end)`, so adjacent sessions can share a charger. Reservation creation locks the driver row while checking the idempotency key, then locks the station row while evaluating capacity and inserting the booking. Capacity checks account for peak overlapping kW across the full reservation window. Operations that alter station or charger capacity follow the same station lock.

PostgreSQL independently rejects overlapping active reservations on one charger with a GiST exclusion constraint. A unique driver and idempotency key constraint handles client retries, and a partial unique index restricts each charger to one active session. These database rules protect key invariants even if requests race across API instances.

### Reservation and charging lifecycle

Reservations progress through pending, confirmed, checked-in, charging, and completed states, with cancellation and expiration paths. A scheduled reconciliation job expires missed holds and closes sessions at their reserved end. Simulated energy and estimated INR cost are derived from charging duration and the reservation’s recorded power and tariff.

### Security and realtime updates

Passwords are BCrypt-hashed. Short-lived JWTs identify drivers and administrators, and resource ownership checks control access to reservations and sessions. WebSocket clients authenticate with the same token. After a database transaction commits, subscribers receive station availability updates and authorized reservation or charging status changes.

### Layered backend and maintainable frontend

The backend separates controllers, validated DTOs, services, repositories, and entities. Flyway owns the schema, and Spring Data JPA validates its mappings. Errors use a consistent problem response and the API supports pagination.

The frontend groups screens under `Frontend/src/features`, reusable UI under `Frontend/src/components`, shared layout under `Frontend/src/layouts`, and network and session logic under `Frontend/src/api`. A shared Fetch client attaches JWTs and idempotency keys and handles API problem responses. The app subscribes to WebSocket updates and refreshes affected server data.

## API overview

All REST endpoints use the `/api/v1` base path. Protected routes require `Authorization: Bearer <token>`. Public routes provide station and charger discovery.

| Area | Endpoints |
| --- | --- |
| Accounts | `POST /auth/register`, `POST /auth/login`, `GET /auth/me`, `PATCH /auth/me` |
| Discovery | `GET /stations`, `GET /stations/{id}/chargers`, `GET /chargers/{id}/availability`, `GET /chargers/{id}/slots` |
| Reservations | `POST /reservations`, `GET /reservations`, `GET /reservations/{id}`, and confirm, cancel, and check-in actions |
| Charging | Reservation session start, status, and completion endpoints |
| Operations | Admin station and charger management, station reservations, and dashboard endpoints |

Reservation creation requires an `Idempotency-Key` and a charger ID with UTC `startsAt` and `endsAt`. Reservations last 15 minutes to eight hours and must be within the next 30 days. API errors use `application/problem+json` with a stable `code`. The full route reference, request examples, and WebSocket event format are in [Backend/README.md](Backend/README.md).

## Run checks

Backend unit and PostgreSQL integration tests:

```bash
cd Backend
./mvnw test
./scripts/test.sh
```

Frontend lint and production build:

```bash
cd Frontend
npm run lint
npm run build
```

The browser system test exercises driver and operator journeys against an isolated demo database. Start it with a separate Compose project and API port:

```bash
APP_PORT=18089 COMPOSE_PROJECT_NAME=chargeharbour-system ./Backend/scripts/start.sh
cd Frontend
npx playwright install chromium
npm run test:system
```

The browser test creates station, charger, account, reservation, and session records. Use the demo database for these disposable test records and the normal local database for manual demonstration.

## Repository documentation

- [Backend API reference, persistence model, and Supabase setup](Backend/README.md)
- [Frontend source and browser test](Frontend/)
- [Database migrations and seed records](Backend/src/main/resources/db/)
