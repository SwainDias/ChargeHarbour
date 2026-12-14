package com.swain.ChargeHarbour.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.swain.ChargeHarbour.dto.StationDto.AvailabilityReason;
import com.swain.ChargeHarbour.entity.Charger;
import com.swain.ChargeHarbour.entity.ChargerStatus;
import com.swain.ChargeHarbour.entity.Reservation;
import com.swain.ChargeHarbour.entity.Station;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CapacityTest {

    private static final Instant FROM = Instant.parse("2026-12-13T10:00:00Z");
    private static final Instant MIDPOINT = FROM.plusSeconds(1800);
    private static final Instant TO = FROM.plusSeconds(3600);

    @Test
    void disjointReservationsInsideCandidateWindowUsePeakRatherThanSum() {
        var station = new Station("TEST", "Test station", "Test street", "Test city", BigDecimal.valueOf(100), true);
        var charger = charger(1, 40);
        var bookings = List.of(booking(2, FROM, MIDPOINT, 60), booking(3, MIDPOINT, TO, 60));

        assertThat(Capacity.check(station, charger, new ReservationWindow(FROM, TO), bookings))
                .isEqualTo(AvailabilityReason.AVAILABLE);
    }

    @Test
    void shortOverlappingPowerSpikesAreCounted() {
        var station = new Station("TEST", "Test station", "Test street", "Test city", BigDecimal.valueOf(100), true);
        var charger = charger(1, 30);
        var bookings = List.of(booking(2, FROM.minusSeconds(600), MIDPOINT.plusSeconds(1), 60),
                booking(3, MIDPOINT, TO.plusSeconds(600), 20));

        assertThat(Capacity.check(station, charger, new ReservationWindow(FROM, TO), bookings))
                .isEqualTo(AvailabilityReason.STATION_CAPACITY_EXCEEDED);
    }

    @Test
    void overlappingChargerBlocksButAdjacentBookingDoesNot() {
        var station = new Station("TEST", "Test station", "Test street", "Test city", BigDecimal.valueOf(100), true);
        var charger = charger(1, 60);

        assertThat(Capacity.check(station, charger, new ReservationWindow(MIDPOINT, TO),
                List.of(booking(1, FROM, MIDPOINT, 60)))).isEqualTo(AvailabilityReason.AVAILABLE);
        assertThat(Capacity.check(station, charger, new ReservationWindow(MIDPOINT, TO),
                List.of(booking(1, FROM, MIDPOINT.plusMillis(1), 60)))).isEqualTo(AvailabilityReason.CHARGER_RESERVED);
    }

    @Test
    void bookingWindowRejectsInvalidDurationsHorizonsAndPrecision() {
        assertThat(ReservationWindow.booking(FROM, TO, FROM).startsAt()).isEqualTo(FROM);
        assertThatThrownBy(() -> ReservationWindow.booking(FROM, FROM.plusSeconds(899), FROM))
                .isInstanceOf(ApiException.class).hasMessageContaining("at least 15 minutes");
        assertThatThrownBy(() -> ReservationWindow.booking(FROM, FROM.plusSeconds(31L * 86400), FROM))
                .isInstanceOf(ApiException.class).hasMessageContaining("next 30 days");
        assertThatThrownBy(() -> ReservationWindow.booking(FROM, TO.plusNanos(1), FROM))
                .isInstanceOf(ApiException.class).hasMessageContaining("millisecond precision");
    }

    private static Charger charger(long id, int kw) {
        var charger = mock(Charger.class);
        when(charger.getId()).thenReturn(id);
        when(charger.getPowerKw()).thenReturn(BigDecimal.valueOf(kw));
        when(charger.getStatus()).thenReturn(ChargerStatus.AVAILABLE);
        return charger;
    }

    private static Reservation booking(long chargerId, Instant start, Instant end, int kw) {
        var reservation = mock(Reservation.class);
        when(reservation.getChargerId()).thenReturn(chargerId);
        when(reservation.getStartsAt()).thenReturn(start);
        when(reservation.getEndsAt()).thenReturn(end);
        when(reservation.getPowerKw()).thenReturn(BigDecimal.valueOf(kw));
        return reservation;
    }
}
