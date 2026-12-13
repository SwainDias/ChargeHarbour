package com.swain.ChargeHarbour.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "stations")
public class Station {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 255)
    private String address;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal powerLimitKw;

    @Column(nullable = false)
    private boolean active;

    protected Station() {
    }

    public Station(String code, String name, String address, String city, BigDecimal powerLimitKw, boolean active) {
        this.code = code;
        this.name = name;
        this.address = address;
        this.city = city;
        this.powerLimitKw = powerLimitKw;
        this.active = active;
    }

    public void update(String name, String address, String city, BigDecimal powerLimitKw, boolean active) {
        this.name = name;
        this.address = address;
        this.city = city;
        this.powerLimitKw = powerLimitKw;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getCity() {
        return city;
    }

    public BigDecimal getPowerLimitKw() {
        return powerLimitKw;
    }

    public boolean isActive() {
        return active;
    }
}
