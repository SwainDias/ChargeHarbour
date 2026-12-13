package com.swain.ChargeHarbour.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.swain.ChargeHarbour.entity.Reservation;
import com.swain.ChargeHarbour.entity.ReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    Optional<Reservation> findByDriverIdAndIdempotencyKey(long driverId, String idempotencyKey);

    @Query("select r.stationId from Reservation r where r.id = :id and (:admin = true or r.driverId = :driverId)")
    Optional<Long> findAuthorizedStationId(long id, long driverId, boolean admin);

    Page<Reservation> findByDriverId(long driverId, Pageable page);

    @Query("""
            select r from Reservation r where r.stationId = :stationId
                and (:status is null or r.status = :status)
            """)
    Page<Reservation> findByStation(long stationId, ReservationStatus status, Pageable page);

    @Query("""
            select r from Reservation r where r.stationId = :stationId
              and r.deadlineAt > :now and r.startsAt < :endsAt and r.endsAt > :startsAt
            """)
    List<Reservation> findOverlapping(long stationId, Instant startsAt, Instant endsAt, Instant now);

    List<Reservation> findByStationIdAndDeadlineAtAfter(long stationId, Instant now);

    boolean existsByChargerIdAndDeadlineAtAfter(long chargerId, Instant now);

    @Query("""
            select distinct r.stationId from Reservation r
            where r.deadlineAt is not null and r.deadlineAt <= :now
            """)
    List<Long> findStationsWithDueReservations(Instant now);

    List<Reservation> findByStationIdAndDeadlineAtLessThanEqualOrderByDeadlineAtAscIdAsc(
            long stationId, Instant now);

    @Query("""
            select r.status as status, count(r) as total from Reservation r
            where r.stationId = :stationId group by r.status
            """)
    List<StatusCount> countByStatus(long stationId);

    interface StatusCount {

        ReservationStatus getStatus();

        long getTotal();
    }
}
