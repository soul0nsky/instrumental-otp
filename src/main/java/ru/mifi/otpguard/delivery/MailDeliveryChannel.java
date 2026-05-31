package ru.mifi.otpguard.delivery;

import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class MailDeliveryChannel implements DeliveryChannel {

    private static final Logger log = LoggerFactory.getLogger(MailDeliveryChannel.class);

    private final String username;
    private final String password;
    private final String fromAddress;
    private final Session mailSession;
    private final boolean configured;

    public MailDeliveryChannel() {
        Properties cfg = loadConfig();
        String u = cfg.getProperty("email.username", "");
        String p = cfg.getProperty("email.password", "");
        String f = cfg.getProperty("email.from", "");

        this.configured = !u.isBlank() && !p.isBlank();
        this.username    = u;
        this.password    = p;
        this.fromAddress = f.isBlank() ? u : f;

        if (configured) {
            this.mailSession = Session.getInstance(cfg, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(username, password);
                }
            });
            log.info("MailDeliveryChannel configured for: {}", username);
        } else {
            this.mailSession = null;
            log.warn("MailDeliveryChannel: email.properties not fully set – emulation mode");
        }
    }

    @Override
    public boolean dispatch(String destination, String code) {
        if (!configured) {
            log.info("[EMAIL EMULATION] To={} Code={}", destination, code);
            return true;
        }
        try {
            Message msg = new MimeMessage(mailSession);
            msg.setFrom(new InternetAddress(fromAddress));
            msg.setRecipient(Message.RecipientType.TO, new InternetAddress(destination));
            msg.setSubject("Your OTP Guard Code");
            msg.setText("Your verification code: " + code + "\nDo not share it with anyone.");
            Transport.send(msg);
            log.info("Email sent to {}", destination);
            return true;
        } catch (MessagingException ex) {
            log.error("Email delivery failed to {}: {}", destination, ex.getMessage());
            return false;
        }
    }

    @Override
    public String channelName() { return "EMAIL"; }

    private Properties loadConfig() {
        Properties p = new Properties();
        Path fsPath = Path.of("email.properties");
        try {
            if (Files.exists(fsPath)) {
                try (InputStream in = Files.newInputStream(fsPath)) { p.load(in); }
                return p;
            }
        } catch (Exception ex) {
            log.debug("email.properties CWD load failed: {}", ex.getMessage());
        }
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("email.properties")) {
            if (in != null) p.load(in);
        } catch (Exception ex) {
            log.debug("email.properties not found in classpath");
        }
        return p;
    }
}
