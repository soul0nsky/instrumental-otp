package ru.mifi.otpguard.server;

import com.sun.net.httpserver.HttpExchange;
import ru.mifi.otpguard.core.AccountService;
import ru.mifi.otpguard.domain.Account;
import ru.mifi.otpguard.domain.AccountRole;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class RegistrationEndpoint extends AbstractEndpoint {

    private final AccountService accountService;

    public RegistrationEndpoint() {
        this.accountService = new AccountService();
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

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = readBody(ex, Map.class);

            String login    = (String) body.get("username");
            String password = (String) body.get("password");

            if (login == null || password == null) {
                writeError(ex, 400, "username and password are required");
                return;
            }
            if (login.length() < 3 || login.length() > 50) {
                writeError(ex, 400, "username must be 3–50 characters");
                return;
            }
            if (!login.matches("^[a-zA-Z0-9_]+$")) {
                writeError(ex, 400, "username may only contain letters, digits and underscore");
                return;
            }
            if (password.length() < 6) {
                writeError(ex, 400, "password must be at least 6 characters");
                return;
            }

            String roleStr = body.containsKey("role") ? (String) body.get("role") : "USER";
            AccountRole role;
            try {
                role = AccountRole.valueOf(roleStr.toUpperCase());
            } catch (IllegalArgumentException e) {
                writeError(ex, 400, "Invalid role: " + roleStr + ". Allowed: USER, ADMIN");
                return;
            }

            Account account = accountService.registerAccount(login, password, role);

            Map<String, Object> response = new HashMap<>();
            response.put("id",       account.getId());
            response.put("username", account.getLogin());
            response.put("role",     account.getAccountRole().name());

            log.info("Account registered: {}", login);
            writeCreated(ex, response);

        } catch (IllegalArgumentException e) {
            writeError(ex, 409, e.getMessage());
        } catch (IllegalStateException e) {
            writeError(ex, 403, e.getMessage());
        } catch (IOException e) {
            writeError(ex, 400, "Invalid JSON");
        } catch (Exception e) {
            log.error("Registration error", e);
            writeError(ex, 500, "Internal server error");
        }
    }
}
