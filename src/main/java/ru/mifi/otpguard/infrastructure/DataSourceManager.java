package ru.mifi.otpguard.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class DataSourceManager {

    private static final Logger log = LoggerFactory.getLogger(DataSourceManager.class);

    private static String jdbcUrl;
    private static String dbUser;
    private static String dbPass;

    static {
        initFromConfig();
    }

    private static void initFromConfig() {
        String envUrl  = AppConfig.resolve("DB_URL");
        String envUser = AppConfig.resolve("DB_USERNAME");
        String envPass = AppConfig.resolve("DB_PASSWORD");

        if (envUrl != null && envUser != null && envPass != null) {
            jdbcUrl = envUrl;
            dbUser  = envUser;
            dbPass  = envPass;
            log.info("DB config loaded from environment variables");
        } else {
            loadFromFile();
        }

        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException ex) {
            throw new RuntimeException("PostgreSQL driver not found on classpath", ex);
        }
    }

    private static void loadFromFile() {
        try (InputStream in = DataSourceManager.class
                .getClassLoader().getResourceAsStream("db.properties")) {
            if (in == null) {
                throw new RuntimeException("db.properties not found and DB env vars are not set");
            }
            Properties p = new Properties();
            p.load(in);
            jdbcUrl = p.getProperty("db.url");
            dbUser  = p.getProperty("db.username");
            dbPass  = p.getProperty("db.password");
            log.info("DB config loaded from db.properties");
        } catch (Exception ex) {
            throw new RuntimeException("Failed to load DB configuration", ex);
        }
    }

    public static Connection openConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, dbUser, dbPass);
    }

    public static boolean ping() {
        try (Connection c = openConnection()) {
            return c != null && !c.isClosed();
        } catch (SQLException ex) {
            log.error("DB ping failed: {}", ex.getMessage());
            return false;
        }
    }
}
