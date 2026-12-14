package com.swain.ChargeHarbour.config;

import com.swain.ChargeHarbour.entity.Role;
import org.springframework.security.oauth2.jwt.Jwt;

public record Actor(long id, Role role) {

    public static Actor from(Jwt jwt) {
        return new Actor(Long.parseLong(jwt.getSubject()), Role.valueOf(jwt.getClaimAsString("role")));
    }

    public boolean admin() {
        return role == Role.ADMIN;
    }
}
