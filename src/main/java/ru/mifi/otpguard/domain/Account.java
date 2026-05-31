package ru.mifi.otpguard.domain;

import java.time.Instant;

public class Account {
    private Long id;
    private String login;
    private String passwordDigest;
    private AccountRole accountRole;
    private String email;
    private String phone;
    private String telegramChatId;
    private Instant registeredAt;
    private Instant modifiedAt;

    public Account() {}

    public Account(String login, String passwordDigest, AccountRole accountRole) {
        this.login = login;
        this.passwordDigest = passwordDigest;
        this.accountRole = accountRole;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getLogin() { return login; }
    public void setLogin(String login) { this.login = login; }

    public String getPasswordDigest() { return passwordDigest; }
    public void setPasswordDigest(String passwordDigest) { this.passwordDigest = passwordDigest; }

    public AccountRole getAccountRole() { return accountRole; }
    public void setAccountRole(AccountRole accountRole) { this.accountRole = accountRole; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getTelegramChatId() { return telegramChatId; }
    public void setTelegramChatId(String telegramChatId) { this.telegramChatId = telegramChatId; }

    public Instant getRegisteredAt() { return registeredAt; }
    public void setRegisteredAt(Instant registeredAt) { this.registeredAt = registeredAt; }

    public Instant getModifiedAt() { return modifiedAt; }
    public void setModifiedAt(Instant modifiedAt) { this.modifiedAt = modifiedAt; }

    public boolean isAdmin() {
        return AccountRole.ADMIN == this.accountRole;
    }

    @Override
    public String toString() {
        return "Account{id=" + id + ", login='" + login + "', role=" + accountRole + "}";
    }
}
