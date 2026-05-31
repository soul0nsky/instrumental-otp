package ru.mifi.otpguard.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.mifi.otpguard.delivery.DeliveryDispatcher;
import ru.mifi.otpguard.domain.CodeState;
import ru.mifi.otpguard.domain.DeliveryType;
import ru.mifi.otpguard.domain.ProtectionCode;
import ru.mifi.otpguard.domain.ServiceSettings;
import ru.mifi.otpguard.repository.ProtectionCodeRepository;
import ru.mifi.otpguard.repository.SettingsRepository;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProtectionServiceTest {

    @Mock private ProtectionCodeRepository codeRepo;
    @Mock private SettingsRepository settingsRepo;
    @Mock private DeliveryDispatcher dispatcher;

    private ProtectionService service;

    @BeforeEach
    void setUp() {
        service = new ProtectionService(codeRepo, settingsRepo, dispatcher);
    }

    @Test
    void issueCode_throwsForNullAccountId() {
        assertThrows(IllegalArgumentException.class,
            () -> service.issueCode(null, "op-1", DeliveryType.FILE, "dest"));
    }

    @Test
    void issueCode_throwsForBlankOperationRef() {
        assertThrows(IllegalArgumentException.class,
            () -> service.issueCode(1L, "  ", DeliveryType.FILE, "dest"));
    }

    @Test
    void issueCode_throwsIfActiveCodeAlreadyExists() throws SQLException {
        ProtectionCode existing = new ProtectionCode();
        existing.setCodeState(CodeState.ACTIVE);
        when(codeRepo.findActiveByAccountAndOperation(1L, "op-1"))
            .thenReturn(Optional.of(existing));

        assertThrows(IllegalStateException.class,
            () -> service.issueCode(1L, "op-1", DeliveryType.FILE, "dest"));
    }

    @Test
    void issueCode_success_persistsAndDispatches() throws Exception {
        ServiceSettings settings = new ServiceSettings(6, 300);
        when(codeRepo.findActiveByAccountAndOperation(1L, "op-1")).thenReturn(Optional.empty());
        when(settingsRepo.fetch()).thenReturn(settings);

        ProtectionCode saved = new ProtectionCode();
        saved.setId(1L);
        saved.setOperationRef("op-1");
        saved.setDeliveryType(DeliveryType.FILE);
        saved.setCodeState(CodeState.ACTIVE);
        saved.setValidUntil(Instant.now().plusSeconds(300));
        when(codeRepo.persist(any())).thenReturn(saved);
        when(dispatcher.dispatch(anyString(), anyString(), anyString())).thenReturn(true);

        ProtectionCode result = service.issueCode(1L, "op-1", DeliveryType.FILE, "dest");

        assertNotNull(result);
        verify(codeRepo).persist(any());
        verify(dispatcher).dispatch(eq("FILE"), eq("dest"), anyString());
    }

    @Test
    void updateSettings_throwsForDigitCountTooSmall() {
        assertThrows(IllegalArgumentException.class,
            () -> service.updateSettings(3, 300));
    }

    @Test
    void updateSettings_throwsForDigitCountTooLarge() {
        assertThrows(IllegalArgumentException.class,
            () -> service.updateSettings(11, 300));
    }

    @Test
    void updateSettings_throwsForTtlTooSmall() {
        assertThrows(IllegalArgumentException.class,
            () -> service.updateSettings(6, 29));
    }

    @Test
    void updateSettings_throwsForTtlTooLarge() {
        assertThrows(IllegalArgumentException.class,
            () -> service.updateSettings(6, 3601));
    }

    @Test
    void verifyAndConsume_returnsFalse_forNullParams() throws SQLException {
        assertFalse(service.verifyAndConsume(null, "op", "123"));
        assertFalse(service.verifyAndConsume(1L, null, "123"));
        assertFalse(service.verifyAndConsume(1L, "op", null));
    }
}
