CREATE TABLE IF NOT EXISTS role (
                                    role_id         BIGSERIAL PRIMARY KEY,
                                    company_id      BIGINT NOT NULL REFERENCES organisation(company_id),
    role_code       VARCHAR(60) NOT NULL,
    description     VARCHAR(255),
    CONSTRAINT uq_role_company_code UNIQUE (company_id, role_code)
    );

CREATE TABLE IF NOT EXISTS app_user (
                                        user_id         BIGSERIAL PRIMARY KEY,
                                        company_id      BIGINT NOT NULL REFERENCES organisation(company_id),
    branch_id       BIGINT REFERENCES branch(branch_id),
    role_id         BIGINT REFERENCES role(role_id),
    full_name       VARCHAR(150) NOT NULL,
    email           VARCHAR(180) NOT NULL,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_user_company_email UNIQUE (company_id, email)
    );

CREATE INDEX IF NOT EXISTS idx_role_company_id ON role(company_id);
CREATE INDEX IF NOT EXISTS idx_app_user_company_id ON app_user(company_id);