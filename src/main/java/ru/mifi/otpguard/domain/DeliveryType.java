package ru.mifi.otpguard.domain;

public enum DeliveryType {
    EMAIL,
    SMS,
    TELEGRAM,
    FILE;

    public static DeliveryType fromString(String value) {
        if (value == null) return FILE;
        return switch (value.toUpperCase()) {
            case "EMAIL" -> EMAIL;
            case "SMS" -> SMS;
            case "TELEGRAM" -> TELEGRAM;
            case "FILE" -> FILE;
            default -> throw new IllegalArgumentException("Unknown delivery channel: " + value);
        };
    }
}
