package com.swain.ChargeHarbour.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import com.swain.ChargeHarbour.config.PlatformProperties;
import com.swain.ChargeHarbour.config.SecurityConfiguration;
import com.swain.ChargeHarbour.dto.AccountDto;
import com.swain.ChargeHarbour.entity.Role;
import com.swain.ChargeHarbour.entity.UserAccount;
import com.swain.ChargeHarbour.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final PlatformProperties properties;
    private final Clock clock;
    private final String dummyHash;

    public AccountService(UserRepository users, PasswordEncoder passwords, JwtEncoder encoder,
                          PlatformProperties properties, Clock clock) {
        this.users = users;
        this.passwords = passwords;
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public AccountDto.Token register(AccountDto.Register request) {
        requirePasswordSize(request.password());
        String email = normalize(request.email());
        if (email.equals(normalize(properties.adminEmail()))) {
            throw ApiException.conflict("EMAIL_TAKEN", "An account already exists for this email");
        }
        var account = new UserAccount(email, request.displayName().strip(),
                passwords.encode(request.password()), Role.DRIVER);
        return token(users.saveAndFlush(account));
    }

    @Transactional(readOnly = true)
    public AccountDto.Token login(AccountDto.Login request) {
        requirePasswordSize(request.password());
        Optional<UserAccount> account = users.findByEmail(normalize(request.email()));
        String hash = account.map(UserAccount::getPasswordHash).orElse(dummyHash);
        if (!passwords.matches(request.password(), hash) || account.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
        }
        return token(account.orElseThrow());
    }

    @Transactional(readOnly = true)
    public AccountDto.Profile profile(long id) {
        return AccountDto.Profile.from(findUser(id));
    }

    @Transactional
    public AccountDto.Profile update(long id, AccountDto.ProfileUpdate request) {
        var account = users.lockById(id).orElseThrow(() -> ApiException.missing("Account"));
        account.rename(request.displayName().strip());
        return AccountDto.Profile.from(account);
    }

    @Transactional
    public void bootstrapAdmin(String email, String password) {
        requirePasswordSize(password);
        String normalized = normalize(email);
        users.insertAdminIfAbsent(normalized, passwords.encode(password));
        if (users.findByEmail(normalized).orElseThrow().getRole() != Role.ADMIN) {
            throw new IllegalStateException("ADMIN_EMAIL is already registered as a driver");
        }
    }

    private UserAccount findUser(long id) {
        return users.findById(id).orElseThrow(() -> ApiException.missing("Account"));
    }

    private AccountDto.Token token(UserAccount account) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(properties.tokenLifetime()).truncatedTo(ChronoUnit.SECONDS);
        var claims = JwtClaimsSet.builder()
                .issuer(SecurityConfiguration.ISSUER)
                .audience(List.of(SecurityConfiguration.AUDIENCE))
                .subject(account.getId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim("role", account.getRole().name())
                .build();
        var headers = JwsHeader.with(MacAlgorithm.HS256).build();
        var token = encoder.encode(JwtEncoderParameters.from(headers, claims));
        return new AccountDto.Token(token.getTokenValue(), "Bearer", expiresAt, AccountDto.Profile.from(account));
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static void requirePasswordSize(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.invalid("INVALID_PASSWORD", "Password must be at most 72 UTF-8 bytes");
        }
    }
}
