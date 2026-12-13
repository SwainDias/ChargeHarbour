package com.swain.ChargeHarbour.config;

import com.swain.ChargeHarbour.dto.AccountDto;
import com.swain.ChargeHarbour.service.AccountService;
import jakarta.validation.Validator;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements ApplicationRunner {

    private final AccountService accounts;
    private final PlatformProperties properties;
    private final Validator validator;

    public AdminBootstrap(AccountService accounts, PlatformProperties properties, Validator validator) {
        this.accounts = accounts;
        this.properties = properties;
        this.validator = validator;
    }

    @Override
    public void run(ApplicationArguments args) {
        String email = properties.adminEmail();
        String password = properties.adminPassword();
        if (email.isBlank() && password.isBlank()) {
            return;
        }
        var input = new AccountDto.Register(email, password, "Station administrator");
        if (!validator.validate(input).isEmpty()) {
            throw new IllegalArgumentException("Set a valid ADMIN_EMAIL and ADMIN_PASSWORD together");
        }
        accounts.bootstrapAdmin(email, password);
    }
}
