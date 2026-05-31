package ru.mifi.otpguard.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mifi.otpguard.domain.Account;
import ru.mifi.otpguard.domain.AccountRole;
import ru.mifi.otpguard.infrastructure.DataSourceManager;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AccountRepository {

    private static final Logger log = LoggerFactory.getLogger(AccountRepository.class);

    public Account persist(Account account) throws SQLException {
        String sql = "INSERT INTO accounts (login, password_digest, account_role, email, phone, telegram_chat_id) "
                   + "VALUES (?, ?, ?, ?, ?, ?) RETURNING id, registered_at, modified_at";

        try (Connection conn = DataSourceManager.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, account.getLogin());
            ps.setString(2, account.getPasswordDigest());
            ps.setString(3, account.getAccountRole().name());
            ps.setString(4, account.getEmail());
            ps.setString(5, account.getPhone());
            ps.setString(6, account.getTelegramChatId());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    account.setId(rs.getLong("id"));
                    account.setRegisteredAt(rs.getTimestamp("registered_at").toInstant());
                    account.setModifiedAt(rs.getTimestamp("modified_at").toInstant());
                }
            }
        }
        log.debug("Account persisted: login={}", account.getLogin());
        return account;
    }

    public Optional<Account> locateByLogin(String login) throws SQLException {
        String sql = "SELECT id, login, password_digest, account_role, email, phone, "
                   + "telegram_chat_id, registered_at, modified_at "
                   + "FROM accounts WHERE login = ?";

        try (Connection conn = DataSourceManager.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, login);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapRow(rs));
            }
        }
        return Optional.empty();
    }

    public Optional<Account> locateById(Long id) throws SQLException {
        String sql = "SELECT id, login, password_digest, account_role, email, phone, "
                   + "telegram_chat_id, registered_at, modified_at "
                   + "FROM accounts WHERE id = ?";

        try (Connection conn = DataSourceManager.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapRow(rs));
            }
        }
        return Optional.empty();
    }

    public boolean adminExists() throws SQLException {
        String sql = "SELECT 1 FROM accounts WHERE account_role = 'ADMIN' LIMIT 1";
        try (Connection conn = DataSourceManager.openConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            return rs.next();
        }
    }

    public List<Account> findAllRegularUsers() throws SQLException {
        List<Account> result = new ArrayList<>();
        String sql = "SELECT id, login, password_digest, account_role, email, phone, "
                   + "telegram_chat_id, registered_at, modified_at "
                   + "FROM accounts WHERE account_role = 'USER' ORDER BY id";

        try (Connection conn = DataSourceManager.openConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) result.add(mapRow(rs));
        }
        return result;
    }

    public boolean removeById(Long id) throws SQLException {
        String sql = "DELETE FROM accounts WHERE id = ?";
        try (Connection conn = DataSourceManager.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            int affected = ps.executeUpdate();
            log.debug("Removed account id={}, affected={}", id, affected);
            return affected > 0;
        }
    }

    private Account mapRow(ResultSet rs) throws SQLException {
        Account a = new Account();
        a.setId(rs.getLong("id"));
        a.setLogin(rs.getString("login"));
        a.setPasswordDigest(rs.getString("password_digest"));
        a.setAccountRole(AccountRole.valueOf(rs.getString("account_role")));
        a.setEmail(rs.getString("email"));
        a.setPhone(rs.getString("phone"));
        a.setTelegramChatId(rs.getString("telegram_chat_id"));
        Timestamp reg = rs.getTimestamp("registered_at");
        if (reg != null) a.setRegisteredAt(reg.toInstant());
        Timestamp mod = rs.getTimestamp("modified_at");
        if (mod != null) a.setModifiedAt(mod.toInstant());
        return a;
    }
}
