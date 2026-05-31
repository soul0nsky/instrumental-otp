package ru.mifi.otpguard.server;

import com.sun.net.httpserver.HttpExchange;
import ru.mifi.otpguard.auth.TokenManager;
import ru.mifi.otpguard.core.AccountService;
import ru.mifi.otpguard.domain.Account;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class AuthEndpoint extends AbstractEndpoint {

    private final AccountService accountService;

    public AuthEndpoint() {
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

            Account account = accountService.authenticate(login, password);
            String token    = TokenManager.issueToken(account.getId(), account.getLogin(),
                                                       account.getAccountRole().name());

            Map<String, Object> response = new HashMap<>();
            response.put("token",    token);
            response.put("username", account.getLogin());
            response.put("role",     account.getAccountRole().name());

            log.info("Account authenticated: {}", login);
            writeOk(ex, response);

        } catch (IllegalArgumentException e) {
            writeError(ex, 401, e.getMessage());
        } catch (IOException e) {
            writeError(ex, 400, "Invalid JSON");
        } catch (Exception e) {
            log.error("Login error", e);
            writeError(ex, 500, "Internal server error");
        }
    }
}
