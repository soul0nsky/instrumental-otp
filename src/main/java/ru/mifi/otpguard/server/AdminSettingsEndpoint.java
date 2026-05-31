package ru.mifi.otpguard.server;

import com.sun.net.httpserver.HttpExchange;
import ru.mifi.otpguard.auth.AuthPrincipal;
import ru.mifi.otpguard.core.ProtectionService;
import ru.mifi.otpguard.domain.ServiceSettings;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class AdminSettingsEndpoint extends AbstractEndpoint {

    private final ProtectionService protectionService;

    public AdminSettingsEndpoint(ProtectionService protectionService) {
        this.protectionService = protectionService;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        stampRequest(ex);

        if ("OPTIONS".equals(ex.getRequestMethod())) {
            handlePreflight(ex);
            return;
        }

        AuthPrincipal principal = requireAdmin(ex);
        if (principal == null) return;

        try {
            String method = ex.getRequestMethod();

            if ("GET".equals(method)) {
                ServiceSettings cfg = protectionService.fetchSettings();
                Map<String, Object> response = new HashMap<>();
                response.put("digitCount",    cfg.getDigitCount());
                response.put("validSeconds",  cfg.getValidSeconds());
                response.put("modifiedAt",    cfg.getModifiedAt() != null ? cfg.getModifiedAt().toString() : null);
                log.info("Admin fetched settings");
                writeOk(ex, response);

            } else if ("PUT".equals(method)) {
                @SuppressWarnings("unchecked")
                Map<String, Object> body = readBody(ex, Map.class);

                Object dcRaw = body.get("codeLength");
                Object vsRaw = body.get("ttlSeconds");

                if (dcRaw == null || vsRaw == null) {
                    writeError(ex, 400, "codeLength and ttlSeconds are required");
                    return;
                }

                int digitCount   = ((Number) dcRaw).intValue();
                int validSeconds = ((Number) vsRaw).intValue();

                protectionService.updateSettings(digitCount, validSeconds);
                log.info("Admin updated settings: digitCount={}, validSeconds={}", digitCount, validSeconds);

                Map<String, Object> response = new HashMap<>();
                response.put("message", "Settings updated");
                writeOk(ex, response);

            } else {
                writeError(ex, 405, "Method not allowed");
            }

        } catch (IllegalArgumentException e) {
            writeError(ex, 400, e.getMessage());
        } catch (IOException e) {
            writeError(ex, 400, "Invalid JSON");
        } catch (Exception e) {
            log.error("Admin settings error", e);
            writeError(ex, 500, "Internal server error");
        }
    }
}
