package ru.mifi.otpguard.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ProtectionCodeTest {

    @Test
    void isActive_returnsTrue_whenStateActive() {
        ProtectionCode code = buildCode(CodeState.ACTIVE);
        assertTrue(code.isActive());
        assertFalse(code.isExpired());
        assertFalse(code.isUsed());
    }

    @Test
    void isExpired_returnsTrue_whenStateExpired() {
        ProtectionCode code = buildCode(CodeState.EXPIRED);
        assertTrue(code.isExpired());
        assertFalse(code.isActive());
        assertFalse(code.isUsed());
    }

    @Test
    void isUsed_returnsTrue_whenStateUsed() {
        ProtectionCode code = buildCode(CodeState.USED);
        assertTrue(code.isUsed());
        assertFalse(code.isActive());
        assertFalse(code.isExpired());
    }

    @Test
    void toString_containsOperationRefAndState() {
        ProtectionCode code = buildCode(CodeState.ACTIVE);
        code.setOperationRef("my-op");
        String str = code.toString();
        assertTrue(str.contains("my-op"));
        assertTrue(str.contains("ACTIVE"));
    }

    @Test
    void validUntilField_storesInstantCorrectly() {
        Instant future = Instant.now().plusSeconds(300);
        ProtectionCode code = new ProtectionCode();
        code.setValidUntil(future);
        assertEquals(future, code.getValidUntil());
    }

    private ProtectionCode buildCode(CodeState state) {
        ProtectionCode code = new ProtectionCode();
        code.setAccountId(1L);
        code.setOperationRef("op-1");
        code.setSecretCode("123456");
        code.setCodeState(state);
        code.setDeliveryType(DeliveryType.FILE);
        code.setValidUntil(Instant.now().plusSeconds(300));
        return code;
    }
}
