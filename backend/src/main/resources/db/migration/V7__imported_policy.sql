-- Imported client policies (Week 2 data-loader idempotency).
-- One row per distinct input row. Idempotency is enforced by the UNIQUE
-- constraint on row_content_hash: reloading the same file inserts nothing new.
-- STRICT PII RULE: INSURED, MOBILE, REG_NO are PII. They are stored only in
-- the database and are never written to Git, reports, logs, or exceptions.
-- loaded_at uses Asia/Kolkata (IST) wall-clock time.
CREATE TABLE IF NOT EXISTS imported_policy (
    imported_policy_id BIGSERIAL PRIMARY KEY,
    -- SHA-256 hex of the 13 extracted field values joined with U+001F (US),
    -- in header order. Empty string for a field contributes nothing between
    -- separators, so field boundaries are preserved.
    row_content_hash   VARCHAR(64) NOT NULL UNIQUE,
    pol_no             VARCHAR(80),
    insured            VARCHAR(255),
    mobile             VARCHAR(20),
    reg_no             VARCHAR(40),
    make_model         VARCHAR(200),
    mfg_yr             VARCHAR(20),
    idv                VARCHAR(60),
    cover              VARCHAR(40),
    start_dt           VARCHAR(40),
    end_dt             VARCHAR(40),
    branch             VARCHAR(80),
    ncb                VARCHAR(30),
    addon              VARCHAR(255),
    loaded_at          TIMESTAMPTZ NOT NULL DEFAULT (CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Kolkata')
);

CREATE INDEX IF NOT EXISTS idx_imported_policy_pol_no ON imported_policy (pol_no);
CREATE INDEX IF NOT EXISTS idx_imported_policy_loaded_at ON imported_policy (loaded_at);
