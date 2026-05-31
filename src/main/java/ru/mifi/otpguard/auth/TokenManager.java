package ru.mifi.otpguard.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mifi.otpguard.infrastructure.AppConfig;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

public class TokenManager {

    private static final Logger log = LoggerFactory.getLogger(TokenManager.class);

    private static final SecretKey SIGNING_KEY;
    private static final long TOKEN_LIFETIME_MS;

    static {
        String secret = AppConfig.resolveOrDefault("GUARD_JWT_SECRET",
                AppConfig.resolveOrDefault("JWT_SECRET", ""));

        if (secret.length() < 32) {
            log.warn("JWT secret is short ({} chars) – minimum recommended: 32", secret.length());
            if (secret.isBlank()) {
                throw new IllegalStateException("JWT secret is not configured (GUARD_JWT_SECRET env var)");
            }
        }

        SIGNING_KEY = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        TOKEN_LIFETIME_MS = AppConfig.resolveLong("GUARD_JWT_EXPIRATION_MS",
                AppConfig.resolveLong("JWT_EXPIRATION_MS", 86_400_000L));

        log.info("TokenManager initialised, token lifetime: {} ms", TOKEN_LIFETIME_MS);
    }

    public static String issueToken(Long accountId, String login, String role) {
        Date now    = new Date();
        Date expiry = new Date(now.getTime() + TOKEN_LIFETIME_MS);

        return Jwts.builder()
                .subject(login)
                .claim("accountId", accountId)
                .claim("role", role)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(SIGNING_KEY, Jwts.SIG.HS256)
                .compact();
    }

    public static Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(SIGNING_KEY)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public static Long extractAccountId(String token) {
        return parseToken(token).get("accountId", Long.class);
    }

    public static String extractLogin(String token) {
        return parseToken(token).getSubject();
    }

    public static String extractRole(String token) {
        return parseToken(token).get("role", String.class);
    }

    public static Claims parseTokenSafe(String token) {
        try { return parseToken(token); } catch (Exception ex) { return null; }
    }

    public static boolean isValid(String token) {
        return parseTokenSafe(token) != null;
    }

    public static boolean hasAdminRole(String token) {
        try {
            return "ADMIN".equals(extractRole(token));
        } catch (Exception ex) {
            return false;
        }
    }
}
