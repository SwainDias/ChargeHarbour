package com.swain.ChargeHarbour.controller;

import java.net.URI;

import com.swain.ChargeHarbour.dto.PageDto;
import com.swain.ChargeHarbour.dto.ReservationDto;
import com.swain.ChargeHarbour.dto.StationDto;
import com.swain.ChargeHarbour.entity.ReservationStatus;
import com.swain.ChargeHarbour.service.AdminService;
import com.swain.ChargeHarbour.service.StationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AdminService admin;
    private final StationService stations;

    public AdminController(AdminService admin, StationService stations) {
        this.admin = admin;
        this.stations = stations;
    }

    @GetMapping("/stations")
    public PageDto<StationDto.StationView> stations(@RequestParam(defaultValue = "") @Size(max = 100) String q,
            @RequestParam(defaultValue = "0") @PositiveOrZero @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return stations.list(q, true, page, size);
    }

    @PostMapping("/stations")
    public ResponseEntity<StationDto.StationView> createStation(@Valid @RequestBody StationDto.StationCreate input) {
        var station = admin.createStation(input);
        return ResponseEntity.created(URI.create("/api/v1/stations/" + station.id())).body(station);
    }

    @PutMapping("/stations/{id}")
    public StationDto.StationView updateStation(@PathVariable @Positive long id,
            @Valid @RequestBody StationDto.StationSettings input) {
        return admin.updateStation(id, input);
    }

    @PostMapping("/stations/{id}/chargers")
    public ResponseEntity<StationDto.ChargerView> createCharger(@PathVariable @Positive long id,
            @Valid @RequestBody StationDto.ChargerCreate input) {
        var charger = admin.createCharger(id, input);
        return ResponseEntity.created(URI.create("/api/v1/chargers/" + charger.id())).body(charger);
    }

    @PutMapping("/chargers/{id}")
    public StationDto.ChargerView updateCharger(@PathVariable @Positive long id,
            @Valid @RequestBody StationDto.ChargerSettings input) {
        return admin.updateCharger(id, input);
    }

    @PatchMapping("/chargers/{id}/status")
    public StationDto.ChargerView updateStatus(@PathVariable @Positive long id,
            @Valid @RequestBody StationDto.StatusUpdate input) {
        return admin.updateStatus(id, input.status());
    }

    @GetMapping("/stations/{id}/reservations")
    public PageDto<ReservationDto.View> reservations(@PathVariable @Positive long id,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(defaultValue = "0") @PositiveOrZero @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return admin.reservations(id, status, page, size);
    }

    @GetMapping("/stations/{id}/dashboard")
    public StationDto.Dashboard dashboard(@PathVariable @Positive long id) {
        return admin.dashboard(id);
    }
}
