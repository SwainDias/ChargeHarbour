package com.swain.ChargeHarbour.controller;

import java.time.Instant;

import com.swain.ChargeHarbour.dto.PageDto;
import com.swain.ChargeHarbour.dto.StationDto;
import com.swain.ChargeHarbour.entity.Connector;
import com.swain.ChargeHarbour.service.StationService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class StationController {

    private final StationService stations;

    public StationController(StationService stations) {
        this.stations = stations;
    }

    @GetMapping("/stations")
    public PageDto<StationDto.StationView> list(@RequestParam(defaultValue = "") @Size(max = 100) String q,
            @RequestParam(defaultValue = "0") @PositiveOrZero @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return stations.list(q, false, page, size);
    }

    @GetMapping("/stations/{id}")
    public StationDto.StationView station(@PathVariable @Positive long id) {
        return stations.station(id);
    }

    @GetMapping("/stations/{id}/chargers")
    public PageDto<StationDto.ChargerView> chargers(@PathVariable @Positive long id,
            @RequestParam(required = false) Connector connector,
            @RequestParam(defaultValue = "0") @PositiveOrZero @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return stations.chargers(id, connector, page, size);
    }

    @GetMapping("/chargers/{id}")
    public StationDto.ChargerView charger(@PathVariable @Positive long id) {
        return stations.charger(id);
    }

    @GetMapping("/chargers/{id}/availability")
    public StationDto.Availability availability(@PathVariable @Positive long id,
            @RequestParam Instant from, @RequestParam Instant to) {
        return stations.availability(id, from, to);
    }

    @GetMapping("/chargers/{id}/slots")
    public StationDto.Slots slots(@PathVariable @Positive long id, @RequestParam Instant from, @RequestParam Instant to,
            @RequestParam(defaultValue = "30") @Min(15) @Max(480) int minutes) {
        return stations.slots(id, from, to, minutes);
    }
}
