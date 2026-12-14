package com.swain.ChargeHarbour.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.swain.ChargeHarbour.entity.ChargingSession;
import com.swain.ChargeHarbour.entity.SessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SessionRepository extends JpaRepository<ChargingSession, Long> {

    Optional<ChargingSession> findByReservationId(long reservationId);

    @Query("""
            select s.status as status, count(s) as total, sum(s.energyKwh) as energy,
                   sum(s.estimatedCost) as cost
            from ChargingSession s join Reservation r on s.reservationId = r.id
            where r.stationId = :stationId group by s.status
            """)
    List<SessionTotals> summarize(long stationId);

    interface SessionTotals {

        SessionStatus getStatus();

        long getTotal();

        BigDecimal getEnergy();

        BigDecimal getCost();
    }
}
