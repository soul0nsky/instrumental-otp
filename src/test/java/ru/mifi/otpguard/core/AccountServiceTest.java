package ru.mifi.otpguard.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.mifi.otpguard.domain.Account;
import ru.mifi.otpguard.domain.AccountRole;
import ru.mifi.otpguard.repository.AccountRepository;

import java.sql.SQLException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepo;

    private AccountService service;

    @BeforeEach
    void setUp() {
        service = new AccountService(accountRepo);
    }

    @Test
    void registerAccount_success_persistsAccount() throws SQLException {
        Account saved = new Account("alice", "hashed", AccountRole.USER);
        saved.setId(1L);
        when(accountRepo.locateByLogin("alice")).thenReturn(Optional.empty());
        when(accountRepo.persist(any())).thenReturn(saved);

        Account result = service.registerAccount("alice", "password1", AccountRole.USER);

        assertEquals("alice", result.getLogin());
        verify(accountRepo).persist(any(Account.class));
    }

    @Test
    void registerAccount_throwsIfLoginTaken() throws SQLException {
        Account existing = new Account("alice", "x", AccountRole.USER);
        when(accountRepo.locateByLogin("alice")).thenReturn(Optional.of(existing));

        assertThrows(IllegalArgumentException.class,
            () -> service.registerAccount("alice", "password1", AccountRole.USER));
        verify(accountRepo, never()).persist(any());
    }

    @Test
    void registerAccount_throwsIfSecondAdminRequested() throws SQLException {
        when(accountRepo.locateByLogin("admin2")).thenReturn(Optional.empty());
        when(accountRepo.adminExists()).thenReturn(true);

        assertThrows(IllegalStateException.class,
            () -> service.registerAccount("admin2", "password1", AccountRole.ADMIN));
        verify(accountRepo, never()).persist(any());
    }

    @Test
    void registerAccount_throwsForBlankLogin() {
        assertThrows(IllegalArgumentException.class,
            () -> service.registerAccount("", "password1", AccountRole.USER));
    }

    @Test
    void registerAccount_throwsForShortPassword() {
        assertThrows(IllegalArgumentException.class,
            () -> service.registerAccount("alice", "123", AccountRole.USER));
    }

    @Test
    void authenticate_throwsForUnknownLogin() throws SQLException {
        when(accountRepo.locateByLogin("unknown")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
            () -> service.authenticate("unknown", "password"));
    }

    @Test
    void adminExists_delegatesToRepo() throws SQLException {
        when(accountRepo.adminExists()).thenReturn(true);
        assertTrue(service.adminExists());

        when(accountRepo.adminExists()).thenReturn(false);
        assertFalse(service.adminExists());
    }
}
