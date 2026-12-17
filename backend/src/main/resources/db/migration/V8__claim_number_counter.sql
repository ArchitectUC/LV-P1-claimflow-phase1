
CREATE TABLE claim_number_counter (
    branch_id BIGINT NOT NULL REFERENCES branch(branch_id),
    company_id BIGINT NOT NULL REFERENCES organisation(company_id),
    financial_year_start INTEGER NOT NULL,
    last_number BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_claim_number_counter
        PRIMARY KEY (branch_id, financial_year_start),

    CONSTRAINT chk_claim_number_counter_positive
        CHECK (last_number >= 0),

    CONSTRAINT chk_claim_number_financial_year
        CHECK (financial_year_start >= 2000)
);

CREATE INDEX idx_claim_number_counter_company
    ON claim_number_counter(company_id);
