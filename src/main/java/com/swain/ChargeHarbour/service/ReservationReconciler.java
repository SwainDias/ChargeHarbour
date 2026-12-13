package com.swain.ChargeHarbour.service;

import java.time.Clock;

import com.swain.ChargeHarbour.repository.ReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReservationReconciler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReservationReconciler.class);

    private final ReservationRepository reservations;
    private final StationLifecycle lifecycle;
    private final Clock clock;

    public ReservationReconciler(ReservationRepository reservations, StationLifecycle lifecycle, Clock clock) {
        this.reservations = reservations;
        this.lifecycle = lifecycle;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${chargeharbour.reconcile-interval}")
    public void reconcile() {
        for (long stationId : reservations.findStationsWithDueReservations(clock.instant())) {
            try {
                lifecycle.reconcile(stationId);
            } catch (RuntimeException error) {
                LOGGER.atError().setMessage("Could not reconcile station")
                        .addKeyValue("stationId", stationId).setCause(error).log();
            }
        }
    }
}
