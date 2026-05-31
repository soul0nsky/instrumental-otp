package ru.mifi.otpguard.server;

import com.sun.net.httpserver.HttpExchange;
import ru.mifi.otpguard.auth.AuthPrincipal;
import ru.mifi.otpguard.core.AccountService;
import ru.mifi.otpguard.domain.Account;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminUsersEndpoint extends AbstractEndpoint {

    private final AccountService accountService;

    public AdminUsersEndpoint() {
        this.accountService = new AccountService();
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
            String path   = ex.getRequestURI().getPath();

            if ("GET".equals(method)) {
                List<Account> accounts = accountService.listRegularUsers();
                List<Map<String, Object>> list = new ArrayList<>();
                for (Account a : accounts) {
                    Map<String, Object> item = new HashMap<>();
                    item.put("id",       a.getId());
                    item.put("username", a.getLogin());
                    item.put("role",     a.getAccountRole().name());
                    list.add(item);
                }
                log.info("Admin listed {} regular accounts", list.size());
                writeOk(ex, list);

            } else if ("DELETE".equals(method)) {
                String[] segments = path.split("/");
                if (segments.length < 5) {
                    writeError(ex, 400, "Account ID is required in path");
                    return;
                }

                long targetId = Long.parseLong(segments[4]);
                Long callerId = principal.accountId();

                if (callerId != null && callerId.equals(targetId)) {
                    writeError(ex, 400, "Cannot remove your own account");
                    return;
                }

                boolean removed = accountService.removeAccount(targetId);
                if (removed) {
                    Map<String, Object> response = new HashMap<>();
                    response.put("message", "Account removed");
                    log.info("Admin removed account id={}", targetId);
                    writeOk(ex, response);
                } else {
                    writeError(ex, 404, "Account not found");
                }

            } else {
                writeError(ex, 405, "Method not allowed");
            }

        } catch (NumberFormatException e) {
            writeError(ex, 400, "Invalid account ID format");
        } catch (Exception e) {
            log.error("Admin users error", e);
            writeError(ex, 500, "Internal server error");
        }
    }
}
