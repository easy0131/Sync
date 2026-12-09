-- Access-token revocations must be shared across instances and survive restarts.
-- Store only an account-scoped digest of the JWT identifier, never the JWT itself.
CREATE TABLE revoked_access_tokens (
    token_hash VARCHAR(64) PRIMARY KEY,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ NOT NULL DEFAULT statement_timestamp()
);
CREATE INDEX revoked_access_tokens_expiry_idx ON revoked_access_tokens(expires_at);
