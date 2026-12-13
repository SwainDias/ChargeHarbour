package com.swain.ChargeHarbour.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.swain.ChargeHarbour.entity.ChargingSession;
import com.swain.ChargeHarbour.entity.Reservation;
import com.swain.ChargeHarbour.entity.ReservationStatus;
import com.swain.ChargeHarbour.entity.Station;
import com.swain.ChargeHarbour.realtime.Changes;
import com.swain.ChargeHarbour.repository.ReservationRepository;
import com.swain.ChargeHarbour.repository.SessionRepository;
import com.swain.ChargeHarbour.repository.StationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StationLifecycle {

    private static final Logger LOGGER = LoggerFactory.getLogger(StationLifecycle.class);

    private final StationRepository stations;
    private final ReservationRepository reservations;
    private final SessionRepository sessions;
    private final Changes changes;
    private final Clock clock;

    public StationLifecycle(StationRepository stations, ReservationRepository reservations, SessionRepository sessions,
                            Changes changes, Clock clock) {
        this.stations = stations;
        this.reservations = reservations;
        this.sessions = sessions;
        this.changes = changes;
        this.clock = clock;
    }

    @Transactional
    public void reconcile(long stationId) {
        lockStation(stationId);
        reconcileLocked(stationId, now());
    }

    Station lockStation(long stationId) {
        return stations.lockById(stationId).orElseThrow(() -> ApiException.missing("Station"));
    }

    Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    void reconcileLocked(long stationId, Instant now) {
        var due = reservations.findByStationIdAndDeadlineAtLessThanEqualOrderByDeadlineAtAscIdAsc(stationId, now);
        for (Reservation reservation : due) {
            if (reservation.getStatus() == ReservationStatus.CHARGING) {
                complete(reservation, findSession(reservation), reservation.getEndsAt(), now);
            } else {
                transition(reservation, ReservationStatus.EXPIRED, null, now, true);
            }
        }
        if (!due.isEmpty()) {
            // Clear the exclusion constraint and the active session index before any new allocation.
            reservations.flush();
        }
    }

    ChargingSession findSession(Reservation reservation) {
        return sessions.findByReservationId(reservation.getId()).orElseThrow(() -> ApiException.missing("Charging session"));
    }

    void complete(Reservation reservation, ChargingSession session, Instant end, Instant now) {
        ChargingMeter.complete(reservation, session, end);
        transition(reservation, ReservationStatus.COMPLETED, null, now, true);
        changes.session(reservation, session);
    }

    void transition(Reservation reservation, ReservationStatus status, Instant deadline,
                    Instant now, boolean affectsAvailability) {
        var previous = reservation.getStatus();
        reservation.transition(status, deadline, now);
        changes.reservation(reservation, affectsAvailability);
        LOGGER.atInfo().setMessage("Reservation state changed")
                .addKeyValue("reservationId", reservation.getId())
                .addKeyValue("stationId", reservation.getStationId())
                .addKeyValue("fromStatus", previous)
                .addKeyValue("toStatus", status)
                .log();
    }
}
