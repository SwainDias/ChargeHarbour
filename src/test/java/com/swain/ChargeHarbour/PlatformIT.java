package com.swain.ChargeHarbour;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlatformIT {

    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");
    private static final Instant START = NOW.plusSeconds(20 * 60);
    private static final Instant END = START.plusSeconds(30 * 60);
    private static final String PASSWORD = "Driver-Test-2026!";
    private static final String BASE = "/api/v1";
    private static final String RESERVATIONS = BASE + "/reservations";
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private ConfigurableApplicationContext app;
    private int port;
    private ObjectMapper json;
    private JdbcTemplate jdbc;
    private AdjustableClock clock;

    @BeforeAll
    void startApplication() {
        app = new SpringApplicationBuilder(ChargeHarbourApplication.class, TestClockConfiguration.class)
                .profiles("demo")
                .run(
                        "--server.port=0",
                        "--spring.datasource.url=" + requireEnvironment("CHARGEHARBOUR_TEST_DB_URL"),
                        "--spring.datasource.username=chargeharbour",
                        "--spring.datasource.password=" + requireEnvironment("CHARGEHARBOUR_TEST_DB_PASSWORD"),
                        "--chargeharbour.jwt-secret=Y29udHJvbGxlZC10ZXN0LXNlY3JldC1hdC1sZWFzdC0zMi1ieXRlcw==",
                        "--chargeharbour.admin-email=admin@example.test",
                        "--chargeharbour.admin-password=DemoAdmin-2026!",
                        "--chargeharbour.reconcile-interval=PT0.2S",
                        "--chargeharbour.token-lifetime=PT1H"
                );
        port = app.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
        json = app.getBean(ObjectMapper.class);
        jdbc = app.getBean(JdbcTemplate.class);
        clock = app.getBean(AdjustableClock.class);
    }

    @AfterAll
    void stopApplication() {
        if (app != null) {
            app.close();
        }
    }

    @BeforeEach
    void resetClock() {
        clock.set(NOW);
    }

    @Test
    void discoversSeedDataAndEnforcesAccountAndRoleRules() {
        var discovery = request("GET", BASE + "/stations?q=Mumbai&size=1", null, null, null).expect(200);
        assertThat(discovery.path("items").size()).isEqualTo(1);
        assertThat(discovery.path("totalItems").asLong()).isGreaterThanOrEqualTo(2);
        request("GET", BASE + "/stations?size=101", null, null, null).expectCode(400, "INVALID_REQUEST");
        request("GET", BASE + "/auth/me", null, null, null).expectCode(401, "UNAUTHORIZED");
        request("GET", BASE + "/auth/me", "invalid-token", null, null).expectCode(401, "UNAUTHORIZED");
        request("POST", BASE + "/auth/register", null, Map.of("email", "invalid"), null)
                .expectCode(400, "VALIDATION_FAILED");

        String email = UUID.randomUUID() + "@example.test";
        String driver = register(email);
        request("POST", BASE + "/auth/register", null, registration(email.toUpperCase(Locale.ROOT)), null)
                .expectCode(409, "EMAIL_TAKEN");
        request("POST", BASE + "/auth/login", null, Map.of("email", email, "password", "wrong-password"), null)
                .expectCode(401, "INVALID_CREDENTIALS");
        String loggedIn = login(email, PASSWORD);
        assertThat(request("GET", BASE + "/auth/me", loggedIn, null, null).expect(200).path("email").asText())
                .isEqualTo(email);
        assertThat(request("PATCH", BASE + "/auth/me", driver, Map.of("displayName", "Updated Driver"), null)
                .expect(200).path("displayName").asText()).isEqualTo("Updated Driver");
        request("GET", BASE + "/admin/stations", driver, null, null).expectCode(403, "FORBIDDEN");
        request("POST", RESERVATIONS, admin(), booking(1, START, END), "admin-key").expectCode(403, "FORBIDDEN");
        request("POST", RESERVATIONS, driver, booking(1, START, END), null).expectCode(400, "INVALID_REQUEST");
    }

    @Test
    void runsDriverLifecycleAndReportsSimulatedEnergyAndCost() {
        String admin = admin();
        long station = station(admin, 100);
        long charger = charger(admin, station, 60);
        String driver = driver();
        String other = driver();
        String key = UUID.randomUUID().toString();
        var created = reserve(driver, key, charger, START, END);
        long id = created.expect(201).path("id").asLong();
        assertThat(created.raw.headers().firstValue("Location")).contains(RESERVATIONS + "/" + id);
        assertThat(status("GET", RESERVATIONS + "/" + id, driver)).isEqualTo("PENDING");
        request("GET", RESERVATIONS + "/" + id, other, null, null).expectCode(404, "NOT_FOUND");
        assertThat(request("GET", RESERVATIONS, driver, null, null).expect(200).path("totalItems").asInt()).isEqualTo(1);
        assertThat(availability(charger, START, END)).isEqualTo("CHARGER_RESERVED");
        assertThat(availability(charger, END, END.plusSeconds(900))).isEqualTo("AVAILABLE");

        request("POST", RESERVATIONS + "/" + id + "/session/start", driver, null, null)
                .expectCode(409, "INVALID_RESERVATION_STATE");
        assertThat(action(id, "/confirm", driver).path("status").asText()).isEqualTo("CONFIRMED");
        request("POST", RESERVATIONS + "/" + id + "/check-in", driver, null, null)
                .expectCode(409, "CHECK_IN_TOO_EARLY");
        assertThat(reserve(driver, key, charger, START, END).expect(200).path("status").asText()).isEqualTo("CONFIRMED");

        clock.set(START);
        assertThat(action(id, "/check-in", driver).path("status").asText()).isEqualTo("CHECKED_IN");
        long sessionId = action(id, "/session/start", driver).path("id").asLong();
        assertThat(action(id, "/session/start", driver).path("id").asLong()).isEqualTo(sessionId);
        request("POST", RESERVATIONS + "/" + id + "/cancel", driver, null, null)
                .expectCode(409, "INVALID_RESERVATION_STATE");
        clock.set(START.plusSeconds(600));
        var live = request("GET", RESERVATIONS + "/" + id + "/session", driver, null, null).expect(200);
        assertThat(live.path("durationSeconds").asLong()).isEqualTo(600);
        assertThat(live.path("energyKwh").decimalValue()).isEqualByComparingTo("10");
        var completed = action(id, "/session/complete", driver);
        assertThat(completed.path("status").asText()).isEqualTo("COMPLETED");
        assertThat(completed.path("estimatedCost").decimalValue()).isEqualByComparingTo("180");
        assertThat(action(id, "/session/complete", admin).path("id").asLong()).isEqualTo(sessionId);
        assertThat(availability(charger, START.plusSeconds(601), END)).isEqualTo("AVAILABLE");

        var stats = request("GET", BASE + "/admin/stations/" + station + "/dashboard", admin, null, null).expect(200);
        assertThat(stats.path("reservations").path("COMPLETED").asInt()).isEqualTo(1);
        assertThat(stats.path("completedSessions").asInt()).isEqualTo(1);
        assertThat(stats.path("completedEnergyKwh").decimalValue()).isEqualByComparingTo("10");
    }

    @Test
    void concurrentSameChargerRequestsHaveExactlyOneWinnerAndDatabaseRejectsBypass() throws Exception {
        String admin = admin();
        long station = station(admin, 120);
        long charger = charger(admin, station, 60);
        String first = driver();
        String second = driver();
        var results = race(() -> reserve(first, "driver-a", charger, START, END),
                () -> reserve(second, "driver-b", charger, START.plusSeconds(60), END.plusSeconds(60)));
        assertThat(results.stream().map(Reply::statusCode)).containsExactlyInAnyOrder(201, 409);
        results.stream().filter(reply -> reply.statusCode() == 409).findFirst().orElseThrow()
                .expectCode(409, "CHARGER_RESERVED");
        long winner = results.stream().filter(reply -> reply.statusCode() == 201).findFirst().orElseThrow()
                .body().path("id").asLong();
        assertThatThrownBy(() -> jdbc.update("""
                insert into chargeharbour.reservations
                  (driver_id, station_id, charger_id, idempotency_key, starts_at, ends_at, status,
                   deadline_at, power_kw, price_per_kwh, created_at, updated_at)
                select driver_id, station_id, charger_id, 'bypass', starts_at, ends_at, status,
                       deadline_at, power_kw, price_per_kwh, created_at, updated_at
                from chargeharbour.reservations where id = ?
                """, winner)).hasRootCauseInstanceOf(java.sql.SQLException.class)
                .hasStackTraceContaining("reservations_charger_time_excl");
    }

    @Test
    void stationBudgetSerializesCompetingRequestsOnDifferentChargers() throws Exception {
        String admin = admin();
        long station = station(admin, 90);
        long firstCharger = charger(admin, station, 60);
        long secondCharger = charger(admin, station, 60);
        String firstDriver = driver();
        String secondDriver = driver();
        var results = race(() -> reserve(firstDriver, "power", firstCharger, START, END),
                () -> reserve(secondDriver, "power", secondCharger, START, END));
        assertThat(results.stream().map(Reply::statusCode)).containsExactlyInAnyOrder(201, 409);
        results.stream().filter(reply -> reply.statusCode() == 409).findFirst().orElseThrow()
                .expectCode(409, "STATION_CAPACITY_EXCEEDED");
        long winnerId = results.stream().filter(reply -> reply.statusCode() == 201).findFirst().orElseThrow()
                .body().path("id").asLong();
        assertThat(action(winnerId, "/cancel", admin).path("status").asText()).isEqualTo("CANCELLED");
        assertThat(availability(firstCharger, START, END)).isEqualTo("AVAILABLE");
        assertThat(availability(secondCharger, START, END)).isEqualTo("AVAILABLE");
    }

    @Test
    void concurrentIdempotencyCoordinatesRetriesAcrossStations() throws Exception {
        String admin = admin();
        long first = charger(admin, station(admin, 90), 60);
        long second = charger(admin, station(admin, 90), 60);
        String driver = driver();
        var replayed = race(() -> reserve(driver, "retry", first, START, END),
                () -> reserve(driver, "retry", first, START, END));
        assertThat(replayed.stream().map(Reply::statusCode)).containsExactlyInAnyOrder(201, 200);
        assertThat(replayed.stream().map(r -> r.body().path("id").asLong()).distinct()).hasSize(1);
        assertThat(replayed.stream().filter(r -> r.statusCode() == 200).findFirst().orElseThrow()
                .raw.headers().firstValue("Idempotent-Replayed")).contains("true");

        var mismatched = race(() -> reserve(driver, "same-key", first, END, END.plusSeconds(1800)),
                () -> reserve(driver, "same-key", second, END, END.plusSeconds(1800)));
        assertThat(mismatched.stream().map(Reply::statusCode)).containsExactlyInAnyOrder(201, 409);
        mismatched.stream().filter(reply -> reply.statusCode() == 409).findFirst().orElseThrow()
                .expectCode(409, "IDEMPOTENCY_KEY_REUSED");
        assertThat(request("GET", RESERVATIONS, driver, null, null).expect(200).path("totalItems").asInt()).isEqualTo(2);
    }

    @Test
    void expirationReleasesHoldsAndAutomaticallyStopsAtTheBookedEnd() {
        String admin = admin();
        long charger = charger(admin, station(admin, 90), 60);
        String driver = driver();
        long pending = reserve(driver, "expiring-hold", charger, START, END).expect(201).path("id").asLong();
        long noShow = reserve(driver, "no-show", charger, END, END.plusSeconds(1800)).expect(201).path("id").asLong();
        action(noShow, "/confirm", driver);

        clock.set(NOW.plusSeconds(601));
        awaitStatus(pending, driver, "EXPIRED");
        long autoStop = reserve(driver, "auto-stop", charger, START, END).expect(201).path("id").asLong();
        action(autoStop, "/confirm", driver);
        clock.set(START);
        action(autoStop, "/check-in", driver);
        action(autoStop, "/session/start", driver);

        clock.set(END.plusSeconds(901));
        request("GET", RESERVATIONS + "/" + autoStop, admin, null, null).expectCode(401, "UNAUTHORIZED");
        String freshToken = admin();
        awaitStatus(autoStop, freshToken, "COMPLETED");
        awaitStatus(noShow, freshToken, "EXPIRED");
        var session = request("GET", RESERVATIONS + "/" + autoStop + "/session", freshToken, null, null).expect(200);
        assertThat(session.path("endedAt").asText()).isEqualTo(END.toString());
        assertThat(session.path("durationSeconds").asLong()).isEqualTo(1800);
    }

    @Test
    void administersStationsAndProtectsLiveBookingsDuringChanges() {
        String admin = admin();
        long station = station(admin, 120);
        long first = charger(admin, station, 60);
        long second = charger(admin, station, 60);
        String driver = driver();
        long reservationId = reserve(driver, "live", first, START, END).expect(201).path("id").asLong();
        long secondId = reserve(driver, "live-2", second, START, END).expect(201).path("id").asLong();
        String stationPath = BASE + "/admin/stations/" + station;
        String chargerPath = BASE + "/admin/chargers/" + first;
        request("PUT", stationPath, admin, stationSettings(90, true), null).expectCode(409, "STATION_CAPACITY_TOO_LOW");
        request("PUT", stationPath, admin, stationSettings(120, false), null).expectCode(409, "STATION_HAS_RESERVATIONS");
        request("PATCH", chargerPath + "/status", admin, Map.of("status", "MAINTENANCE"), null)
                .expectCode(409, "CHARGER_HAS_RESERVATIONS");
        var adminList = request("GET", stationPath + "/reservations?status=PENDING", admin, null, null).expect(200);
        assertThat(adminList.path("totalItems").asLong()).isEqualTo(2);
        action(reservationId, "/cancel", admin);
        action(secondId, "/cancel", driver);
        request("PATCH", chargerPath + "/status", admin, Map.of("status", "MAINTENANCE"), null).expect(200);
        assertThat(availability(first, START, END)).isEqualTo("CHARGER_UNAVAILABLE");
        request("PUT", stationPath, admin, stationSettings(90, false), null).expect(200);
        assertThat(availability(second, START, END)).isEqualTo("STATION_INACTIVE");
        var slots = request("GET", BASE + "/chargers/" + second + "/slots?from=" + START + "&to=" + END + "&minutes=15",
                null, null, null).expect(200);
        assertThat(slots.path("slots").size()).isEqualTo(2);
        assertThat(slots.path("slots").get(0).path("reason").asText()).isEqualTo("STATION_INACTIVE");
    }

    @Test
    void websocketOnlyDeliversPrivateUpdatesToOwnerAndAdmin() throws Exception {
        String admin = admin();
        long station = station(admin, 90);
        long charger = charger(admin, station, 60);
        String first = driver();
        String second = driver();
        try (var owner = connect(first); var visitor = connect(second); var operator = connect(admin)) {
            long id = reserve(first, "socket", charger, START, END).expect(201).path("id").asLong();
            assertThat(owner.event("reservation.changed", station).path("reservationId").asLong()).isEqualTo(id);
            assertThat(operator.event("reservation.changed", station).path("reservationId").asLong()).isEqualTo(id);
            assertThat(visitor.event("availability.changed", station).has("reservationId")).isFalse();
            action(id, "/confirm", first);
            assertThat(owner.event("reservation.changed", station).path("reservationId").asLong()).isEqualTo(id);
            clock.set(START);
            action(id, "/check-in", first);
            action(id, "/session/start", first);
            var activeSession = owner.event("session.changed", station);
            assertThat(activeSession.path("sessionId").asLong()).isPositive();
            assertThat(activeSession.path("status").asText()).isEqualTo("ACTIVE");
            assertThat(operator.event("session.changed", station).path("reservationId").asLong()).isEqualTo(id);
            assertThat(visitor.messages.poll(600, TimeUnit.MILLISECONDS)).isNull();
            action(id, "/session/complete", first);
            assertThat(owner.event("session.changed", station).path("status").asText()).isEqualTo("COMPLETED");
            assertThat(visitor.event("availability.changed", station).has("status")).isFalse();
        }
    }

    private void awaitStatus(long id, String token, String expected) {
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(status("GET", RESERVATIONS + "/" + id, token)).isEqualTo(expected));
    }

    private String status(String method, String path, String token) {
        return request(method, path, token, null, null).expect(200).path("status").asText();
    }

    private JsonNode action(long id, String action, String token) {
        return request("POST", RESERVATIONS + "/" + id + action, token, null, null).expect(200);
    }

    private String availability(long charger, Instant from, Instant to) {
        return request("GET", BASE + "/chargers/" + charger + "/availability?from=" + from + "&to=" + to, null, null, null)
                .expect(200).path("reason").asText();
    }

    private Reply reserve(String token, String key, long charger, Instant from, Instant to) {
        return request("POST", RESERVATIONS, token, booking(charger, from, to), key);
    }

    private long station(String token, int capacity) {
        var payload = Map.of("code", "TEST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT),
                "settings", stationSettings(capacity, true));
        return request("POST", BASE + "/admin/stations", token, payload, null).expect(201).path("id").asLong();
    }

    private long charger(String token, long station, int kw) {
        var payload = Map.of("code", "EV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT),
                "settings", Map.of("connector", "CCS2", "powerKw", kw, "pricePerKwh", 18, "status", "AVAILABLE"));
        return request("POST", BASE + "/admin/stations/" + station + "/chargers", token, payload, null)
                .expect(201).path("id").asLong();
    }

    private String driver() {
        return register(UUID.randomUUID() + "@example.test");
    }

    private String register(String email) {
        return request("POST", BASE + "/auth/register", null, registration(email), null)
                .expect(201).path("accessToken").asText();
    }

    private String admin() {
        return login("admin@example.test", "DemoAdmin-2026!");
    }

    private String login(String email, String password) {
        return request("POST", BASE + "/auth/login", null, Map.of("email", email, "password", password), null)
                .expect(200).path("accessToken").asText();
    }

    private Reply request(String method, String path, String token, Object payload, String key) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(10));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (key != null) {
            builder.header("Idempotency-Key", key);
        }
        if (payload != null) {
            builder.header("Content-Type", "application/json");
        }
        builder.method(method, payload == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)));
        try {
            return new Reply(CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString()));
        } catch (Exception error) {
            throw new AssertionError("HTTP request failed: " + method + " " + path, error);
        }
    }

    private SocketProbe connect(String token) throws Exception {
        var probe = new SocketProbe();
        probe.socket = CLIENT.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(5))
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws"), probe).get(5, TimeUnit.SECONDS);
        probe.socket.sendText(json.writeValueAsString(Map.of("type", "authenticate", "token", token)), true)
                .get(5, TimeUnit.SECONDS);
        assertThat(probe.next().path("type").asText()).isEqualTo("authenticated");
        return probe;
    }

    private static List<Reply> race(Supplier<Reply> first, Supplier<Reply> second) throws Exception {
        try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
            var ready = new CountDownLatch(2);
            var start = new CountDownLatch(1);
            var futures = List.of(first, second).stream().map(operation -> workers.submit(() -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new AssertionError("Race did not start");
                }
                return operation.get();
            })).toList();
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return List.of(futures.get(0).get(15, TimeUnit.SECONDS), futures.get(1).get(15, TimeUnit.SECONDS));
        }
    }

    private static Map<String, Object> booking(long charger, Instant from, Instant to) {
        return Map.of("chargerId", charger, "startsAt", from.toString(), "endsAt", to.toString());
    }

    private static Map<String, Object> stationSettings(int capacity, boolean active) {
        return Map.of("name", "Integration station", "address", "Test street", "city", "Test city",
                "powerLimitKw", capacity, "active", active);
    }

    private static Map<String, String> registration(String email) {
        return Map.of("email", email, "password", PASSWORD, "displayName", "Test Driver");
    }

    private static String requireEnvironment(String name) {
        return Objects.requireNonNull(System.getenv(name), "Set " + name + " or run scripts/test.sh");
    }

    private final class Reply {

        private final HttpResponse<String> raw;

        private Reply(HttpResponse<String> raw) {
            this.raw = raw;
        }

        int statusCode() {
            return raw.statusCode();
        }

        JsonNode body() {
            return json.readTree(raw.body());
        }

        JsonNode expect(int code) {
            assertThat(statusCode()).withFailMessage("HTTP %s for %s: %s", statusCode(), raw.uri(), raw.body()).isEqualTo(code);
            return body();
        }

        void expectCode(int status, String code) {
            JsonNode problem = expect(status);
            assertThat(raw.headers().firstValue("Content-Type")).hasValueSatisfying(value ->
                    assertThat(value).startsWith("application/problem+json"));
            assertThat(problem.path("code").asText()).isEqualTo(code);
        }
    }

    private final class SocketProbe implements WebSocket.Listener, AutoCloseable {

        private final LinkedBlockingQueue<String> messages = new LinkedBlockingQueue<>();
        private final StringBuilder fragments = new StringBuilder();
        private WebSocket socket;

        @Override
        public CompletionStage<?> onText(WebSocket connection, CharSequence data, boolean last) {
            fragments.append(data);
            if (last) {
                messages.add(fragments.toString());
                fragments.setLength(0);
            }
            connection.request(1);
            return null;
        }

        JsonNode next() throws InterruptedException {
            String message = messages.poll(5, TimeUnit.SECONDS);
            assertThat(message).as("WebSocket message").isNotNull();
            return json.readTree(message);
        }

        JsonNode event(String type, long station) throws InterruptedException {
            for (int i = 0; i < 12; i++) {
                var event = next();
                if (event.path("stationId").asLong() == station && event.path("type").asText().equals(type)) {
                    return event;
                }
            }
            throw new AssertionError("Did not receive " + type);
        }

        @Override
        public void close() {
            socket.abort();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class TestClockConfiguration {

        @Bean
        @Primary
        AdjustableClock testClock() {
            return new AdjustableClock();
        }
    }

    static final class AdjustableClock extends Clock {

        private final AtomicReference<Instant> current = new AtomicReference<>(NOW);

        void set(Instant value) {
            current.set(value);
        }

        @Override
        public Instant instant() {
            return current.get();
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant(), zone);
        }
    }
}
