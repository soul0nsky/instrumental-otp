package ru.mifi.otpguard.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import io.jsonwebtoken.Claims;
import ru.mifi.otpguard.auth.AuthPrincipal;
import ru.mifi.otpguard.auth.TokenManager;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public abstract class AbstractEndpoint implements HttpHandler {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    protected static final ObjectMapper JSON = new ObjectMapper()
        .registerModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private static final ThreadLocal<Long> REQUEST_CLOCK = new ThreadLocal<>();

    protected void writeJson(HttpExchange ex, int status, Object body) throws IOException {
        byte[] bytes = JSON.writeValueAsBytes(body);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    protected void writeError(HttpExchange ex, int status, String message) throws IOException {
        log.warn("{} {} → {} {}", ex.getRequestMethod(), ex.getRequestURI().getPath(), status, message);
        Map<String, Object> body = new HashMap<>();
        body.put("error", message);
        body.put("status", status);
        writeJson(ex, status, body);
        stampResponse(ex, status);
    }

    protected void writeOk(HttpExchange ex, Object data) throws IOException {
        writeJson(ex, 200, data);
        stampResponse(ex, 200);
    }

    protected void writeCreated(HttpExchange ex, Object data) throws IOException {
        writeJson(ex, 201, data);
        stampResponse(ex, 201);
    }

    protected String readBody(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    protected <T> T readBody(HttpExchange ex, Class<T> type) throws IOException {
        String raw = readBody(ex);
        try {
            return JSON.readValue(raw, type);
        } catch (Exception e) {
            log.warn("Bad JSON: {}", e.getMessage());
            throw new IOException("Invalid JSON", e);
        }
    }

    protected String extractBearerToken(HttpExchange ex) {
        String header = ex.getRequestHeaders().getFirst("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        return null;
    }

    protected void handlePreflight(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
        ex.sendResponseHeaders(204, -1);
        ex.close();
    }

    protected void stampRequest(HttpExchange ex) {
        REQUEST_CLOCK.set(System.currentTimeMillis());
        log.info("→ {} {}", ex.getRequestMethod(), ex.getRequestURI().getPath());
    }

    protected void stampResponse(HttpExchange ex, int status) {
        Long start = REQUEST_CLOCK.get();
        if (start != null) {
            log.info("← {} {} {} ({}ms)",
                ex.getRequestMethod(), ex.getRequestURI().getPath(),
                status, System.currentTimeMillis() - start);
            REQUEST_CLOCK.remove();
        }
    }

    protected AuthPrincipal requireAuth(HttpExchange ex) throws IOException {
        String token = extractBearerToken(ex);
        if (token == null) {
            writeError(ex, 401, "Unauthorized");
            return null;
        }
        Claims claims = TokenManager.parseTokenSafe(token);
        if (claims == null) {
            writeError(ex, 401, "Unauthorized");
            return null;
        }
        return new AuthPrincipal(
            claims.get("accountId", Long.class),
            claims.getSubject(),
            claims.get("role", String.class)
        );
    }

    protected AuthPrincipal requireAdmin(HttpExchange ex) throws IOException {
        AuthPrincipal principal = requireAuth(ex);
        if (principal != null && !principal.isAdmin()) {
            writeError(ex, 403, "Admin access required");
            return null;
        }
        return principal;
    }
}
