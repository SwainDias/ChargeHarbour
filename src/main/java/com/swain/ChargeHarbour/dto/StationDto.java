package com.swain.ChargeHarbour.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.swain.ChargeHarbour.entity.Charger;
import com.swain.ChargeHarbour.entity.ChargerStatus;
import com.swain.ChargeHarbour.entity.Connector;
import com.swain.ChargeHarbour.entity.ReservationStatus;
import com.swain.ChargeHarbour.entity.Station;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class StationDto {

    public static final String CURRENCY = "INR";
    private static final String CODE_PATTERN = "[A-Z0-9][A-Z0-9-]{0,31}";

    private StationDto() {
    }

    public record StationView(long id, String code, String name, String address, String city,
                              BigDecimal powerLimitKw, boolean active) {

        public static StationView from(Station station) {
            return new StationView(station.getId(), station.getCode(), station.getName(), station.getAddress(),
                    station.getCity(), station.getPowerLimitKw(), station.isActive());
        }
    }

    public record ChargerView(long id, long stationId, String code, Connector connector, BigDecimal powerKw,
                              BigDecimal pricePerKwh, String currency, ChargerStatus status) {

        public static ChargerView from(Charger charger) {
            return new ChargerView(charger.getId(), charger.getStationId(), charger.getCode(),
                    charger.getConnector(), charger.getPowerKw(), charger.getPricePerKwh(), CURRENCY,
                    charger.getStatus());
        }
    }

    public record StationCreate(
            @NotNull @Pattern(regexp = CODE_PATTERN) String code,
            @NotNull @Valid StationSettings settings
    ) {
    }

    public record StationSettings(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 255) String address,
            @NotBlank @Size(max = 100) String city,
            @NotNull @Positive @Digits(integer = 6, fraction = 2) BigDecimal powerLimitKw,
            @NotNull Boolean active
    ) {
    }

    public record ChargerCreate(
            @NotNull @Pattern(regexp = CODE_PATTERN) String code,
            @NotNull @Valid ChargerSettings settings
    ) {
    }

    public record ChargerSettings(
            @NotNull Connector connector,
            @NotNull @Positive @Digits(integer = 6, fraction = 2) BigDecimal powerKw,
            @NotNull @PositiveOrZero @Digits(integer = 6, fraction = 2) BigDecimal pricePerKwh,
            @NotNull ChargerStatus status
    ) {
    }

    public record StatusUpdate(@NotNull ChargerStatus status) {
    }

    public enum AvailabilityReason {
        AVAILABLE, STATION_INACTIVE, CHARGER_UNAVAILABLE, CHARGER_RESERVED, STATION_CAPACITY_EXCEEDED
    }

    public record Availability(long chargerId, Instant startsAt, Instant endsAt, boolean available,
                               AvailabilityReason reason) {

        public Availability(long chargerId, Instant startsAt, Instant endsAt, AvailabilityReason reason) {
            this(chargerId, startsAt, endsAt, reason == AvailabilityReason.AVAILABLE, reason);
        }
    }

    public record Slots(long chargerId, List<Availability> slots) {
    }

    public record Dashboard(long stationId, long chargers, long operationalChargers,
                            Map<ReservationStatus, Long> reservations, long activeSessions, long completedSessions,
                            BigDecimal completedEnergyKwh, BigDecimal estimatedCost, String currency) {
    }
}
