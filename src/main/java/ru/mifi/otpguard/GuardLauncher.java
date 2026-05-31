package ru.mifi.otpguard;

import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mifi.otpguard.core.AccountService;
import ru.mifi.otpguard.core.ProtectionService;
import ru.mifi.otpguard.domain.AccountRole;
import ru.mifi.otpguard.infrastructure.AppConfig;
import ru.mifi.otpguard.infrastructure.DataSourceManager;
import ru.mifi.otpguard.server.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;

public class GuardLauncher {

    private static final Logger log = LoggerFactory.getLogger(GuardLauncher.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? parsePort(args[0]) : 8080;

        log.info("Starting OTP Guard Service on port {}", port);

        if (!DataSourceManager.ping()) {
            log.error("Database is unreachable – check DB_URL / db.properties");
            System.exit(1);
        }

        runMigration();

        ProtectionService protectionService = new ProtectionService();
        protectionService.startExpiryWatcher(60);

        RequestRouter router = buildRouter(protectionService);

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", router);
        server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(10));
        server.start();

        log.info("OTP Guard running at http://localhost:{}/api", port);
        printEndpoints(port);

        bootstrapAdmin();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down OTP Guard...");
            server.stop(5);
            protectionService.stopExpiryWatcher();
            log.info("OTP Guard stopped");
        }, "shutdown-hook"));
    }

    private static RequestRouter buildRouter(ProtectionService protectionService) {
        RequestRouter router = new RequestRouter();
        router.route("/api/register",       new RegistrationEndpoint());
        router.route("/api/login",          new AuthEndpoint());
        router.route("/api/otp/generate",   new CodeGenerationEndpoint(protectionService));
        router.route("/api/otp/validate",   new CodeVerificationEndpoint(protectionService));
        router.route("/api/admin/config",   new AdminSettingsEndpoint(protectionService));
        router.route("/api/admin/users",    new AdminUsersEndpoint());
        return router;
    }

    private static void runMigration() {
        log.info("Running DB migration...");
        try (Connection conn = DataSourceManager.openConnection()) {
            var stmt = conn.createStatement();
            var sql = new String(GuardLauncher.class.getClassLoader()
                .getResourceAsStream("db/V1__init.sql").readAllBytes());
            stmt.execute(sql);
            log.info("Migration applied");
        } catch (Exception ex) {
            if (ex.getMessage() != null && ex.getMessage().contains("already exists")) {
                log.debug("Tables already exist – skipping migration");
            } else {
                log.warn("Migration skipped or partial: {}", ex.getMessage());
            }
        }
    }

    private static void bootstrapAdmin() {
        try {
            AccountService accountService = new AccountService();
            if (accountService.findByLogin("admin").isEmpty() && !isAnyAdminPresent(accountService)) {
                String adminLogin    = AppConfig.resolveOrDefault("OTP_ADMIN_USERNAME", "admin");
                String adminPassword = AppConfig.resolve("OTP_ADMIN_PASSWORD");
                boolean generated    = false;

                if (adminPassword == null || adminPassword.isBlank()) {
                    adminPassword = generateSecurePassword();
                    generated = true;
                }

                accountService.registerAccount(adminLogin, adminPassword, AccountRole.ADMIN);

                log.info("═══════════════════════════════════════");
                log.info("  ADMIN ACCOUNT CREATED");
                log.info("  Login:    {}", adminLogin);
                log.info("  Password: {}", adminPassword);
                if (generated) {
                    log.warn("  ⚠ Auto-generated password – save it now!");
                    log.warn("  Set OTP_ADMIN_PASSWORD env var to avoid regeneration.");
                }
                log.info("═══════════════════════════════════════");
            } else {
                log.info("Admin account already exists");
            }
        } catch (Exception ex) {
            log.error("Failed to bootstrap admin: {}", ex.getMessage());
        }
    }

    private static boolean isAnyAdminPresent(AccountService svc) {
        try {
            return svc.adminExists();
        } catch (SQLException ex) {
            return false;
        }
    }

    private static String generateSecurePassword() {
        String pool = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%";
        StringBuilder pw = new StringBuilder(16);
        for (int i = 0; i < 16; i++) pw.append(pool.charAt(RANDOM.nextInt(pool.length())));
        return pw.toString();
    }

    private static int parsePort(String s) {
        try { return Integer.parseInt(s.trim()); }
        catch (Exception ex) { return 8080; }
    }

    private static void printEndpoints(int port) {
        System.out.println();
        System.out.println("  POST   http://localhost:" + port + "/api/register");
        System.out.println("  POST   http://localhost:" + port + "/api/login");
        System.out.println("  POST   http://localhost:" + port + "/api/otp/generate");
        System.out.println("  POST   http://localhost:" + port + "/api/otp/validate");
        System.out.println("  GET    http://localhost:" + port + "/api/admin/config");
        System.out.println("  PUT    http://localhost:" + port + "/api/admin/config");
        System.out.println("  GET    http://localhost:" + port + "/api/admin/users");
        System.out.println("  DELETE http://localhost:" + port + "/api/admin/users/{id}");
        System.out.println();
    }
}
