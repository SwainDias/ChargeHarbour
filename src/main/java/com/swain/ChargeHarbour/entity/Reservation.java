package com.swain.ChargeHarbour.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reservations")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private long driverId;

    @Column(nullable = false)
    private long stationId;

    @Column(nullable = false)
    private long chargerId;

    @Column(nullable = false, length = 128)
    private String idempotencyKey;

    @Column(nullable = false)
    private Instant startsAt;

    @Column(nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    private Instant deadlineAt;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal powerKw;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal pricePerKwh;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Reservation() {
    }

    public Reservation(long driverId, Charger charger, String idempotencyKey,
                       Instant startsAt, Instant endsAt, Instant deadlineAt, Instant now) {
        this.driverId = driverId;
        this.stationId = charger.getStationId();
        this.chargerId = charger.getId();
        this.idempotencyKey = idempotencyKey;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.status = ReservationStatus.PENDING;
        this.deadlineAt = deadlineAt;
        this.powerKw = charger.getPowerKw();
        this.pricePerKwh = charger.getPricePerKwh();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void transition(ReservationStatus status, Instant deadlineAt, Instant now) {
        this.status = status;
        this.deadlineAt = deadlineAt;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public long getDriverId() {
        return driverId;
    }

    public long getStationId() {
        return stationId;
    }

    public long getChargerId() {
        return chargerId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Instant getDeadlineAt() {
        return deadlineAt;
    }

    public BigDecimal getPowerKw() {
        return powerKw;
    }

    public BigDecimal getPricePerKwh() {
        return pricePerKwh;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
