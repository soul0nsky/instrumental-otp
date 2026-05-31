package ru.mifi.otpguard.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mifi.otpguard.delivery.DeliveryDispatcher;
import ru.mifi.otpguard.domain.CodeState;
import ru.mifi.otpguard.domain.DeliveryType;
import ru.mifi.otpguard.domain.ProtectionCode;
import ru.mifi.otpguard.domain.ServiceSettings;
import ru.mifi.otpguard.repository.ProtectionCodeRepository;
import ru.mifi.otpguard.repository.SettingsRepository;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ProtectionService {

    private static final Logger log = LoggerFactory.getLogger(ProtectionService.class);

    private static final int MIN_DIGITS   = 4;
    private static final int MAX_DIGITS   = 10;
    private static final int MIN_LIFETIME = 30;
    private static final int MAX_LIFETIME = 3600;

    private final ProtectionCodeRepository codeRepo;
    private final SettingsRepository settingsRepo;
    private final DeliveryDispatcher dispatcher;
    private final SecureRandom secureRandom;

    private ScheduledExecutorService expiryWatcher;

    public ProtectionService() {
        this.codeRepo      = new ProtectionCodeRepository();
        this.settingsRepo  = new SettingsRepository();
        this.dispatcher    = new DeliveryDispatcher();
        this.secureRandom  = new SecureRandom();
    }

    ProtectionService(ProtectionCodeRepository codeRepo, SettingsRepository settingsRepo,
                      DeliveryDispatcher dispatcher) {
        this.codeRepo     = codeRepo;
        this.settingsRepo = settingsRepo;
        this.dispatcher   = dispatcher;
        this.secureRandom = new SecureRandom();
    }

    public void startExpiryWatcher(long intervalSeconds) {
        expiryWatcher = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "expiry-watcher");
            t.setDaemon(true);
            return t;
        });
        expiryWatcher.scheduleAtFixedRate(() -> {
            try {
                int count = codeRepo.expireOutdatedCodes();
                if (count > 0) log.info("Expiry sweep: {} codes marked EXPIRED", count);
            } catch (SQLException ex) {
                log.error("Expiry sweep failed: {}", ex.getMessage());
            }
        }, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
        log.info("Expiry watcher started, interval={}s", intervalSeconds);
    }

    public void stopExpiryWatcher() {
        if (expiryWatcher != null) {
            expiryWatcher.shutdown();
            log.info("Expiry watcher stopped");
        }
    }

    public ProtectionCode issueCode(Long accountId, String operationRef, DeliveryType deliveryType,
                                    String destination) throws SQLException {
        validate(accountId, operationRef);

        Optional<ProtectionCode> existing = codeRepo.findActiveByAccountAndOperation(accountId, operationRef);
        if (existing.isPresent()) {
            throw new IllegalStateException(
                "Active code already exists for operation '" + operationRef + "'"
            );
        }

        ServiceSettings settings = settingsRepo.fetch();
        String generatedCode = buildNumericCode(settings.getDigitCount());
        Instant expiresAt = Instant.now().plusSeconds(settings.getValidSeconds());

        ProtectionCode code = new ProtectionCode();
        code.setAccountId(accountId);
        code.setOperationRef(operationRef);
        code.setSecretCode(generatedCode);
        code.setCodeState(CodeState.ACTIVE);
        code.setDeliveryType(deliveryType);
        code.setValidUntil(expiresAt);

        boolean sent = dispatcher.dispatch(deliveryType.name(), destination, generatedCode);
        if (!sent) {
            log.error("Delivery failed via {} to {} for account={}", deliveryType, destination, accountId);
            throw new RuntimeException("Code delivery via " + deliveryType + " failed");
        }

        ProtectionCode saved = codeRepo.persist(code);

        log.info("Protection code issued: account={}, operation={}, channel={}, expiresAt={}",
                accountId, operationRef, deliveryType, expiresAt);
        return saved;
    }

    public boolean verifyAndConsume(Long accountId, String operationRef, String code) throws SQLException {
        if (accountId == null || operationRef == null || code == null) {
            log.warn("Validation attempt with null parameters");
            return false;
        }

        boolean consumed = codeRepo.consumeCode(accountId, operationRef, code);

        if (consumed) {
            log.info("Code verified and consumed: account={}, operation={}", accountId, operationRef);
        } else {
            log.warn("Code verification failed: account={}, operation={}", accountId, operationRef);
        }

        return consumed;
    }

    public ServiceSettings fetchSettings() throws SQLException {
        return settingsRepo.fetch();
    }

    public void updateSettings(int digitCount, int validSeconds) throws SQLException {
        if (digitCount < MIN_DIGITS || digitCount > MAX_DIGITS) {
            throw new IllegalArgumentException(
                "digitCount must be between " + MIN_DIGITS + " and " + MAX_DIGITS
            );
        }
        if (validSeconds < MIN_LIFETIME || validSeconds > MAX_LIFETIME) {
            throw new IllegalArgumentException(
                "validSeconds must be between " + MIN_LIFETIME + " and " + MAX_LIFETIME
            );
        }

        boolean updated = settingsRepo.applyChanges(digitCount, validSeconds);
        if (!updated) {
            throw new SQLException("Failed to update service settings");
        }
        log.info("Settings updated: digitCount={}, validSeconds={}", digitCount, validSeconds);
    }

    private String buildNumericCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(secureRandom.nextInt(10));
        }
        return sb.toString();
    }

    private void validate(Long accountId, String operationRef) {
        if (accountId == null || accountId <= 0) {
            throw new IllegalArgumentException("Invalid account ID");
        }
        if (operationRef == null || operationRef.isBlank()) {
            throw new IllegalArgumentException("Operation reference must not be blank");
        }
        if (operationRef.length() > 100) {
            throw new IllegalArgumentException("Operation reference too long (max 100 chars)");
        }
    }
}
