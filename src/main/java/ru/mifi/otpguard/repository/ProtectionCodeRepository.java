package ru.mifi.otpguard.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mifi.otpguard.domain.CodeState;
import ru.mifi.otpguard.domain.DeliveryType;
import ru.mifi.otpguard.domain.ProtectionCode;
import ru.mifi.otpguard.infrastructure.DataSourceManager;

import java.sql.*;
import java.time.Instant;
import java.util.Optional;

public class ProtectionCodeRepository {

    private static final Logger log = LoggerFactory.getLogger(ProtectionCodeRepository.class);

    public ProtectionCode persist(ProtectionCode code) throws SQLException {
        String sql = "INSERT INTO protection_codes "
                   + "(account_id, operation_ref, secret_code, code_state, delivery_type, issued_at, modified_at, valid_until) "
                   + "VALUES (?, ?, ?, ?, ?, NOW(), NOW(), ?) RETURNING id, issued_at, modified_at";

        try (Connection conn = DataSourceManager.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, code.getAccountId());
            ps.setString(2, code.getOperationRef());
            ps.setString(3, code.getSecretCode());
            ps.setString(4, code.getCodeState().name());
            ps.setString(5, code.getDeliveryType().name());
            ps.setTimestamp(6, Timestamp.from(code.getValidUntil()));

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    code.setId(rs.getLong("id"));
                    code.setIssuedAt(rs.getTimestamp("issued_at").toInstant());
                    code.setModifiedAt(rs.getTimestamp("modified_at").toInstant());
                }
            }
        }
        log.debug("ProtectionCode persisted: id={}, operationRef={}", code.getId(), code.getOperationRef());
        return code;
    }

    public Optional<ProtectionCode> findActiveByAccountAndOperation(Long accountId, String operationRef)
            throws SQLException {
        String sql = "SELECT id, account_id, operation_ref, secret_code, code_state, delivery_type, "
                   + "issued_at, modified_at, valid_until "
                   + "FROM protection_codes "
                   + "WHERE account_id = ? AND operation_ref = ? AND code_state = 'ACTIVE' "
                   + "ORDER BY issued_at DESC LIMIT 1";

        try (Connection conn = DataSourceManager.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, accountId);
            ps.setString(2, operationRef);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapRow(rs));
            }
        }
        return Optional.empty();
    }

    public boolean consumeCode(Long accountId, String operationRef, String secretCode) throws SQLException {
        String sql = "UPDATE protection_codes "
                   + "SET code_state = 'USED', modified_at = NOW() "
                   + "WHERE account_id = ? "
                   + "AND operation_ref = ? "
                   + "AND secret_code = ? "
                   + "AND code_state = 'ACTIVE' "
                   + "AND valid_until > NOW() "
                   + "RETURNING id";

        try (Connection conn = DataSourceManager.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, accountId);
            ps.setString(2, operationRef);
            ps.setString(3, secretCode);

            try (ResultSet rs = ps.executeQuery()) {
                boolean consumed = rs.next();
                if (consumed) {
                    log.info("Code consumed: id={}, account={}, operation={}", rs.getLong("id"), accountId, operationRef);
                }
                return consumed;
            }
        }
    }

    public int expireOutdatedCodes() throws SQLException {
        String sql = "UPDATE protection_codes SET code_state = 'EXPIRED', modified_at = NOW() "
                   + "WHERE code_state = 'ACTIVE' AND valid_until <= NOW()";

        try (Connection conn = DataSourceManager.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            int count = ps.executeUpdate();
            if (count > 0) {
                log.info("Expired {} outdated protection codes", count);
            }
            return count;
        }
    }

    private ProtectionCode mapRow(ResultSet rs) throws SQLException {
        ProtectionCode c = new ProtectionCode();
        c.setId(rs.getLong("id"));
        c.setAccountId(rs.getLong("account_id"));
        c.setOperationRef(rs.getString("operation_ref"));
        c.setSecretCode(rs.getString("secret_code"));
        c.setCodeState(CodeState.valueOf(rs.getString("code_state")));
        c.setDeliveryType(DeliveryType.valueOf(rs.getString("delivery_type")));
        Timestamp issued = rs.getTimestamp("issued_at");
        if (issued != null) c.setIssuedAt(issued.toInstant());
        Timestamp mod = rs.getTimestamp("modified_at");
        if (mod != null) c.setModifiedAt(mod.toInstant());
        Timestamp valid = rs.getTimestamp("valid_until");
        if (valid != null) c.setValidUntil(valid.toInstant());
        return c;
    }
}
