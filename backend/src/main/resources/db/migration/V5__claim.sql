CREATE TABLE IF NOT EXISTS claim (
                                     claim_id                BIGSERIAL PRIMARY KEY,
                                     company_id              BIGINT NOT NULL REFERENCES organisation(company_id),
    branch_id               BIGINT NOT NULL REFERENCES branch(branch_id),
    claim_number            VARCHAR(80),
    policy_number           VARCHAR(80) NOT NULL,
    vehicle_reg_no          VARCHAR(40) NOT NULL,
    date_of_loss            DATE NOT NULL,
    reported_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    current_stage           VARCHAR(40) NOT NULL,
    idv_amount              NUMERIC(12, 2) NOT NULL,
    assessed_parts_amount   NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    depreciation_amount     NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    labour_amount           NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    excess_deducted_amount  NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    approved_payout_amount  NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_claim_company_number UNIQUE (company_id, claim_number)
    );

CREATE INDEX IF NOT EXISTS idx_claim_company_id ON claim(company_id);
CREATE INDEX IF NOT EXISTS idx_claim_company_branch_stage ON claim(company_id, branch_id, current_stage);