CREATE TABLE IF NOT EXISTS branch (
                                      branch_id       BIGSERIAL PRIMARY KEY,
                                      company_id      BIGINT NOT NULL REFERENCES organisation(company_id),
    branch_code     VARCHAR(50) NOT NULL,
    branch_name     VARCHAR(150) NOT NULL,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_branch_company_code UNIQUE (company_id, branch_code)
    );

CREATE INDEX IF NOT EXISTS idx_branch_company_id ON branch(company_id);