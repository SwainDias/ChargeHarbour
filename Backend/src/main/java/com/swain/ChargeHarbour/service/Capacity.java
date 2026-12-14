package com.swain.ChargeHarbour.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.TreeMap;

import com.swain.ChargeHarbour.dto.StationDto.AvailabilityReason;
import com.swain.ChargeHarbour.entity.Charger;
import com.swain.ChargeHarbour.entity.ChargerStatus;
import com.swain.ChargeHarbour.entity.Reservation;
import com.swain.ChargeHarbour.entity.Station;

final class Capacity {

    private Capacity() {
    }

    static AvailabilityReason check(Station station, Charger charger, ReservationWindow window,
                                    List<Reservation> reservations) {
        if (!station.isActive()) {
            return AvailabilityReason.STATION_INACTIVE;
        }
        if (charger.getStatus() != ChargerStatus.AVAILABLE) {
            return AvailabilityReason.CHARGER_UNAVAILABLE;
        }
        List<Reservation> overlaps = reservations.stream()
                .filter(r -> r.getStartsAt().isBefore(window.endsAt()) && r.getEndsAt().isAfter(window.startsAt()))
                .toList();
        if (overlaps.stream().anyMatch(r -> r.getChargerId() == charger.getId())) {
            return AvailabilityReason.CHARGER_RESERVED;
        }
        BigDecimal peak = peak(overlaps, window.startsAt(), window.endsAt());
        if (peak.add(charger.getPowerKw()).compareTo(station.getPowerLimitKw()) > 0) {
            return AvailabilityReason.STATION_CAPACITY_EXCEEDED;
        }
        return AvailabilityReason.AVAILABLE;
    }

    static BigDecimal peak(List<Reservation> reservations, Instant from, Instant to) {
        var changes = new TreeMap<Instant, BigDecimal>();
        for (Reservation reservation : reservations) {
            Instant start = reservation.getStartsAt().isAfter(from) ? reservation.getStartsAt() : from;
            Instant end = ReservationWindow.earlier(reservation.getEndsAt(), to);
            if (start.isBefore(end)) {
                changes.merge(start, reservation.getPowerKw(), BigDecimal::add);
                changes.merge(end, reservation.getPowerKw().negate(), BigDecimal::add);
            }
        }
        BigDecimal running = BigDecimal.ZERO;
        BigDecimal peak = BigDecimal.ZERO;
        for (BigDecimal change : changes.values()) {
            running = running.add(change);
            peak = peak.max(running);
        }
        return peak;
    }
}
