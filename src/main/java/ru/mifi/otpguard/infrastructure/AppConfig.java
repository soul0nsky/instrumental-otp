package ru.mifi.otpguard.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class AppConfig {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);
    private static final Properties fallback = new Properties();

    static {
        loadDotEnv();
        loadFallbackProperties();
    }

    private static void loadDotEnv() {
        // Standard location: .env in working directory (project root)
        Path fsEnv = Path.of(".env");
        if (Files.exists(fsEnv)) {
            try (InputStream in = Files.newInputStream(fsEnv)) {
                Properties env = new Properties();
                env.load(in);
                for (String key : env.stringPropertyNames()) {
                    if (System.getenv(key) == null && System.getProperty(key) == null) {
                        System.setProperty(key, env.getProperty(key));
                    }
                }
                log.info(".env loaded from {}", fsEnv.toAbsolutePath());
            } catch (Exception ex) {
                log.warn(".env found but failed to load: {}", ex.getMessage());
            }
            return;
        }
        log.debug(".env not found in working directory – relying on system environment");
    }

    private static void loadFallbackProperties() {
        String[] candidates = {"jwt.properties", "app.properties"};
        for (String file : candidates) {
            try (InputStream in = AppConfig.class.getClassLoader().getResourceAsStream(file)) {
                if (in != null) {
                    fallback.load(in);
                    log.warn("{} loaded as fallback – not recommended for production", file);
                }
            } catch (Exception ignored) {}
        }
    }

    public static String resolve(String key) {
        String val = System.getProperty(key);
        if (notBlank(val)) return val;

        String envKey = key.toUpperCase().replace(".", "_");
        val = System.getenv(envKey);
        if (notBlank(val)) return val;

        val = System.getenv(key.toUpperCase().replace(".", "__"));
        if (notBlank(val)) return val;

        val = fallback.getProperty(key);
        if (notBlank(val)) {
            log.warn("Using {} from fallback properties – move to environment variables", key);
            return val;
        }
        return null;
    }

    public static String require(String key) {
        String val = resolve(key);
        if (val == null) {
            throw new IllegalStateException(
                "Required config key not found: " + key
                + " (env var: " + key.toUpperCase().replace(".", "_") + ")"
            );
        }
        return val;
    }

    public static String resolveOrDefault(String key, String defaultVal) {
        String val = resolve(key);
        return notBlank(val) ? val : defaultVal;
    }

    public static int resolveInt(String key, int defaultVal) {
        String val = resolve(key);
        if (val == null) return defaultVal;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException ex) {
            log.warn("Invalid integer for {}: '{}', using default {}", key, val, defaultVal);
            return defaultVal;
        }
    }

    public static long resolveLong(String key, long defaultVal) {
        String val = resolve(key);
        if (val == null) return defaultVal;
        try {
            return Long.parseLong(val.trim());
        } catch (NumberFormatException ex) {
            log.warn("Invalid long for {}: '{}', using default {}", key, val, defaultVal);
            return defaultVal;
        }
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
