package ru.mifi.otpguard.domain;

import java.time.Instant;

public class ServiceSettings {
    private short id;
    private int digitCount;
    private int validSeconds;
    private Instant modifiedAt;

    public ServiceSettings() {}

    public ServiceSettings(int digitCount, int validSeconds) {
        this.id = 1;
        this.digitCount = digitCount;
        this.validSeconds = validSeconds;
    }

    public short getId() { return id; }
    public void setId(short id) { this.id = id; }

    public int getDigitCount() { return digitCount; }
    public void setDigitCount(int digitCount) { this.digitCount = digitCount; }

    public int getValidSeconds() { return validSeconds; }
    public void setValidSeconds(int validSeconds) { this.validSeconds = validSeconds; }

    public Instant getModifiedAt() { return modifiedAt; }
    public void setModifiedAt(Instant modifiedAt) { this.modifiedAt = modifiedAt; }

    @Override
    public String toString() {
        return "ServiceSettings{digitCount=" + digitCount + ", validSeconds=" + validSeconds + "}";
    }
}
