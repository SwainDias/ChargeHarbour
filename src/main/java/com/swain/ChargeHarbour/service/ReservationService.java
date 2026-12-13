package com.swain.ChargeHarbour.service;

import java.time.Duration;
import java.time.Instant;

import com.swain.ChargeHarbour.config.Actor;
import com.swain.ChargeHarbour.dto.PageDto;
import com.swain.ChargeHarbour.dto.ReservationDto;
import com.swain.ChargeHarbour.dto.StationDto.AvailabilityReason;
import com.swain.ChargeHarbour.entity.ChargingSession;
import com.swain.ChargeHarbour.entity.Reservation;
import com.swain.ChargeHarbour.entity.ReservationStatus;
import com.swain.ChargeHarbour.realtime.Changes;
import com.swain.ChargeHarbour.repository.ChargerRepository;
import com.swain.ChargeHarbour.repository.ReservationRepository;
import com.swain.ChargeHarbour.repository.SessionRepository;
import com.swain.ChargeHarbour.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReservationService.class);
    private static final Duration HOLD = Duration.ofMinutes(10);
    private static final Duration CHECK_IN_GRACE = Duration.ofMinutes(15);

    private final UserRepository users;
    private final ChargerRepository chargers;
    private final ReservationRepository reservations;
    private final SessionRepository sessions;
    private final StationLifecycle lifecycle;
    private final Changes changes;

    public ReservationService(UserRepository users, ChargerRepository chargers, ReservationRepository reservations,
                              SessionRepository sessions, StationLifecycle lifecycle, Changes changes) {
        this.users = users;
        this.chargers = chargers;
        this.reservations = reservations;
        this.sessions = sessions;
        this.lifecycle = lifecycle;
        this.changes = changes;
    }

    @Transactional
    public Creation create(long driverId, String key, ReservationDto.Create input) {
        // Lock in this order so a driver's key is serialized across all stations.
        users.lockById(driverId).orElseThrow(() -> ApiException.missing("Account"));
        var previous = reservations.findByDriverIdAndIdempotencyKey(driverId, key);
        if (previous.isPresent()) {
            return replay(previous.orElseThrow(), input);
        }

        long stationId = chargers.findStationId(input.chargerId()).orElseThrow(() -> ApiException.missing("Charger"));
        var station = lifecycle.lockStation(stationId);
        Instant now = lifecycle.now();
        var window = ReservationWindow.booking(input.startsAt(), input.endsAt(), now);
        lifecycle.reconcileLocked(stationId, now);
        var charger = chargers.findById(input.chargerId()).orElseThrow(() -> ApiException.missing("Charger"));
        var overlaps = reservations.findOverlapping(stationId, window.startsAt(), window.endsAt(), now);
        var reason = Capacity.check(station, charger, window, overlaps);
        if (reason != AvailabilityReason.AVAILABLE) {
            throw availabilityConflict(reason);
        }

        Instant deadline = ReservationWindow.earlier(now.plus(HOLD), checkInDeadline(window.startsAt(), window.endsAt()));
        var reservation = reservations.saveAndFlush(new Reservation(driverId, charger, key, window.startsAt(),
                window.endsAt(), deadline, now));
        changes.reservation(reservation, true);
        LOGGER.atInfo().setMessage("Reservation allocated")
                .addKeyValue("reservationId", reservation.getId())
                .addKeyValue("stationId", stationId)
                .addKeyValue("chargerId", charger.getId())
                .log();
        return new Creation(ReservationDto.View.from(reservation), false);
    }

    @Transactional(readOnly = true)
    public PageDto<ReservationDto.View> mine(long driverId, int page, int size) {
        return PageDto.from(reservations.findByDriverId(driverId, page(page, size)).map(ReservationDto.View::from));
    }

    @Transactional(readOnly = true)
    public ReservationDto.View get(Actor actor, long id) {
        return ReservationDto.View.from(findAuthorized(actor, id));
    }

    @Transactional
    public ReservationDto.View confirm(Actor actor, long id) {
        var locked = lockAuthorized(actor, id);
        Reservation reservation = locked.reservation();
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            requireState(reservation, ReservationStatus.PENDING);
            Instant deadline = checkInDeadline(reservation.getStartsAt(), reservation.getEndsAt());
            lifecycle.transition(reservation, ReservationStatus.CONFIRMED, deadline, locked.now(), false);
        }
        return ReservationDto.View.from(reservation);
    }

    @Transactional
    public ReservationDto.View cancel(Actor actor, long id) {
        var locked = lockAuthorized(actor, id);
        var reservation = locked.reservation();
        switch (reservation.getStatus()) {
            case PENDING, CONFIRMED, CHECKED_IN ->
                    lifecycle.transition(reservation, ReservationStatus.CANCELLED, null, locked.now(), true);
            case CANCELLED -> {
                // Retried cancellation.
            }
            default -> throw invalidState(reservation, "cancelled");
        }
        return ReservationDto.View.from(reservation);
    }

    @Transactional
    public ReservationDto.View checkIn(Actor actor, long id) {
        var locked = lockAuthorized(actor, id);
        var reservation = locked.reservation();
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            requireState(reservation, ReservationStatus.CONFIRMED);
            if (locked.now().isBefore(reservation.getStartsAt())) {
                throw ApiException.conflict("CHECK_IN_TOO_EARLY", "Check-in opens at the reservation start time");
            }
            lifecycle.transition(reservation, ReservationStatus.CHECKED_IN, reservation.getDeadlineAt(), locked.now(), false);
        }
        return ReservationDto.View.from(reservation);
    }

    @Transactional
    public ReservationDto.SessionView start(Actor actor, long id) {
        var locked = lockAuthorized(actor, id);
        var reservation = locked.reservation();
        if (reservation.getStatus() == ReservationStatus.CHARGING) {
            return ChargingMeter.view(reservation, lifecycle.findSession(reservation), locked.now());
        }
        requireState(reservation, ReservationStatus.CHECKED_IN);
        var session = sessions.saveAndFlush(new ChargingSession(reservation, locked.now()));
        lifecycle.transition(reservation, ReservationStatus.CHARGING, reservation.getEndsAt(), locked.now(), false);
        changes.session(reservation, session);
        return ChargingMeter.view(reservation, session, locked.now());
    }

    @Transactional(readOnly = true)
    public ReservationDto.SessionView session(Actor actor, long id) {
        var reservation = findAuthorized(actor, id);
        return ChargingMeter.view(reservation, lifecycle.findSession(reservation), lifecycle.now());
    }

    @Transactional
    public ReservationDto.SessionView complete(Actor actor, long id) {
        var locked = lockAuthorized(actor, id);
        var reservation = locked.reservation();
        if (reservation.getStatus() == ReservationStatus.COMPLETED) {
            return ChargingMeter.view(reservation, lifecycle.findSession(reservation), locked.now());
        }
        requireState(reservation, ReservationStatus.CHARGING);
        var session = lifecycle.findSession(reservation);
        lifecycle.complete(reservation, session, locked.now(), locked.now());
        return ChargingMeter.view(reservation, session, locked.now());
    }

    private LockedReservation lockAuthorized(Actor actor, long id) {
        long stationId = reservations.findAuthorizedStationId(id, actor.id(), actor.admin())
                .orElseThrow(() -> ApiException.missing("Reservation"));
        lifecycle.lockStation(stationId);
        Instant now = lifecycle.now();
        lifecycle.reconcileLocked(stationId, now);
        return new LockedReservation(findAuthorized(actor, id), now);
    }

    private Reservation findAuthorized(Actor actor, long id) {
        return reservations.findById(id)
                .filter(reservation -> actor.admin() || reservation.getDriverId() == actor.id())
                .orElseThrow(() -> ApiException.missing("Reservation"));
    }

    private static Creation replay(Reservation reservation, ReservationDto.Create input) {
        if (reservation.getChargerId() != input.chargerId() || !reservation.getStartsAt().equals(input.startsAt())
                || !reservation.getEndsAt().equals(input.endsAt())) {
            throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED", "Idempotency-Key is already bound to another request");
        }
        return new Creation(ReservationDto.View.from(reservation), true);
    }

    private static ApiException availabilityConflict(AvailabilityReason reason) {
        String detail = switch (reason) {
            case STATION_INACTIVE -> "The station is inactive";
            case CHARGER_UNAVAILABLE -> "The charger is out of service";
            case CHARGER_RESERVED -> "The charger is reserved during this window";
            case STATION_CAPACITY_EXCEEDED -> "The station has insufficient available power during this window";
            case AVAILABLE -> throw new IllegalArgumentException("Expected an availability conflict");
        };
        return ApiException.conflict(reason.name(), detail);
    }

    private static Instant checkInDeadline(Instant start, Instant end) {
        return ReservationWindow.earlier(start.plus(CHECK_IN_GRACE), end);
    }

    private static void requireState(Reservation reservation, ReservationStatus required) {
        if (reservation.getStatus() != required) {
            throw ApiException.conflict("INVALID_RESERVATION_STATE",
                    "Expected reservation status " + required + ", current status is " + reservation.getStatus());
        }
    }

    private static ApiException invalidState(Reservation reservation, String operation) {
        return ApiException.conflict("INVALID_RESERVATION_STATE",
                "A reservation in " + reservation.getStatus() + " status cannot be " + operation);
    }

    static PageRequest page(int page, int size) {
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startsAt", "id"));
    }

    public record Creation(ReservationDto.View reservation, boolean replayed) {
    }

    private record LockedReservation(Reservation reservation, Instant now) {
    }
}
