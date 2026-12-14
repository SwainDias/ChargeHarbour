package com.swain.ChargeHarbour.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.swain.ChargeHarbour.entity.ChargingSession;
import com.swain.ChargeHarbour.entity.Reservation;
import com.swain.ChargeHarbour.entity.ReservationStatus;
import com.swain.ChargeHarbour.entity.SessionStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public final class ReservationDto {

    private ReservationDto() {
    }

    public record Create(
            @NotNull @Positive Long chargerId,
            @NotNull Instant startsAt,
            @NotNull Instant endsAt
    ) {
    }

    public record View(long id, long driverId, long stationId, long chargerId, Instant startsAt, Instant endsAt,
                       ReservationStatus status, Instant deadlineAt, BigDecimal powerKw, BigDecimal pricePerKwh,
                       String currency, Instant createdAt, Instant updatedAt) {

        public static View from(Reservation reservation) {
            return new View(reservation.getId(), reservation.getDriverId(), reservation.getStationId(),
                    reservation.getChargerId(), reservation.getStartsAt(), reservation.getEndsAt(),
                    reservation.getStatus(), reservation.getDeadlineAt(), reservation.getPowerKw(),
                    reservation.getPricePerKwh(), StationDto.CURRENCY, reservation.getCreatedAt(),
                    reservation.getUpdatedAt());
        }
    }

    public record SessionView(long id, long reservationId, long chargerId, SessionStatus status, Instant startedAt,
                              Instant endedAt, long durationSeconds, BigDecimal energyKwh, BigDecimal estimatedCost,
                              String currency) {
    }

    public static SessionView sessionView(ChargingSession session, long durationSeconds,
                                          BigDecimal energyKwh, BigDecimal estimatedCost) {
        return new SessionView(session.getId(), session.getReservationId(), session.getChargerId(),
                session.getStatus(), session.getStartedAt(), session.getEndedAt(),
                durationSeconds, energyKwh, estimatedCost, StationDto.CURRENCY);
    }
}
