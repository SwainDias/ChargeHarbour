package com.swain.ChargeHarbour.repository;

import java.math.BigDecimal;
import java.util.Optional;

import com.swain.ChargeHarbour.entity.Charger;
import com.swain.ChargeHarbour.entity.ChargerStatus;
import com.swain.ChargeHarbour.entity.Connector;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ChargerRepository extends JpaRepository<Charger, Long> {

    @Query("select c.stationId from Charger c where c.id = :chargerId")
    Optional<Long> findStationId(long chargerId);

    @Query("""
            select c from Charger c where c.stationId = :stationId
              and (:connector is null or c.connector = :connector)
            """)
    Page<Charger> search(long stationId, Connector connector, Pageable page);

    boolean existsByStationIdAndPowerKwGreaterThan(long stationId, BigDecimal powerKw);

    long countByStationId(long stationId);

    long countByStationIdAndStatus(long stationId, ChargerStatus status);
}
