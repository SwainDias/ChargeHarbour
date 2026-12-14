# ChargeHarbour backend

ChargeHarbour is a Java 21 and Spring Boot 4.2 application for EV charger discovery, time-slot reservations, station power allocation, and simulated charging. It exposes a versioned REST API and authenticated WebSocket events. PostgreSQL stores operational data and Flyway owns the schema.

## Run the local demo

Use Docker Engine with Docker Compose v2 or newer, Bash, and OpenSSL. The start script creates a gitignored `Backend/.env` with a generated database password and JWT signing secret on first run.

```bash
./Backend/scripts/start.sh
curl -fsS http://localhost:8080/actuator/health
curl -fsS 'http://localhost:8080/api/v1/stations?q=Mumbai'
./Backend/scripts/stop.sh
```

The PostgreSQL volume persists across stops. Set `APP_PORT` in `Backend/.env` to change the published API port. The demo profile seeds three stations and seven chargers in Mumbai and Pune. An administrator account is available as `admin@example.test` with password `DemoAdmin-2026!`. Drivers create accounts through the API. The first Mumbai station, `MUM-BKC`, has a 90 kW limit and two 60 kW chargers, so simultaneous reservations on those chargers demonstrate the station power constraint.

## Run against Supabase

Create a separate, gitignored `Backend/.env.supabase` using [.env.example](Backend/.env.example). Select the **Direct connection** in the Supabase dashboard if the app host can reach it. For an IPv4-only host, select the **Session pooler** on port 5432. Use the exact hostname and database username from that panel. The username for a session pooler typically takes the form `postgres.PROJECT_REF`. Supply the database password through `DB_PASSWORD` and use a JDBC URL of the following form. [Supabase connection guide](https://supabase.com/docs/guides/database/connecting-to-postgres), [Supabase Spring Boot quickstart](https://supabase.com/docs/guides/getting-started/quickstarts/spring-boot)

```dotenv
DB_URL=jdbc:postgresql://POOLER_HOST:5432/postgres?sslmode=require
DB_USERNAME=postgres.PROJECT_REF
DB_PASSWORD=your-database-password
JWT_SECRET=your-random-base64-secret
ADMIN_EMAIL=admin@example.com
ADMIN_PASSWORD=your-initial-admin-password
```

Generate the JWT secret with `openssl rand -base64 48`. For certificate and hostname verification, use `sslmode=verify-full&sslrootcert=/path/in/container/supabase.cer` and mount the downloaded CA certificate at that path. The database user needs sufficient privileges for Flyway to create and migrate the `chargeharbour` schema. Keep the application schema private to this backend. Spaces and shell metacharacters in secrets should be quoted using Compose environment-file syntax. [Supabase TLS guide](https://supabase.com/docs/guides/platform/ssl-enforcement)

```bash
cd Backend
docker compose --env-file .env.supabase -p chargeharbour-supabase -f compose.supabase.yaml up -d --build --wait
```

Set `APP_PORT` to a different port if the local demo is running. This Compose configuration uses the base migrations and bootstraps an administrator when both admin variables are supplied. Bootstrap leaves the password of an existing administrator intact. For local Java development, run `cd Backend` followed by `./mvnw spring-boot:run` with `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` exported. Use `SPRING_PROFILES_ACTIVE=demo` against a dedicated demo database. JDBC settings, pool size, JWT lifetime, allowed browser origins, and reconciliation frequency are defined in [application.yaml](Backend/src/main/resources/application.yaml).

## REST API

Requests and responses are JSON. Provide `Authorization: Bearer <accessToken>` for protected routes. Registration always assigns the driver role. Drivers can manage their own reservations and sessions. Administrators can act on reservations across stations, and can manage stations and chargers. Public catalog routes support discovery without an account.

Paths below start with `/api/v1`.

| Method and path | Access | Behavior |
| --- | --- | --- |
| `POST /auth/register` | Public | Registers with `email`, `displayName`, and `password`. Returns a JWT and profile with `201`. |
| `POST /auth/login` | Public | Accepts `email` and `password`. Returns a JWT and profile. |
| `GET /auth/me`, `PATCH /auth/me` | Account | Retrieves the profile or updates `displayName`. |
| `GET /stations`, `GET /stations/{id}` | Public | Lists active stations, optionally filtering by `q`, or fetches a known station. |
| `GET /stations/{id}/chargers`, `GET /chargers/{id}` | Public | Lists chargers, optionally filtering by `connector`, or fetches a charger. |
| `GET /chargers/{id}/availability?from=…&to=…` | Public | Evaluates one time window, including station power headroom. |
| `GET /chargers/{id}/slots?from=…&to=…&minutes=30` | Public | Evaluates consecutive fixed-length slots within a window of up to 24 hours. |
| `POST /reservations` | Driver | Holds a charger. Requires an `Idempotency-Key` header and `chargerId`, `startsAt`, and `endsAt`. |
| `GET /reservations` | Account | Lists the signed-in account's reservations. |
| `GET /reservations/{id}` | Owner, admin | Retrieves the reservation and next deadline. |
| `POST /reservations/{id}/confirm`, `/check-in`, `/cancel` | Owner, admin | Transitions the reservation. |
| `POST /reservations/{id}/session/start`, `/session/complete` | Owner, admin | Starts or finishes simulated charging. |
| `GET /reservations/{id}/session` | Owner, admin | Returns the current session or its final metering totals. |
| `GET /admin/stations`, `POST /admin/stations` | Admin | Lists all stations, including inactive ones, or creates a station. |
| `PUT /admin/stations/{id}` | Admin | Updates station metadata, power limit, or active flag. |
| `POST /admin/stations/{id}/chargers` | Admin | Adds a charger to the station. |
| `PUT /admin/chargers/{id}`, `PATCH /admin/chargers/{id}/status` | Admin | Updates charger settings or changes its operational status. |
| `GET /admin/stations/{id}/reservations` | Admin | Lists station reservations, optionally filtering by `status`. |
| `GET /admin/stations/{id}/dashboard` | Admin | Returns charger counts, reservation totals by status, and session and metering totals. |

Lists support zero-based `page` and `size` up to 100. Responses expose `items`, `page`, `size`, `totalItems`, and `totalPages`. Errors use `application/problem+json` with a machine-readable `code`. Use `400` for invalid input, `401` for authentication failure, `403` for role restrictions, `404` for missing or inaccessible resources, and `409` for business conflicts. Availability replies give an `available` boolean and a `reason`, including `CHARGER_RESERVED` and `STATION_CAPACITY_EXCEEDED`. Availability is a point-in-time read. Creating a reservation rechecks it within a write transaction.

### Create and confirm a reservation

This example uses `jq` and a charger ID from discovery to reserve a 30-minute window starting in 30 minutes. Registration passwords must have at least 12 characters and at most 72 UTF-8 bytes.

```bash
BASE=http://localhost:8080/api/v1
CHARGER_ID=1
TOKEN=$(curl -fsS -X POST "$BASE/auth/register" \
  -H 'Content-Type: application/json' \
  -d '{"email":"driver@example.test","displayName":"Demo Driver","password":"DemoDriver-2026!"}' | jq -r .accessToken)

BOOKING=$(jq -n --argjson now "$(date +%s)" --argjson charger "$CHARGER_ID" \
  '{chargerId: $charger, startsAt: ($now + 1800 | todateiso8601), endsAt: ($now + 3600 | todateiso8601)}')
RESERVATION=$(curl -fsS -X POST "$BASE/reservations" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $(openssl rand -hex 16)" -d "$BOOKING" | jq -r .id)

curl -fsS -X POST "$BASE/reservations/$RESERVATION/confirm" -H "Authorization: Bearer $TOKEN"
```

Use the reservation ID from the create response for subsequent requests. First creation returns `201 Created` and a `Location` header. Matching retries return `200 OK`, the reservation's current representation, and `Idempotent-Replayed: true`. Reusing the key for a different charger or window returns `409 IDEMPOTENCY_KEY_REUSED`. Keys are scoped to one driver and retained with the reservation.

Station and charger create requests wrap settings alongside an immutable `code`. A station accepts `{"code":"PUN-DMO","settings":{"name":"Demo station","address":"Main Road","city":"Pune","powerLimitKw":120,"active":true}}`. A charger accepts `{"code":"EV-01","settings":{"connector":"CCS2","powerKw":60,"pricePerKwh":18,"status":"AVAILABLE"}}`. PUT requests accept the settings object directly. Connectors include `CCS2`, `TYPE2`, `CHADEMO`, and `NACS`. Operational statuses are `AVAILABLE`, `OFFLINE`, and `MAINTENANCE`.

### Lifecycle and metering

- Reserve a 15-minute to eight-hour window within the next 30 days. Timestamps accept up to millisecond precision and are normalized to UTC. A pending hold expires after ten minutes or at the check-in deadline, whichever comes first.
- Confirm the hold, then check in and start charging from the reservation start until 15 minutes afterward or until the slot ends, whichever comes first. Confirmed or checked-in bookings expire if charging does not start before that deadline.
- Cancel a pending, confirmed, or checked-in reservation to release its allocation. Once charging starts, complete the session to release the remaining window. A background job also completes active sessions at the booked end and expires unused holds. Persisted status can lag a deadline by the reconciliation interval, which defaults to 30 seconds.
- Simulated consumption uses elapsed seconds and the booked kW. Estimated cost uses the booked rate in INR. Session reads show current estimates and completion stores final readings rounded to three decimals for kWh and two for cost.

### WebSocket

Connect to `ws://localhost:8080/ws` in the demo, or `wss://…/ws` behind TLS. Within ten seconds, send an authentication frame.

```json
{"type":"authenticate","token":"<accessToken>"}
```

The server returns `{"type":"authenticated","expiresAt":"…"}`. The socket closes after the JWT expires. Set `ALLOWED_ORIGINS` to a comma-separated list of trusted browser origins for a separately hosted frontend.

Authenticated clients get `station.changed` and `availability.changed` messages. A change to one charger can affect availability across its station through the shared power budget. Reservation owners and administrators also receive `reservation.changed` and `session.changed` with the committed `status`. Messages include `stationId`, `occurredAt`, and relevant resource IDs. Delivery is post-commit, best effort, and local to the backend process. Clients should refresh on reconnect and fetch current availability and live metering through REST.

## Architecture and persistence

| Layer | Responsibility |
| --- | --- |
| Controllers and DTOs | HTTP routing, request validation, stable representations, and centralized problem responses |
| Services | Authorization by resource, state transitions, transactions, power allocation, and simulated metering |
| Repositories and entities | Spring Data JPA queries, row locking, and persistence mappings |
| PostgreSQL and Flyway | Schema migrations, referential integrity, indexes, and hard constraints |
| Security and WebSockets | BCrypt password hashes, JWT validation, role restrictions, and post-commit notifications |

`users` owns driver identity and roles. `stations` stores the site power limit. `chargers` belongs to a station and stores connector, rating, tariff, and operational status. `reservations` references the driver, station, and charger, snapshots the allocated power and tariff, and stores lifecycle timestamps. `charging_sessions` has a unique reservation reference and stores elapsed time, consumption, and cost.

Reservation creation locks the driver row before reading the idempotency key, then locks the station row before reading allocations or inserting. Other capacity-affecting transactions lock the station row. This serializes conflicting writes across API instances sharing PostgreSQL and allows writes for independent stations and drivers to proceed in parallel. A sweep over start and end times checks peak simultaneous allocated power. Station and charger edits use the same lock and reject changes that conflict with live allocations.

Half-open windows `[start, end)` allow adjacent bookings on the same charger. PostgreSQL enforces this independently with an exclusion constraint over the charger ID represented as a singleton bigint range and the reservation's timestamp range. Both use built-in GiST operators. A unique constraint scopes idempotency keys to drivers and a partial unique index permits one active session per charger. Station-window, driver-history, and deadline indexes support availability and reconciliation queries. [PostgreSQL range and exclusion constraints](https://www.postgresql.org/docs/18/rangetypes.html#RANGETYPES-CONSTRAINT)

The station row is the write contention boundary and the application service is the writer responsible for enforcing the total station budget. PostgreSQL enforces charger overlap and active-session uniqueness even when a write bypasses the service. The default deployment runs one API process for WebSocket delivery. Docker Compose emits ECS-formatted logs and the Actuator health endpoint reports application and database status.

## Tests

```bash
cd Backend
./mvnw test       # Unit tests
./scripts/test.sh # Unit and live PostgreSQL integration tests
```

Tests use JUnit 5 and Mockito. The integration runner starts a disposable PostgreSQL 17 instance on an ephemeral port, runs Flyway, starts HTTP and WebSocket servers on an ephemeral port, and removes the database container on exit. Tests exercise concurrent same-charger and station-power requests, retry and payload mismatch semantics, database-level overlap enforcement, driver and admin workflows, deadline reconciliation, simulated metering, and WebSocket event authorization. A controllable clock advances lifecycle tests without waiting for real booking times. Reports are written to `target/surefire-reports` and `target/failsafe-reports`.

## Frontend

React loads station and charger records from the Spring API. The demo profile seeds PostgreSQL through Flyway. Create a driver account in the app, or sign in with the demo administrator above. Both roles receive authenticated WebSocket updates.

From the repository root:

```bash
./Backend/scripts/start.sh
cd Frontend
npm ci
npm run dev
```

Open the local URL printed by Vite. The dev server proxies `/api` and `/ws` to port 8080. Set `CHARGEHARBOUR_API_TARGET` before starting Vite to use a different API origin. For a production bundle, run `npm run build` and serve `Frontend/dist` behind the same origin as the REST API and WebSocket routes.

Frontend screens live in `Frontend/src/features`, shared presentation in `Frontend/src/components`, and API and session handling in `Frontend/src/api`. Run `npm run lint` from `Frontend` to check the code.

### Browser system test

Run the test against a separate demo database. The browser test creates unique station and driver records and exercises both roles through the Vite proxy.

```bash
APP_PORT=18089 COMPOSE_PROJECT_NAME=chargeharbour-system ./Backend/scripts/start.sh
cd Frontend
npm ci
npx playwright install chromium
npm run test:system
```

Set `PLAYWRIGHT_CHANNEL=chrome` to use an installed Chrome browser. Playwright starts its own Vite server on port 5178.
