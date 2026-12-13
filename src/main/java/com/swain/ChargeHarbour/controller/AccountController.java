package com.swain.ChargeHarbour.controller;

import com.swain.ChargeHarbour.config.Actor;
import com.swain.ChargeHarbour.dto.AccountDto;
import com.swain.ChargeHarbour.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AccountController {

    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountDto.Token register(@Valid @RequestBody AccountDto.Register input) {
        return accounts.register(input);
    }

    @PostMapping("/login")
    public AccountDto.Token login(@Valid @RequestBody AccountDto.Login input) {
        return accounts.login(input);
    }

    @GetMapping("/me")
    public AccountDto.Profile profile(@AuthenticationPrincipal Jwt jwt) {
        return accounts.profile(Actor.from(jwt).id());
    }

    @PatchMapping("/me")
    public AccountDto.Profile update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AccountDto.ProfileUpdate input) {
        return accounts.update(Actor.from(jwt).id(), input);
    }
}
