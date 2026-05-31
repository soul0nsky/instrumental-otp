package ru.mifi.otpguard.server;

import com.sun.net.httpserver.HttpExchange;
import ru.mifi.otpguard.auth.AuthPrincipal;
import ru.mifi.otpguard.core.ProtectionService;
import ru.mifi.otpguard.domain.DeliveryType;
import ru.mifi.otpguard.domain.ProtectionCode;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class CodeGenerationEndpoint extends AbstractEndpoint {

    private final ProtectionService protectionService;

    public CodeGenerationEndpoint(ProtectionService protectionService) {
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
            String channelRaw   = body.containsKey("channel") ? (String) body.get("channel") : "FILE";
            String destination  = (String) body.get("destination");

            if (operationRef == null || operationRef.isBlank()) {
                writeError(ex, 400, "operationId is required");
                return;
            }
            if (operationRef.length() > 100) {
                writeError(ex, 400, "operationId is too long (max 100 chars)");
                return;
            }
            if (destination == null || destination.isBlank()) {
                writeError(ex, 400, "destination is required");
                return;
            }

            DeliveryType deliveryType = DeliveryType.fromString(channelRaw);

            ProtectionCode issued = protectionService.issueCode(accountId, operationRef, deliveryType, destination);

            Map<String, Object> response = new HashMap<>();
            response.put("operationId",  issued.getOperationRef());
            response.put("channel",      issued.getDeliveryType().name());
            response.put("validUntil",   issued.getValidUntil().toString());
            response.put("message",      "Code dispatched via " + issued.getDeliveryType().name());

            log.info("Code issued: account={}, operation={}, channel={}", accountId, operationRef, deliveryType);
            writeCreated(ex, response);

        } catch (IllegalStateException e) {
            writeError(ex, 409, e.getMessage());
        } catch (IllegalArgumentException e) {
            writeError(ex, 400, e.getMessage());
        } catch (RuntimeException e) {
            log.error("Dispatch failed: {}", e.getMessage());
            writeError(ex, 500, e.getMessage());
        } catch (IOException e) {
            writeError(ex, 400, "Invalid JSON");
        } catch (Exception e) {
            log.error("Code generation error", e);
            writeError(ex, 500, "Internal server error");
        }
    }
}
