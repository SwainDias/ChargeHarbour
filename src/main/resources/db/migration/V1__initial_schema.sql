CREATE TABLE users (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email varchar(254) NOT NULL UNIQUE,
    display_name varchar(100) NOT NULL,
    password_hash varchar(100) NOT NULL,
    role varchar(16) NOT NULL CHECK (role IN ('DRIVER', 'ADMIN')),
    CONSTRAINT users_email_normalized CHECK (email = lower(email))
);

CREATE TABLE stations (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code varchar(32) NOT NULL UNIQUE,
    name varchar(120) NOT NULL,
    address varchar(255) NOT NULL,
    city varchar(100) NOT NULL,
    power_limit_kw numeric(8,2) NOT NULL CHECK (power_limit_kw > 0),
    active boolean NOT NULL
);

CREATE TABLE chargers (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    station_id bigint NOT NULL REFERENCES stations(id),
    code varchar(32) NOT NULL,
    connector varchar(16) NOT NULL CHECK (connector IN ('CCS2', 'TYPE2', 'CHADEMO', 'NACS')),
    power_kw numeric(8,2) NOT NULL CHECK (power_kw > 0),
    price_per_kwh numeric(8,2) NOT NULL CHECK (price_per_kwh >= 0),
    status varchar(20) NOT NULL CHECK (status IN ('AVAILABLE', 'OFFLINE', 'MAINTENANCE')),
    UNIQUE (station_id, code),
    UNIQUE (id, station_id)
);

CREATE TABLE reservations (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    driver_id bigint NOT NULL REFERENCES users(id),
    station_id bigint NOT NULL REFERENCES stations(id),
    charger_id bigint NOT NULL,
    idempotency_key varchar(128) NOT NULL,
    starts_at timestamptz NOT NULL,
    ends_at timestamptz NOT NULL,
    status varchar(20) NOT NULL CHECK (status IN
        ('PENDING', 'CONFIRMED', 'CHECKED_IN', 'CHARGING', 'COMPLETED', 'CANCELLED', 'EXPIRED')),
    deadline_at timestamptz,
    power_kw numeric(8,2) NOT NULL CHECK (power_kw > 0),
    price_per_kwh numeric(8,2) NOT NULL CHECK (price_per_kwh >= 0),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    UNIQUE (driver_id, idempotency_key),
    UNIQUE (id, charger_id),
    FOREIGN KEY (charger_id, station_id) REFERENCES chargers(id, station_id),
    CHECK (ends_at > starts_at),
    CHECK ((deadline_at IS NOT NULL) = (status IN ('PENDING', 'CONFIRMED', 'CHECKED_IN', 'CHARGING'))),
    CONSTRAINT reservations_charger_time_excl EXCLUDE USING gist (
        int8range(charger_id, charger_id, '[]') WITH &&,
        tstzrange(starts_at, ends_at, '[)') WITH &&
    ) WHERE (deadline_at IS NOT NULL)
);

CREATE INDEX reservations_driver_start_idx ON reservations (driver_id, starts_at DESC, id DESC);
CREATE INDEX reservations_station_start_idx ON reservations (station_id, starts_at DESC, id DESC);
CREATE INDEX reservations_active_station_start_idx ON reservations (station_id, starts_at)
    INCLUDE (ends_at, charger_id, power_kw, deadline_at) WHERE deadline_at IS NOT NULL;
CREATE INDEX reservations_deadline_idx ON reservations (deadline_at, station_id) WHERE deadline_at IS NOT NULL;

CREATE TABLE charging_sessions (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reservation_id bigint NOT NULL UNIQUE,
    charger_id bigint NOT NULL,
    status varchar(16) NOT NULL CHECK (status IN ('ACTIVE', 'COMPLETED')),
    started_at timestamptz NOT NULL,
    ended_at timestamptz,
    duration_seconds bigint NOT NULL CHECK (duration_seconds >= 0),
    energy_kwh numeric(12,3) NOT NULL CHECK (energy_kwh >= 0),
    estimated_cost numeric(16,2) NOT NULL CHECK (estimated_cost >= 0),
    FOREIGN KEY (reservation_id, charger_id) REFERENCES reservations(id, charger_id),
    CHECK ((ended_at IS NOT NULL) = (status = 'COMPLETED')),
    CHECK (ended_at >= started_at)
);

CREATE UNIQUE INDEX charging_sessions_one_active_per_charger_idx
    ON charging_sessions (charger_id) WHERE status = 'ACTIVE';
