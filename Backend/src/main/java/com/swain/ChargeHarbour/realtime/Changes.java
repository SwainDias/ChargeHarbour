package com.swain.ChargeHarbour.realtime;

import java.time.Clock;

import com.swain.ChargeHarbour.entity.Charger;
import com.swain.ChargeHarbour.entity.ChargingSession;
import com.swain.ChargeHarbour.entity.Reservation;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class Changes {

    private final ApplicationEventPublisher events;
    private final Clock clock;

    public Changes(ApplicationEventPublisher events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    public void station(long stationId) {
        events.publishEvent(new Change("station.changed", stationId, null, null, null, null, null, clock.instant()));
    }

    public void charger(Charger charger) {
        availability(charger.getStationId(), charger.getId());
    }

    public void reservation(Reservation reservation, boolean affectsAvailability) {
        events.publishEvent(new Change("reservation.changed", reservation.getStationId(), reservation.getChargerId(),
                reservation.getId(), null, reservation.getStatus().name(), reservation.getDriverId(), clock.instant()));
        if (affectsAvailability) {
            availability(reservation.getStationId(), reservation.getChargerId());
        }
    }

    public void session(Reservation reservation, ChargingSession session) {
        events.publishEvent(new Change("session.changed", reservation.getStationId(), reservation.getChargerId(),
                reservation.getId(), session.getId(), session.getStatus().name(), reservation.getDriverId(), clock.instant()));
    }

    private void availability(long stationId, long chargerId) {
        events.publishEvent(new Change("availability.changed", stationId, chargerId, null, null, null, null, clock.instant()));
    }
}
