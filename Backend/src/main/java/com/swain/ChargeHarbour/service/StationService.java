package com.swain.ChargeHarbour.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Locale;

import com.swain.ChargeHarbour.dto.PageDto;
import com.swain.ChargeHarbour.dto.StationDto;
import com.swain.ChargeHarbour.entity.Charger;
import com.swain.ChargeHarbour.entity.Connector;
import com.swain.ChargeHarbour.entity.Station;
import com.swain.ChargeHarbour.repository.ChargerRepository;
import com.swain.ChargeHarbour.repository.ReservationRepository;
import com.swain.ChargeHarbour.repository.StationRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StationService {

    private final StationRepository stations;
    private final ChargerRepository chargers;
    private final ReservationRepository reservations;
    private final StationLifecycle lifecycle;

    public StationService(StationRepository stations, ChargerRepository chargers, ReservationRepository reservations,
                          StationLifecycle lifecycle) {
        this.stations = stations;
        this.chargers = chargers;
        this.reservations = reservations;
        this.lifecycle = lifecycle;
    }

    public PageDto<StationDto.StationView> list(String search, boolean includeInactive, int page, int size) {
        String pattern = search.strip().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
        var result = stations.search(includeInactive, "%" + pattern + "%", page(page, size));
        return PageDto.from(result.map(StationDto.StationView::from));
    }

    public StationDto.StationView station(long id) {
        return StationDto.StationView.from(findStation(id));
    }

    public PageDto<StationDto.ChargerView> chargers(long stationId, Connector connector, int page, int size) {
        findStation(stationId);
        return PageDto.from(chargers.search(stationId, connector, page(page, size)).map(StationDto.ChargerView::from));
    }

    public StationDto.ChargerView charger(long id) {
        return StationDto.ChargerView.from(findCharger(id));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StationDto.Availability availability(long chargerId, Instant from, Instant to) {
        Instant now = lifecycle.now();
        var window = ReservationWindow.booking(from, to, now);
        var charger = findCharger(chargerId);
        var station = findStation(charger.getStationId());
        var overlaps = reservations.findOverlapping(station.getId(), from, to, now);
        return new StationDto.Availability(chargerId, from, to, Capacity.check(station, charger, window, overlaps));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StationDto.Slots slots(long chargerId, Instant from, Instant to, int minutes) {
        Instant now = lifecycle.now();
        ReservationWindow.search(from, to, now);
        Duration step = Duration.ofMinutes(minutes);
        if (Duration.between(from, to).compareTo(step) < 0) {
            throw ApiException.invalid("INVALID_WINDOW", "The window must fit at least one slot");
        }
        var charger = findCharger(chargerId);
        var station = findStation(charger.getStationId());
        var overlaps = reservations.findOverlapping(station.getId(), from, to, now);
        var slots = new ArrayList<StationDto.Availability>();

        for (Instant start = from; !start.plus(step).isAfter(to); start = start.plus(step)) {
            Instant end = start.plus(step);
            var reason = Capacity.check(station, charger, new ReservationWindow(start, end), overlaps);
            slots.add(new StationDto.Availability(chargerId, start, end, reason));
        }
        return new StationDto.Slots(chargerId, slots);
    }

    Station findStation(long id) {
        return stations.findById(id).orElseThrow(() -> ApiException.missing("Station"));
    }

    Charger findCharger(long id) {
        return chargers.findById(id).orElseThrow(() -> ApiException.missing("Charger"));
    }

    private static PageRequest page(int page, int size) {
        return PageRequest.of(page, size, Sort.by("code", "id"));
    }
}
