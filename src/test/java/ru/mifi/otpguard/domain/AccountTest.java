package ru.mifi.otpguard.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AccountTest {

    @Test
    void isAdmin_returnsTrue_forAdminRole() {
        Account account = new Account("admin", "hash", AccountRole.ADMIN);
        assertTrue(account.isAdmin());
    }

    @Test
    void isAdmin_returnsFalse_forUserRole() {
        Account account = new Account("user", "hash", AccountRole.USER);
        assertFalse(account.isAdmin());
    }

    @Test
    void constructor_populatesFields() {
        Account account = new Account("alice", "digest123", AccountRole.USER);
        assertEquals("alice", account.getLogin());
        assertEquals("digest123", account.getPasswordDigest());
        assertEquals(AccountRole.USER, account.getAccountRole());
    }

    @Test
    void toString_containsLoginAndRole() {
        Account account = new Account("bob", "x", AccountRole.ADMIN);
        account.setId(42L);
        String str = account.toString();
        assertTrue(str.contains("bob"), "toString must contain login");
        assertTrue(str.contains("ADMIN"), "toString must contain role");
    }

    @Test
    void settersAndGetters_workCorrectly() {
        Account account = new Account();
        account.setId(7L);
        account.setLogin("charlie");
        account.setAccountRole(AccountRole.USER);
        assertEquals(7L, account.getId());
        assertEquals("charlie", account.getLogin());
        assertEquals(AccountRole.USER, account.getAccountRole());
    }
}
