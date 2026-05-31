package ru.mifi.otpguard.delivery;

import org.jsmpp.bean.*;
import org.jsmpp.session.BindParameter;
import org.jsmpp.session.SMPPSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class SmsDeliveryChannel implements DeliveryChannel {

    private static final Logger log = LoggerFactory.getLogger(SmsDeliveryChannel.class);

    private final String host;
    private final int port;
    private final String systemId;
    private final String systemPassword;
    private final String systemType;
    private final String sourceAddr;
    private final boolean configured;

    public SmsDeliveryChannel() {
        Properties cfg = loadConfig();
        String h = cfg.getProperty("smpp.host", "");
        this.configured  = !h.isBlank();
        this.host        = h.isBlank() ? "localhost" : h;
        this.port        = parsePort(cfg.getProperty("smpp.port", "2775"));
        this.systemId    = cfg.getProperty("smpp.system_id", "smppclient1");
        this.systemPassword = cfg.getProperty("smpp.password", "password");
        this.systemType  = cfg.getProperty("smpp.system_type", "OTP");
        this.sourceAddr  = cfg.getProperty("smpp.source_addr", "OTPGuard");

        if (configured) log.info("SmsDeliveryChannel configured: {}:{}", host, port);
        else log.warn("SmsDeliveryChannel: sms.properties not found – emulation mode");
    }

    @Override
    public boolean dispatch(String destination, String code) {
        if (!configured || !isReachable()) {
            log.info("[SMS EMULATION] To={} Code={}", destination, code);
            return true;
        }

        SMPPSession session = new SMPPSession();
        try {
            BindParameter bind = new BindParameter(
                BindType.BIND_TX, systemId, systemPassword, systemType,
                TypeOfNumber.UNKNOWN, NumberingPlanIndicator.UNKNOWN, sourceAddr
            );
            session.connectAndBind(host, port, bind);

            session.submitShortMessage(
                systemType,
                TypeOfNumber.UNKNOWN, NumberingPlanIndicator.UNKNOWN, sourceAddr,
                TypeOfNumber.UNKNOWN, NumberingPlanIndicator.UNKNOWN, destination,
                new ESMClass(), (byte) 0, (byte) 1, null, null,
                new RegisteredDelivery(SMSCDeliveryReceipt.DEFAULT),
                (byte) 0,
                new GeneralDataCoding(Alphabet.ALPHA_DEFAULT),
                (byte) 0,
                ("Your verification code: " + code).getBytes(StandardCharsets.UTF_8)
            );

            log.info("SMS sent to {}", destination);
            return true;
        } catch (Exception ex) {
            log.error("SMS delivery failed to {}: {}", destination, ex.getMessage());
            return false;
        } finally {
            session.unbindAndClose();
        }
    }

    @Override
    public String channelName() { return "SMS"; }

    private boolean isReachable() {
        try (var socket = new java.net.Socket()) {
            socket.connect(new java.net.InetSocketAddress(host, port), 1000);
            return true;
        } catch (Exception ex) {
            log.debug("SMPP server unreachable at {}:{}", host, port);
            return false;
        }
    }

    private Properties loadConfig() {
        Properties p = new Properties();
        Path fsPath = Path.of("sms.properties");
        try {
            if (Files.exists(fsPath)) {
                try (InputStream in = Files.newInputStream(fsPath)) { p.load(in); }
                return p;
            }
        } catch (Exception ex) {
            log.debug("sms.properties CWD load failed: {}", ex.getMessage());
        }
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("sms.properties")) {
            if (in != null) p.load(in);
        } catch (Exception ex) {
            log.debug("sms.properties not found in classpath");
        }
        return p;
    }

    private int parsePort(String s) {
        try { return Integer.parseInt(s.trim()); }
        catch (Exception ex) { return 2775; }
    }
}
