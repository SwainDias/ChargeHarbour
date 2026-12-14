package com.swain.ChargeHarbour.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumMap;

import com.swain.ChargeHarbour.dto.PageDto;
import com.swain.ChargeHarbour.dto.ReservationDto;
import com.swain.ChargeHarbour.dto.StationDto;
import com.swain.ChargeHarbour.entity.Charger;
import com.swain.ChargeHarbour.entity.ChargerStatus;
import com.swain.ChargeHarbour.entity.Reservation;
import com.swain.ChargeHarbour.entity.ReservationStatus;
import com.swain.ChargeHarbour.entity.SessionStatus;
import com.swain.ChargeHarbour.entity.Station;
import com.swain.ChargeHarbour.realtime.Changes;
import com.swain.ChargeHarbour.repository.ChargerRepository;
import com.swain.ChargeHarbour.repository.ReservationRepository;
import com.swain.ChargeHarbour.repository.SessionRepository;
import com.swain.ChargeHarbour.repository.StationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final StationRepository stations;
    private final ChargerRepository chargers;
    private final ReservationRepository reservations;
    private final SessionRepository sessions;
    private final StationService catalog;
    private final StationLifecycle lifecycle;
    private final Changes changes;

    public AdminService(StationRepository stations, ChargerRepository chargers, ReservationRepository reservations,
                        SessionRepository sessions, StationService catalog, StationLifecycle lifecycle, Changes changes) {
        this.stations = stations;
        this.chargers = chargers;
        this.reservations = reservations;
        this.sessions = sessions;
        this.catalog = catalog;
        this.lifecycle = lifecycle;
        this.changes = changes;
    }

    @Transactional
    public StationDto.StationView createStation(StationDto.StationCreate input) {
        var settings = input.settings();
        var station = stations.saveAndFlush(new Station(input.code(), settings.name().strip(),
                settings.address().strip(), settings.city().strip(), settings.powerLimitKw(), settings.active()));
        changes.station(station.getId());
        return StationDto.StationView.from(station);
    }

    @Transactional
    public StationDto.StationView updateStation(long id, StationDto.StationSettings input) {
        var station = lifecycle.lockStation(id);
        Instant now = lifecycle.now();
        lifecycle.reconcileLocked(id, now);
        var active = reservations.findByStationIdAndDeadlineAtAfter(id, now);
        if (!input.active() && !active.isEmpty()) {
            throw ApiException.conflict("STATION_HAS_RESERVATIONS", "Resolve live reservations before deactivating the station");
        }
        Instant lastEnd = active.stream().map(Reservation::getEndsAt).max(Instant::compareTo).orElse(now);
        if (Capacity.peak(active, now, lastEnd).compareTo(input.powerLimitKw()) > 0
                || chargers.existsByStationIdAndPowerKwGreaterThan(id, input.powerLimitKw())) {
            throw ApiException.conflict("STATION_CAPACITY_TOO_LOW", "The power limit must cover existing allocations and each charger");
        }
        station.update(input.name().strip(), input.address().strip(), input.city().strip(),
                input.powerLimitKw(), input.active());
        changes.station(id);
        return StationDto.StationView.from(station);
    }

    @Transactional
    public StationDto.ChargerView createCharger(long stationId, StationDto.ChargerCreate input) {
        var station = lifecycle.lockStation(stationId);
        var settings = input.settings();
        checkPower(station, settings.powerKw());
        var charger = chargers.saveAndFlush(new Charger(stationId, input.code(), settings.connector(),
                settings.powerKw(), settings.pricePerKwh(), settings.status()));
        changes.charger(charger);
        return StationDto.ChargerView.from(charger);
    }

    @Transactional
    public StationDto.ChargerView updateCharger(long id, StationDto.ChargerSettings input) {
        var station = lockChargerStation(id);
        var charger = catalog.findCharger(id);
        return updateCharger(station, charger, input);
    }

    @Transactional
    public StationDto.ChargerView updateStatus(long id, ChargerStatus status) {
        var station = lockChargerStation(id);
        var charger = catalog.findCharger(id);
        var settings = new StationDto.ChargerSettings(charger.getConnector(), charger.getPowerKw(),
                charger.getPricePerKwh(), status);
        return updateCharger(station, charger, settings);
    }

    @Transactional(readOnly = true)
    public PageDto<ReservationDto.View> reservations(long stationId, ReservationStatus status, int page, int size) {
        catalog.findStation(stationId);
        return PageDto.from(reservations.findByStation(stationId, status, ReservationService.page(page, size))
                .map(ReservationDto.View::from));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StationDto.Dashboard dashboard(long stationId) {
        catalog.findStation(stationId);
        var counts = new EnumMap<ReservationStatus, Long>(ReservationStatus.class);
        for (ReservationStatus status : ReservationStatus.values()) {
            counts.put(status, 0L);
        }
        reservations.countByStatus(stationId).forEach(row -> counts.put(row.getStatus(), row.getTotal()));
        long active = 0;
        long completed = 0;
        BigDecimal energy = BigDecimal.ZERO.setScale(3);
        BigDecimal cost = BigDecimal.ZERO.setScale(2);
        for (var row : sessions.summarize(stationId)) {
            if (row.getStatus() == SessionStatus.ACTIVE) {
                active = row.getTotal();
            } else {
                completed = row.getTotal();
                energy = row.getEnergy();
                cost = row.getCost();
            }
        }
        return new StationDto.Dashboard(stationId, chargers.countByStationId(stationId),
                chargers.countByStationIdAndStatus(stationId, ChargerStatus.AVAILABLE), counts, active, completed,
                energy, cost, StationDto.CURRENCY);
    }

    private StationDto.ChargerView updateCharger(Station station, Charger charger, StationDto.ChargerSettings input) {
        checkPower(station, input.powerKw());
        Instant now = lifecycle.now();
        lifecycle.reconcileLocked(station.getId(), now);
        boolean affectsBookings = input.status() != ChargerStatus.AVAILABLE || input.connector() != charger.getConnector()
                || input.powerKw().compareTo(charger.getPowerKw()) != 0;
        if (affectsBookings && reservations.existsByChargerIdAndDeadlineAtAfter(charger.getId(), now)) {
            throw ApiException.conflict("CHARGER_HAS_RESERVATIONS", "Resolve live reservations before changing charger availability or hardware");
        }
        charger.update(input.connector(), input.powerKw(), input.pricePerKwh(), input.status());
        changes.charger(charger);
        return StationDto.ChargerView.from(charger);
    }

    private Station lockChargerStation(long chargerId) {
        long stationId = chargers.findStationId(chargerId).orElseThrow(() -> ApiException.missing("Charger"));
        return lifecycle.lockStation(stationId);
    }

    private static void checkPower(Station station, BigDecimal power) {
        if (power.compareTo(station.getPowerLimitKw()) > 0) {
            throw ApiException.conflict("CHARGER_POWER_EXCEEDS_STATION_LIMIT", "Charger power exceeds the station limit");
        }
    }
}
