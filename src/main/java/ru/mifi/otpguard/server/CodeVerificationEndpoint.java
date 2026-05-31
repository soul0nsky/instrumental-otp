package ru.mifi.otpguard.server;

import com.sun.net.httpserver.HttpExchange;
import ru.mifi.otpguard.auth.AuthPrincipal;
import ru.mifi.otpguard.core.ProtectionService;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class CodeVerificationEndpoint extends AbstractEndpoint {

    private final ProtectionService protectionService;

    public CodeVerificationEndpoint(ProtectionService protectionService) {
        this.protectionService = protectionService;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        stampRequest(ex);

        if ("OPTIONS".equals(ex.getRequestMethod())) {
            handlePreflight(ex);
            return;
        }
        if (!"POST".equals(ex.getRequestMethod())) {
            writeError(ex, 405, "Method not allowed");
            return;
        }

        AuthPrincipal principal = requireAuth(ex);
        if (principal == null) return;

        try {
            Long accountId = principal.accountId();

            @SuppressWarnings("unchecked")
            Map<String, Object> body = readBody(ex, Map.class);
            String operationRef = (String) body.get("operationId");
            String code         = (String) body.get("code");

            if (operationRef == null || code == null
                    || operationRef.isBlank() || code.isBlank()) {
                writeError(ex, 400, "operationId and code are required");
                return;
            }
            if (!code.matches("\\d+")) {
                writeError(ex, 400, "Code must contain digits only");
                return;
            }

            boolean valid = protectionService.verifyAndConsume(accountId, operationRef, code);

            Map<String, Object> response = new HashMap<>();
            response.put("operationId", operationRef);
            response.put("valid",       valid);
            response.put("message",     valid ? "Code accepted" : "Invalid or expired code");

            log.info("Code verification: account={}, operation={}, valid={}", accountId, operationRef, valid);
            writeOk(ex, response);

        } catch (IOException e) {
            writeError(ex, 400, "Invalid JSON");
        } catch (Exception e) {
            log.error("Verification error", e);
            writeError(ex, 500, "Internal server error");
        }
    }
}
