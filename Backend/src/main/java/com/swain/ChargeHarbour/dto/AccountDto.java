package com.swain.ChargeHarbour.dto;

import java.time.Instant;

import com.swain.ChargeHarbour.entity.Role;
import com.swain.ChargeHarbour.entity.UserAccount;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AccountDto {

    private AccountDto() {
    }

    public record Register(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 12, max = 72) String password,
            @NotBlank @Size(max = 100) String displayName
    ) {
    }

    public record Login(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 72) String password
    ) {
    }

    public record ProfileUpdate(@NotBlank @Size(max = 100) String displayName) {
    }

    public record Profile(long id, String email, String displayName, Role role) {

        public static Profile from(UserAccount user) {
            return new Profile(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
        }
    }

    public record Token(String accessToken, String tokenType, Instant expiresAt, Profile profile) {
    }
}
