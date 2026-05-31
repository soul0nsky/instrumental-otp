CREATE TABLE IF NOT EXISTS accounts (
    id              BIGSERIAL PRIMARY KEY,
    login           VARCHAR(50) UNIQUE NOT NULL,
    password_digest VARCHAR(72) NOT NULL,  -- BCrypt hash is 60 chars; 72 = safe margin
    account_role    VARCHAR(10) NOT NULL CHECK (account_role IN ('ADMIN', 'USER')),
    email           VARCHAR(255),
    phone           VARCHAR(20),
    telegram_chat_id VARCHAR(50),
    registered_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS one_admin
    ON accounts(account_role) WHERE account_role = 'ADMIN';

CREATE TABLE IF NOT EXISTS service_config (
    id            SMALLINT PRIMARY KEY CHECK (id = 1),
    digit_count   INT NOT NULL DEFAULT 6 CHECK (digit_count BETWEEN 4 AND 10),
    valid_seconds INT NOT NULL DEFAULT 300 CHECK (valid_seconds > 0),
    modified_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO service_config VALUES (1, 6, 300, NOW()) ON CONFLICT DO NOTHING;

CREATE TABLE IF NOT EXISTS protection_codes (
    id            BIGSERIAL PRIMARY KEY,
    account_id    BIGINT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    operation_ref VARCHAR(100) NOT NULL,
    secret_code   VARCHAR(10) NOT NULL,
    code_state    VARCHAR(10) NOT NULL DEFAULT 'ACTIVE'
                      CHECK (code_state IN ('ACTIVE', 'EXPIRED', 'USED')),
    delivery_type VARCHAR(10) NOT NULL,
    issued_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    modified_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    valid_until   TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS one_active_per_operation
    ON protection_codes(account_id, operation_ref)
    WHERE code_state = 'ACTIVE';

CREATE INDEX IF NOT EXISTS idx_active_expiry
    ON protection_codes(valid_until) WHERE code_state = 'ACTIVE';
