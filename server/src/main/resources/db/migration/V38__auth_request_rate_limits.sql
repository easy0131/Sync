-- Anonymous authentication attempts must survive failed logins and server restarts.
-- Only purpose-separated HMACs are retained, never raw IPs, emails, or refresh tokens.
CREATE TABLE auth_request_rate_limits (
    action VARCHAR(32) NOT NULL,
    subject_hash VARCHAR(64) NOT NULL,
    request_count INTEGER NOT NULL CHECK (request_count > 0),
    reset_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (action, subject_hash)
);
CREATE INDEX auth_request_rate_limits_reset_idx ON auth_request_rate_limits(reset_at);
