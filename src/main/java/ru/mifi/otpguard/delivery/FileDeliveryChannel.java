package ru.mifi.otpguard.delivery;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

public class FileDeliveryChannel implements DeliveryChannel {

    private static final Logger log = LoggerFactory.getLogger(FileDeliveryChannel.class);

    private final Path outputFile;

    public FileDeliveryChannel() {
        this.outputFile = Path.of("guard_otp_codes.txt");
    }

    FileDeliveryChannel(Path outputFile) {
        this.outputFile = outputFile;
    }

    @Override
    public synchronized boolean dispatch(String destination, String code) {
        String line = Instant.now() + " | account='" + destination + "' | code=" + code + System.lineSeparator();
        try {
            Files.writeString(outputFile, line, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            log.info("Code written to {} for account={}", outputFile, destination);
            return true;
        } catch (IOException ex) {
            log.error("File delivery failed: {}", ex.getMessage());
            return false;
        }
    }

    @Override
    public String channelName() { return "FILE"; }
}
