package com.securebank.auth;

import com.securebank.common.ApiException;
import com.securebank.user.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
// ApiException must not roll back, otherwise failed-login counts would be lost.
@Transactional(noRollbackFor = ApiException.class)
public class AuthService {
    public record Tokens(String accessToken, String refreshToken) {}

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwtEncoder;
    private final long accessMinutes, refreshDays;
    private final SecureRandom random = new SecureRandom();

    AuthService(UserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder encoder,
                JwtEncoder jwtEncoder, @Value("${app.jwt.access-minutes}") long accessMinutes,
                @Value("${app.jwt.refresh-days}") long refreshDays) {
        this.users = users; this.refreshTokens = refreshTokens; this.encoder = encoder;
        this.jwtEncoder = jwtEncoder; this.accessMinutes = accessMinutes; this.refreshDays = refreshDays;
    }

    public void register(String email, String password) {
        String normalized = normalize(email);
        if (users.existsByEmail(normalized)) throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        users.save(new User(normalized, encoder.encode(password), User.Role.CUSTOMER));
    }

    public Tokens login(String email, String password) {
        User user = users.findByEmail(normalize(email)).orElseThrow(this::badCredentials);
        if (user.isLocked()) throw badCredentials();
        if (!encoder.matches(password, user.getPasswordHash())) {
            user.loginFailed();
            throw badCredentials();
        }
        user.loginSucceeded();
        return issue(user);
    }

    /** Refresh tokens are single use: each call deletes the old one and issues a new pair. */
    public Tokens refresh(String token) {
        RefreshToken stored = refreshTokens.findByTokenHash(hash(token)).orElseThrow(this::badCredentials);
        refreshTokens.delete(stored);
        if (stored.isExpired()) throw badCredentials();
        return issue(stored.getUser());
    }

    public void logout(String token) {
        refreshTokens.findByTokenHash(hash(token)).ifPresent(refreshTokens::delete);
    }

    private Tokens issue(User user) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
            .issuer("https://securebank.local")
            .subject(user.getId().toString())
            .claim("role", user.getRole().name())
            .issuedAt(now)
            .expiresAt(now.plus(accessMinutes, ChronoUnit.MINUTES))
            .build();
        String access = jwtEncoder.encode(JwtEncoderParameters.from(
            JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(hash(refresh), user, now.plus(refreshDays, ChronoUnit.DAYS)));
        return new Tokens(access, refresh);
    }

    private ApiException badCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
    }

    private static String normalize(String email) { return email.trim().toLowerCase(Locale.ROOT); }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
