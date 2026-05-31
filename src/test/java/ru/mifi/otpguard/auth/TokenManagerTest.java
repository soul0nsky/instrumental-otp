package ru.mifi.otpguard.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TokenManagerTest {

    static {
        System.setProperty("GUARD_JWT_SECRET", "test-secret-key-at-least-32-characters-long");
    }

    @Test
    void issueToken_returnsNonBlankString() {
        String token = TokenManager.issueToken(1L, "alice", "USER");
        assertNotNull(token);
        assertFalse(token.isBlank());
    }

    @Test
    void isValid_returnsTrueForFreshToken() {
        String token = TokenManager.issueToken(2L, "bob", "USER");
        assertTrue(TokenManager.isValid(token));
    }

    @Test
    void isValid_returnsFalseForGarbage() {
        assertFalse(TokenManager.isValid("not.a.token"));
        assertFalse(TokenManager.isValid(""));
        assertFalse(TokenManager.isValid("eyJ.fake.garbage"));
    }

    @Test
    void extractAccountId_returnsCorrectId() {
        String token = TokenManager.issueToken(42L, "charlie", "ADMIN");
        assertEquals(42L, TokenManager.extractAccountId(token));
    }

    @Test
    void extractLogin_returnsCorrectLogin() {
        String token = TokenManager.issueToken(1L, "diana", "USER");
        assertEquals("diana", TokenManager.extractLogin(token));
    }

    @Test
    void extractRole_returnsCorrectRole() {
        String userToken  = TokenManager.issueToken(1L, "u", "USER");
        String adminToken = TokenManager.issueToken(2L, "a", "ADMIN");
        assertEquals("USER",  TokenManager.extractRole(userToken));
        assertEquals("ADMIN", TokenManager.extractRole(adminToken));
    }

    @Test
    void hasAdminRole_trueOnlyForAdmin() {
        String userToken  = TokenManager.issueToken(1L, "u", "USER");
        String adminToken = TokenManager.issueToken(2L, "a", "ADMIN");
        assertFalse(TokenManager.hasAdminRole(userToken));
        assertTrue(TokenManager.hasAdminRole(adminToken));
    }

    @Test
    void hasAdminRole_falseForGarbage() {
        assertFalse(TokenManager.hasAdminRole("garbage"));
    }
}
