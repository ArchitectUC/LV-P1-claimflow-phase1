CREATE TABLE IF NOT EXISTS stage_history (
                                             stage_history_id    BIGSERIAL PRIMARY KEY,
                                             company_id          BIGINT NOT NULL REFERENCES organisation(company_id),
    claim_id            BIGINT NOT NULL REFERENCES claim(claim_id),
    from_stage          VARCHAR(40),
    to_stage            VARCHAR(40) NOT NULL,
    changed_by_user_id  BIGINT REFERENCES app_user(user_id),
    remarks             TEXT,
    changed_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );

CREATE INDEX IF NOT EXISTS idx_stage_history_company_id ON stage_history(company_id);
CREATE INDEX IF NOT EXISTS idx_stage_history_claim_id ON stage_history(claim_id);