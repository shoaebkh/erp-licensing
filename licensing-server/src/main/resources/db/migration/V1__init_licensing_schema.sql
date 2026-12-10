CREATE TABLE customers (
    id UUID PRIMARY KEY,
    customer_code VARCHAR(64) NOT NULL UNIQUE,
    company_name VARCHAR(255) NOT NULL,
    contact_email VARCHAR(255) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE license_contracts (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL REFERENCES customers(id),
    api_key_hash VARCHAR(128) NOT NULL UNIQUE,
    aws_account_id VARCHAR(12) NOT NULL,
    whitelisted_domains TEXT[] NOT NULL,
    max_users INTEGER NOT NULL CHECK (max_users > 0),
    enabled_modules TEXT[] NOT NULL,
    contract_expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    is_revoked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_license_contracts_customer ON license_contracts(customer_id);
CREATE INDEX idx_license_contracts_api_key ON license_contracts(api_key_hash);

CREATE TABLE handshake_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    contract_id UUID REFERENCES license_contracts(id),
    customer_code VARCHAR(64),
    reported_domain VARCHAR(255),
    reported_aws_account_id VARCHAR(32),
    source_ip VARCHAR(64),
    status VARCHAR(32) NOT NULL,
    failure_reason VARCHAR(512),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_handshake_logs_contract ON handshake_audit_logs(contract_id, created_at DESC);
