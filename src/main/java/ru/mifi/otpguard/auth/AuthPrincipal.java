package ru.mifi.otpguard.auth;

public record AuthPrincipal(Long accountId, String login, String role) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
