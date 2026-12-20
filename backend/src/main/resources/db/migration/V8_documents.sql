ALTER TABLE claim ADD COLUMN IF NOT EXISTS claim_type VARCHAR(40) NOT NULL DEFAULT 'OWN_DAMAGE';

CREATE TABLE IF NOT EXISTS documents (
    document_id         BIGSERIAL PRIMARY KEY,
    company_id          BIGINT NOT NULL REFERENCES organisation(company_id),
    claim_id            BIGINT NOT NULL REFERENCES claim(claim_id),
    doc_type            VARCHAR(40) NOT NULL,
    file_name           VARCHAR(255) NOT NULL,
    content_type        VARCHAR(100) NOT NULL,
    size_bytes          BIGINT NOT NULL,
    file_data           BYTEA NOT NULL,
    uploaded_by_user_id BIGINT REFERENCES app_user(user_id),
    verified            BOOLEAN NOT NULL DEFAULT FALSE,
    verified_by_user_id BIGINT REFERENCES app_user(user_id),
    verified_at         TIMESTAMPTZ,
    uploaded_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );

CREATE INDEX IF NOT EXISTS idx_documents_company_id ON documents(company_id);
CREATE INDEX IF NOT EXISTS idx_documents_claim_id ON documents(claim_id);