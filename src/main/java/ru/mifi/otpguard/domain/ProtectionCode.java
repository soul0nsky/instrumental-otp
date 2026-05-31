package ru.mifi.otpguard.domain;

import java.time.Instant;

public class ProtectionCode {
    private Long id;
    private Long accountId;
    private String operationRef;
    private String secretCode;
    private CodeState codeState;
    private DeliveryType deliveryType;
    private Instant issuedAt;
    private Instant modifiedAt;
    private Instant validUntil;

    public ProtectionCode() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getAccountId() { return accountId; }
    public void setAccountId(Long accountId) { this.accountId = accountId; }

    public String getOperationRef() { return operationRef; }
    public void setOperationRef(String operationRef) { this.operationRef = operationRef; }

    public String getSecretCode() { return secretCode; }
    public void setSecretCode(String secretCode) { this.secretCode = secretCode; }

    public CodeState getCodeState() { return codeState; }
    public void setCodeState(CodeState codeState) { this.codeState = codeState; }

    public DeliveryType getDeliveryType() { return deliveryType; }
    public void setDeliveryType(DeliveryType deliveryType) { this.deliveryType = deliveryType; }

    public Instant getIssuedAt() { return issuedAt; }
    public void setIssuedAt(Instant issuedAt) { this.issuedAt = issuedAt; }

    public Instant getModifiedAt() { return modifiedAt; }
    public void setModifiedAt(Instant modifiedAt) { this.modifiedAt = modifiedAt; }

    public Instant getValidUntil() { return validUntil; }
    public void setValidUntil(Instant validUntil) { this.validUntil = validUntil; }

    public boolean isActive() { return CodeState.ACTIVE == codeState; }
    public boolean isExpired() { return CodeState.EXPIRED == codeState; }
    public boolean isUsed() { return CodeState.USED == codeState; }

    @Override
    public String toString() {
        return "ProtectionCode{id=" + id + ", operationRef='" + operationRef
                + "', state=" + codeState + ", validUntil=" + validUntil + "}";
    }
}
