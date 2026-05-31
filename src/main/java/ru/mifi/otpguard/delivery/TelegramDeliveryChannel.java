package ru.mifi.otpguard.delivery;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mifi.otpguard.infrastructure.AppConfig;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

public class TelegramDeliveryChannel implements DeliveryChannel {

    private static final Logger log = LoggerFactory.getLogger(TelegramDeliveryChannel.class);

    private final String botToken;
    private final String chatId;
    private final HttpClient httpClient;
    private final boolean configured;

    public TelegramDeliveryChannel() {
        Properties cfg = loadConfig();

        String token = resolveValue(cfg, "telegram.bot.token", "TELEGRAM_BOT_TOKEN");
        String chat  = resolveValue(cfg, "telegram.chat.id",   "TELEGRAM_CHAT_ID");

        this.configured = token != null && !token.isBlank() && chat != null && !chat.isBlank();
        this.botToken   = token != null ? token : "";
        this.chatId     = chat  != null ? chat  : "";
        this.httpClient = HttpClient.newHttpClient();

        if (configured) log.info("TelegramDeliveryChannel configured, chatId={}", chatId);
        else log.warn("TelegramDeliveryChannel: token/chatId not set – emulation mode");
    }

    @Override
    public boolean dispatch(String destination, String code) {
        if (!configured) {
            log.info("[TELEGRAM EMULATION] Destination={} Code={}", destination, code);
            return true;
        }

        String text = URLEncoder.encode(
            destination + ", your verification code: " + code, StandardCharsets.UTF_8
        );
        String url = "https://api.telegram.org/bot" + botToken
                   + "/sendMessage?chat_id=" + chatId + "&text=" + text;

        try {
            HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

            if (resp.statusCode() == 200) {
                log.info("Telegram message sent to chatId={}", chatId);
                return true;
            } else {
                log.error("Telegram API returned status {}", resp.statusCode());
                return false;
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.error("Telegram dispatch interrupted: {}", ex.getMessage());
            return false;
        } catch (Exception ex) {
            log.error("Telegram dispatch failed: {}", ex.getMessage());
            return false;
        }
    }

    @Override
    public String channelName() { return "TELEGRAM"; }

    private String resolveValue(Properties cfg, String propKey, String envKey) {
        String val = cfg.getProperty(propKey);
        if (val != null && !val.isBlank()) return val;
        return AppConfig.resolve(envKey);
    }

    private Properties loadConfig() {
        Properties p = new Properties();
        Path fsPath = Path.of("telegram.properties");
        try {
            if (Files.exists(fsPath)) {
                try (InputStream in = Files.newInputStream(fsPath)) { p.load(in); }
                return p;
            }
        } catch (Exception ex) {
            log.debug("telegram.properties CWD load failed: {}", ex.getMessage());
        }
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("telegram.properties")) {
            if (in != null) p.load(in);
        } catch (Exception ex) {
            log.debug("telegram.properties not found in classpath");
        }
        return p;
    }
}
