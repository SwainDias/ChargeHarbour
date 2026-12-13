package com.swain.ChargeHarbour.realtime;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.swain.ChargeHarbour.config.Actor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class ChangeSocket extends TextWebSocketHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChangeSocket.class);
    private static final Duration AUTH_TIMEOUT = Duration.ofSeconds(10);
    private final Map<String, Connection> connections = new ConcurrentHashMap<>();
    private final JwtDecoder tokens;
    private final ObjectMapper json;
    private final Clock clock;

    public ChangeSocket(JwtDecoder tokens, ObjectMapper json, Clock clock) {
        this.tokens = tokens;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.setTextMessageSizeLimit(4096);
        WebSocketSession guarded = new ConcurrentWebSocketSessionDecorator(session, 3000, 32 * 1024);
        connections.put(session.getId(), new Connection(guarded, System.nanoTime()));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        var connection = connections.get(session.getId());
        if (connection == null) {
            return;
        }
        if (connection.identity != null || connection.authenticationTimedOut()) {
            close(connection, CloseStatus.POLICY_VIOLATION.withReason("Expected one authentication message"));
            return;
        }

        try {
            var request = json.readValue(message.getPayload(), Authentication.class);
            if (request == null || !"authenticate".equals(request.type()) || request.token() == null
                    || request.token().isBlank()) {
                close(connection, CloseStatus.POLICY_VIOLATION.withReason("JWT authentication required"));
                return;
            }
            var token = tokens.decode(request.token());
            var identity = new Identity(Actor.from(token), token.getExpiresAt());
            String acknowledgement = json.writeValueAsString(
                    Map.of("type", "authenticated", "expiresAt", identity.expiresAt()));
            connection.session.sendMessage(new TextMessage(acknowledgement));
            connection.identity = identity;
        } catch (JacksonException | JwtException error) {
            close(connection, CloseStatus.POLICY_VIOLATION.withReason("Invalid authentication message or token"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        connections.remove(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable error) {
        var connection = connections.get(session.getId());
        if (connection != null) {
            close(connection, CloseStatus.SERVER_ERROR);
        }
    }

    @Async("webSocketEvents")
    @TransactionalEventListener
    public void publish(Change change) {
        var payload = new TextMessage(json.writeValueAsString(Event.from(change)));
        Instant now = clock.instant();
        connections.values().forEach(connection -> {
            var identity = connection.identity;
            if (identity != null && identity.expiresAt().isAfter(now) && identity.canSee(change)) {
                send(connection, payload);
            }
        });
    }

    @Scheduled(fixedDelay = 5000)
    public void expireConnections() {
        Instant now = clock.instant();
        connections.values().forEach(connection -> {
            var identity = connection.identity;
            boolean expired = identity == null ? connection.authenticationTimedOut() : !identity.expiresAt().isAfter(now);
            if (expired) {
                close(connection, CloseStatus.POLICY_VIOLATION.withReason("Authentication expired"));
            }
        });
    }

    private void send(Connection connection, TextMessage message) {
        try {
            connection.session.sendMessage(message);
        } catch (IOException | RuntimeException error) {
            LOGGER.atDebug().setMessage("WebSocket delivery failed")
                    .addKeyValue("socketId", connection.session.getId()).setCause(error).log();
            close(connection, CloseStatus.SERVER_ERROR);
        }
    }

    private void close(Connection connection, CloseStatus status) {
        if (connections.remove(connection.session.getId(), connection)) {
            try {
                connection.session.close(status);
            } catch (IOException error) {
                LOGGER.debug("Could not close WebSocket {}", connection.session.getId(), error);
            }
        }
    }

    private record Authentication(String type, String token) {
    }

    private record Identity(Actor actor, Instant expiresAt) {

        boolean canSee(Change change) {
            return change.ownerId() == null || actor.admin() || change.ownerId() == actor.id();
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record Event(String type, long stationId, Long chargerId, Long reservationId, Long sessionId,
                         String status, Instant occurredAt) {

        static Event from(Change change) {
            return new Event(change.type(), change.stationId(), change.chargerId(), change.reservationId(),
                    change.sessionId(), change.status(), change.occurredAt());
        }
    }

    private static final class Connection {

        private final WebSocketSession session;
        private final long openedAt;
        private volatile Identity identity;

        private Connection(WebSocketSession session, long openedAt) {
            this.session = session;
            this.openedAt = openedAt;
        }

        private boolean authenticationTimedOut() {
            return System.nanoTime() - openedAt >= AUTH_TIMEOUT.toNanos();
        }
    }
}
