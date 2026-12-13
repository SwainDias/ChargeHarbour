package com.swain.ChargeHarbour.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

import com.swain.ChargeHarbour.dto.ReservationDto;
import com.swain.ChargeHarbour.entity.ChargingSession;
import com.swain.ChargeHarbour.entity.Reservation;
import com.swain.ChargeHarbour.entity.SessionStatus;

final class ChargingMeter {

    private static final BigDecimal SECONDS_PER_HOUR = BigDecimal.valueOf(3600);

    private ChargingMeter() {
    }

    static ReservationDto.SessionView view(Reservation reservation, ChargingSession session, Instant now) {
        if (session.getStatus() == SessionStatus.COMPLETED) {
            return ReservationDto.sessionView(session, session.getDurationSeconds(),
                    session.getEnergyKwh(), session.getEstimatedCost());
        }
        Instant end = ReservationWindow.earlier(now, reservation.getEndsAt());
        Reading reading = measure(reservation, session, end);
        return ReservationDto.sessionView(session, reading.durationSeconds(), reading.energyKwh(), reading.cost());
    }

    static void complete(Reservation reservation, ChargingSession session, Instant end) {
        Reading reading = measure(reservation, session, end);
        session.complete(end, reading.durationSeconds(), reading.energyKwh(), reading.cost());
    }

    private static Reading measure(Reservation reservation, ChargingSession session, Instant end) {
        long seconds = Math.max(0, Duration.between(session.getStartedAt(), end).toSeconds());
        BigDecimal powerSeconds = reservation.getPowerKw().multiply(BigDecimal.valueOf(seconds));
        BigDecimal energy = powerSeconds.divide(SECONDS_PER_HOUR, 3, RoundingMode.HALF_UP);
        BigDecimal cost = powerSeconds.multiply(reservation.getPricePerKwh())
                .divide(SECONDS_PER_HOUR, 2, RoundingMode.HALF_UP);
        return new Reading(seconds, energy, cost);
    }

    private record Reading(long durationSeconds, BigDecimal energyKwh, BigDecimal cost) {
    }
}
