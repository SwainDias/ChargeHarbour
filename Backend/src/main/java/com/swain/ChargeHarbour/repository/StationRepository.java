package com.swain.ChargeHarbour.repository;

import java.util.Optional;

import com.swain.ChargeHarbour.entity.Station;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface StationRepository extends JpaRepository<Station, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Station s where s.id = :id")
    Optional<Station> lockById(long id);

    @Query("""
            select s from Station s
            where (:includeInactive = true or s.active = true)
              and (lower(s.name) like :pattern escape '!' or lower(s.city) like :pattern escape '!'
                   or lower(s.code) like :pattern escape '!')
            """)
    Page<Station> search(boolean includeInactive, String pattern, Pageable page);
}
