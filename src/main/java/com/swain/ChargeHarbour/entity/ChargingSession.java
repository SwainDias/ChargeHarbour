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
@Table(name = "charging_sessions")
public class ChargingSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private long reservationId;

    @Column(nullable = false)
    private long chargerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SessionStatus status;

    @Column(nullable = false)
    private Instant startedAt;

    private Instant endedAt;

    @Column(nullable = false)
    private long durationSeconds;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal energyKwh;

    @Column(nullable = false, precision = 16, scale = 2)
    private BigDecimal estimatedCost;

    protected ChargingSession() {
    }

    public ChargingSession(Reservation reservation, Instant startedAt) {
        this.reservationId = reservation.getId();
        this.chargerId = reservation.getChargerId();
        this.status = SessionStatus.ACTIVE;
        this.startedAt = startedAt;
        this.energyKwh = BigDecimal.ZERO.setScale(3);
        this.estimatedCost = BigDecimal.ZERO.setScale(2);
    }

    public void complete(Instant endedAt, long durationSeconds, BigDecimal energyKwh, BigDecimal estimatedCost) {
        this.status = SessionStatus.COMPLETED;
        this.endedAt = endedAt;
        this.durationSeconds = durationSeconds;
        this.energyKwh = energyKwh;
        this.estimatedCost = estimatedCost;
    }

    public Long getId() {
        return id;
    }

    public long getReservationId() {
        return reservationId;
    }

    public long getChargerId() {
        return chargerId;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public long getDurationSeconds() {
        return durationSeconds;
    }

    public BigDecimal getEnergyKwh() {
        return energyKwh;
    }

    public BigDecimal getEstimatedCost() {
        return estimatedCost;
    }
}
