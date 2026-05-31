package ru.mifi.otpguard.core;

import at.favre.lib.crypto.bcrypt.BCrypt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mifi.otpguard.domain.Account;
import ru.mifi.otpguard.domain.AccountRole;
import ru.mifi.otpguard.repository.AccountRepository;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private static final BCrypt.Hasher HASHER    = BCrypt.withDefaults();
    private static final BCrypt.Verifyer VERIFIER = BCrypt.verifyer();

    private final AccountRepository accountRepo;

    public AccountService() {
        this.accountRepo = new AccountRepository();
    }

    AccountService(AccountRepository accountRepo) {
        this.accountRepo = accountRepo;
    }

    public Account registerAccount(String login, String password, AccountRole role) throws SQLException {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Login must not be blank");
        }
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }

        if (accountRepo.locateByLogin(login).isPresent()) {
            throw new IllegalArgumentException("Account with login '" + login + "' already exists");
        }

        if (role == AccountRole.ADMIN && accountRepo.adminExists()) {
            throw new IllegalStateException("Administrator already exists – only one is allowed");
        }

        String digest = HASHER.hashToString(12, password.toCharArray());
        Account account = new Account(login, digest, role);
        Account saved = accountRepo.persist(account);

        log.info("Account registered: login={}, role={}", saved.getLogin(), saved.getAccountRole());
        return saved;
    }

    public Account authenticate(String login, String password) throws SQLException {
        Optional<Account> opt = accountRepo.locateByLogin(login);
        if (opt.isEmpty()) {
            log.warn("Authentication attempt with unknown login: {}", login);
            throw new IllegalArgumentException("Invalid credentials");
        }

        Account account = opt.get();
        BCrypt.Result check = VERIFIER.verify(password.toCharArray(), account.getPasswordDigest());
        if (!check.verified) {
            log.warn("Authentication failed for login: {}", login);
            throw new IllegalArgumentException("Invalid credentials");
        }

        log.info("Account authenticated: login={}", login);
        return account;
    }

    public Optional<Account> findById(Long id) throws SQLException {
        return accountRepo.locateById(id);
    }

    public Optional<Account> findByLogin(String login) throws SQLException {
        return accountRepo.locateByLogin(login);
    }

    public List<Account> listRegularUsers() throws SQLException {
        return accountRepo.findAllRegularUsers();
    }

    public boolean removeAccount(Long id) throws SQLException {
        boolean removed = accountRepo.removeById(id);
        if (removed) log.info("Account removed: id={}", id);
        return removed;
    }

    public boolean adminExists() throws SQLException {
        return accountRepo.adminExists();
    }
}
