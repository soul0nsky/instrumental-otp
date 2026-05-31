package ru.mifi.otpguard.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeliveryTypeTest {

    @Test
    void fromString_parsesEmail_caseInsensitive() {
        assertEquals(DeliveryType.EMAIL, DeliveryType.fromString("EMAIL"));
        assertEquals(DeliveryType.EMAIL, DeliveryType.fromString("email"));
        assertEquals(DeliveryType.EMAIL, DeliveryType.fromString("Email"));
    }

    @Test
    void fromString_parsesSms() {
        assertEquals(DeliveryType.SMS, DeliveryType.fromString("SMS"));
        assertEquals(DeliveryType.SMS, DeliveryType.fromString("sms"));
    }

    @Test
    void fromString_parsesTelegram() {
        assertEquals(DeliveryType.TELEGRAM, DeliveryType.fromString("TELEGRAM"));
        assertEquals(DeliveryType.TELEGRAM, DeliveryType.fromString("telegram"));
    }

    @Test
    void fromString_parsesFile() {
        assertEquals(DeliveryType.FILE, DeliveryType.fromString("FILE"));
        assertEquals(DeliveryType.FILE, DeliveryType.fromString("file"));
    }

    @Test
    void fromString_returnsFile_forNull() {
        assertEquals(DeliveryType.FILE, DeliveryType.fromString(null));
    }

    @Test
    void fromString_throws_forUnknownChannel() {
        assertThrows(IllegalArgumentException.class,
            () -> DeliveryType.fromString("UNKNOWN"));
        assertThrows(IllegalArgumentException.class,
            () -> DeliveryType.fromString("PIGEON"));
    }
}
