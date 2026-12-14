package com.swain.ChargeHarbour.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "chargers")
public class Charger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private long stationId;

    @Column(nullable = false, length = 32)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Connector connector;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal powerKw;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal pricePerKwh;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChargerStatus status;

    protected Charger() {
    }

    public Charger(long stationId, String code, Connector connector, BigDecimal powerKw, BigDecimal pricePerKwh, ChargerStatus status) {
        this.stationId = stationId;
        this.code = code;
        this.connector = connector;
        this.powerKw = powerKw;
        this.pricePerKwh = pricePerKwh;
        this.status = status;
    }

    public void update(Connector connector, BigDecimal powerKw, BigDecimal pricePerKwh, ChargerStatus status) {
        this.connector = connector;
        this.powerKw = powerKw;
        this.pricePerKwh = pricePerKwh;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public long getStationId() {
        return stationId;
    }

    public String getCode() {
        return code;
    }

    public Connector getConnector() {
        return connector;
    }

    public BigDecimal getPowerKw() {
        return powerKw;
    }

    public BigDecimal getPricePerKwh() {
        return pricePerKwh;
    }

    public ChargerStatus getStatus() {
        return status;
    }
}
