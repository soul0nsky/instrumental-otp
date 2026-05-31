package ru.mifi.otpguard.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mifi.otpguard.domain.ServiceSettings;
import ru.mifi.otpguard.infrastructure.DataSourceManager;

import java.sql.*;

public class SettingsRepository {

    private static final Logger log = LoggerFactory.getLogger(SettingsRepository.class);
    private static final int SINGLETON_ID = 1;

    public ServiceSettings fetch() throws SQLException {
        String sql = "SELECT id, digit_count, valid_seconds, modified_at FROM service_config WHERE id = ?";

        try (Connection conn = DataSourceManager.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, SINGLETON_ID);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    ServiceSettings s = new ServiceSettings();
                    s.setId(rs.getShort("id"));
                    s.setDigitCount(rs.getInt("digit_count"));
                    s.setValidSeconds(rs.getInt("valid_seconds"));
                    Timestamp ts = rs.getTimestamp("modified_at");
                    if (ts != null) s.setModifiedAt(ts.toInstant());
                    return s;
                }
            }
        }
        log.warn("service_config row not found – returning defaults");
        return new ServiceSettings(6, 300);
    }

    public boolean applyChanges(int digitCount, int validSeconds) throws SQLException {
        String sql = "UPDATE service_config SET digit_count = ?, valid_seconds = ?, modified_at = NOW() WHERE id = ?";

        try (Connection conn = DataSourceManager.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, digitCount);
            ps.setInt(2, validSeconds);
            ps.setInt(3, SINGLETON_ID);
            int affected = ps.executeUpdate();
            log.info("Settings updated: digitCount={}, validSeconds={}", digitCount, validSeconds);
            return affected > 0;
        }
    }
}
