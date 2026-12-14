package com.swain.ChargeHarbour.controller;

import java.net.URI;

import com.swain.ChargeHarbour.config.Actor;
import com.swain.ChargeHarbour.dto.PageDto;
import com.swain.ChargeHarbour.dto.ReservationDto;
import com.swain.ChargeHarbour.service.ReservationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationController {

    private final ReservationService reservations;

    public ReservationController(ReservationService reservations) {
        this.reservations = reservations;
    }

    @PostMapping
    public ResponseEntity<ReservationDto.View> create(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") @Pattern(regexp = "[A-Za-z0-9._:-]{1,128}") String key,
            @Valid @RequestBody ReservationDto.Create input) {
        var result = reservations.create(Actor.from(jwt).id(), key, input);
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .location(URI.create("/api/v1/reservations/" + result.reservation().id()))
                .header("Idempotent-Replayed", Boolean.toString(result.replayed()))
                .body(result.reservation());
    }

    @GetMapping
    public PageDto<ReservationDto.View> mine(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") @PositiveOrZero @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return reservations.mine(Actor.from(jwt).id(), page, size);
    }

    @GetMapping("/{id}")
    public ReservationDto.View reservation(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive long id) {
        return reservations.get(Actor.from(jwt), id);
    }

    @PostMapping("/{id}/confirm")
    public ReservationDto.View confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive long id) {
        return reservations.confirm(Actor.from(jwt), id);
    }

    @PostMapping("/{id}/cancel")
    public ReservationDto.View cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive long id) {
        return reservations.cancel(Actor.from(jwt), id);
    }

    @PostMapping("/{id}/check-in")
    public ReservationDto.View checkIn(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive long id) {
        return reservations.checkIn(Actor.from(jwt), id);
    }

    @PostMapping("/{id}/session/start")
    public ReservationDto.SessionView start(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive long id) {
        return reservations.start(Actor.from(jwt), id);
    }

    @GetMapping("/{id}/session")
    public ReservationDto.SessionView session(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive long id) {
        return reservations.session(Actor.from(jwt), id);
    }

    @PostMapping("/{id}/session/complete")
    public ReservationDto.SessionView complete(@AuthenticationPrincipal Jwt jwt, @PathVariable @Positive long id) {
        return reservations.complete(Actor.from(jwt), id);
    }
}
