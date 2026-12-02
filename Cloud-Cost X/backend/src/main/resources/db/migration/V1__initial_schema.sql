CREATE TABLE organizations (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    name VARCHAR(190) NOT NULL,
    slug VARCHAR(120) NOT NULL UNIQUE,
    description VARCHAR(1000),
    default_currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE users (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    email VARCHAR(190) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(190) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    super_admin BOOLEAN NOT NULL DEFAULT FALSE,
    last_login_at TIMESTAMPTZ,
    failed_login_attempts INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMPTZ
);

CREATE TABLE organization_memberships (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(40) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_membership UNIQUE (organization_id, user_id)
);

CREATE TABLE departments (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(190) NOT NULL,
    code VARCHAR(40) NOT NULL,
    description VARCHAR(500),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_department_code UNIQUE (organization_id, code)
);

CREATE TABLE cost_centers (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    department_id UUID REFERENCES departments(id) ON DELETE SET NULL,
    name VARCHAR(190) NOT NULL,
    code VARCHAR(40) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_cost_center_code UNIQUE (organization_id, code)
);

CREATE TABLE projects (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    department_id UUID REFERENCES departments(id) ON DELETE SET NULL,
    cost_center_id UUID REFERENCES cost_centers(id) ON DELETE SET NULL,
    name VARCHAR(190) NOT NULL,
    code VARCHAR(40) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_project_code UNIQUE (organization_id, code)
);

CREATE TABLE teams (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(190) NOT NULL,
    description VARCHAR(500),
    lead_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT uk_team_name UNIQUE (organization_id, name)
);

CREATE TABLE team_members (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    team_id UUID NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    member_role VARCHAR(60),
    CONSTRAINT uk_team_member UNIQUE (team_id, user_id)
);

CREATE TABLE invitations (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    email VARCHAR(190) NOT NULL,
    role VARCHAR(40) NOT NULL,
    token VARCHAR(120) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    invited_by UUID REFERENCES users(id) ON DELETE SET NULL
);

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    replaced_by_hash VARCHAR(128),
    user_agent VARCHAR(400),
    ip_address VARCHAR(80)
);

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID,
    user_id UUID,
    user_email VARCHAR(190),
    action VARCHAR(120) NOT NULL,
    entity_type VARCHAR(120),
    entity_id VARCHAR(80),
    details VARCHAR(2000),
    ip_address VARCHAR(80)
);
CREATE INDEX idx_audit_org_time ON audit_logs (organization_id, created_at);
CREATE INDEX idx_audit_user ON audit_logs (user_id);

CREATE TABLE cloud_providers (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    code VARCHAR(10) NOT NULL UNIQUE,
    display_name VARCHAR(120) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    capabilities VARCHAR(1000)
);

CREATE TABLE cloud_accounts (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    provider VARCHAR(10) NOT NULL REFERENCES cloud_providers(code),
    account_identifier VARCHAR(190) NOT NULL,
    display_name VARCHAR(190) NOT NULL,
    account_type VARCHAR(60),
    status VARCHAR(20) NOT NULL DEFAULT 'DISCONNECTED',
    integration_mode VARCHAR(30) NOT NULL DEFAULT 'CSV_IMPORT',
    last_health_check_at TIMESTAMPTZ,
    health_message VARCHAR(1000),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_cloud_account UNIQUE (organization_id, provider, account_identifier)
);

CREATE TABLE cloud_credential_references (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    cloud_account_id UUID NOT NULL REFERENCES cloud_accounts(id) ON DELETE CASCADE,
    secret_reference VARCHAR(255) NOT NULL,
    credential_type VARCHAR(60) NOT NULL,
    external_id VARCHAR(190),
    scope_description VARCHAR(1000),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_credential_ref UNIQUE (cloud_account_id, secret_reference)
);

CREATE TABLE cloud_resources (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    cloud_account_id UUID REFERENCES cloud_accounts(id) ON DELETE SET NULL,
    provider VARCHAR(10) NOT NULL,
    provider_resource_id VARCHAR(255) NOT NULL,
    name VARCHAR(255),
    resource_type VARCHAR(120) NOT NULL,
    resource_category VARCHAR(60) NOT NULL,
    region VARCHAR(80),
    project_id UUID,
    owner_user_id UUID,
    status VARCHAR(40) DEFAULT 'UNKNOWN',
    source VARCHAR(30) NOT NULL DEFAULT 'MANUAL',
    last_seen_at TIMESTAMPTZ,
    CONSTRAINT uk_resource_identity UNIQUE (organization_id, provider, provider_resource_id)
);
CREATE INDEX idx_resource_org ON cloud_resources (organization_id);
CREATE INDEX idx_resource_provider_id ON cloud_resources (provider_resource_id);
CREATE INDEX idx_resource_account ON cloud_resources (cloud_account_id);

CREATE TABLE resource_tags (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    resource_id UUID NOT NULL REFERENCES cloud_resources(id) ON DELETE CASCADE,
    tag_key VARCHAR(120) NOT NULL,
    tag_value VARCHAR(255),
    CONSTRAINT uk_resource_tag UNIQUE (resource_id, tag_key)
);

CREATE TABLE resource_history (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    resource_id UUID NOT NULL,
    organization_id UUID NOT NULL,
    change_type VARCHAR(80) NOT NULL,
    details VARCHAR(2000),
    changed_by UUID
);

CREATE TABLE billing_import_jobs (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    cloud_account_id UUID REFERENCES cloud_accounts(id) ON DELETE SET NULL,
    file_name VARCHAR(255),
    source VARCHAR(30) NOT NULL,
    data_mode VARCHAR(20) NOT NULL DEFAULT 'PROVIDER',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    total_rows INTEGER NOT NULL DEFAULT 0,
    imported_rows INTEGER NOT NULL DEFAULT 0,
    duplicate_rows INTEGER NOT NULL DEFAULT 0,
    failed_rows INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    message VARCHAR(2000),
    created_by UUID,
    attempt INTEGER NOT NULL DEFAULT 1,
    idempotency_key VARCHAR(120)
);
CREATE INDEX idx_import_org ON billing_import_jobs (organization_id, started_at);

CREATE TABLE billing_records (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    cloud_account_id UUID,
    external_id VARCHAR(255) NOT NULL,
    billing_date DATE NOT NULL,
    provider VARCHAR(10) NOT NULL,
    service_name VARCHAR(190) NOT NULL,
    region VARCHAR(80),
    resource_id VARCHAR(255),
    project_id UUID,
    department_id UUID,
    cost_center_id UUID,
    amount NUMERIC(19,4) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    amount_usd NUMERIC(19,4),
    exchange_rate NUMERIC(19,8) DEFAULT 1,
    usage_quantity NUMERIC(19,4) DEFAULT 0,
    usage_unit VARCHAR(40),
    source VARCHAR(30) NOT NULL,
    data_mode VARCHAR(20) NOT NULL DEFAULT 'PROVIDER',
    import_job_id UUID,
    description VARCHAR(500),
    CONSTRAINT uk_billing_external_id UNIQUE (organization_id, external_id)
);
CREATE INDEX idx_billing_org_date ON billing_records (organization_id, billing_date);
CREATE INDEX idx_billing_account_date ON billing_records (cloud_account_id, billing_date);
CREATE INDEX idx_billing_project ON billing_records (project_id);
CREATE INDEX idx_billing_department ON billing_records (department_id);
CREATE INDEX idx_billing_service ON billing_records (service_name);

CREATE TABLE cost_allocations (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    billing_record_id UUID NOT NULL REFERENCES billing_records(id) ON DELETE CASCADE,
    project_id UUID,
    department_id UUID,
    cost_center_id UUID,
    percentage NUMERIC(7,4) NOT NULL DEFAULT 1,
    allocated_amount NUMERIC(19,4) NOT NULL,
    allocated_by UUID
);
CREATE INDEX idx_allocation_record ON cost_allocations (billing_record_id);

CREATE TABLE budgets (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    name VARCHAR(190) NOT NULL,
    scope VARCHAR(20) NOT NULL,
    department_id UUID,
    project_id UUID,
    period VARCHAR(20) NOT NULL,
    amount NUMERIC(19,4) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    thresholds VARCHAR(255) DEFAULT '50,75,90,100',
    approval_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    approved_by UUID,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    notes VARCHAR(1000)
);
CREATE INDEX idx_budget_org ON budgets (organization_id, period_start);

CREATE TABLE budget_allocations (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    budget_id UUID NOT NULL REFERENCES budgets(id) ON DELETE CASCADE,
    department_id UUID,
    project_id UUID,
    cost_center_id UUID,
    amount NUMERIC(19,4) NOT NULL,
    percentage NUMERIC(7,4)
);

CREATE TABLE budget_alerts (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    budget_id UUID NOT NULL REFERENCES budgets(id) ON DELETE CASCADE,
    organization_id UUID NOT NULL,
    threshold_pct NUMERIC(7,2) NOT NULL,
    consumed_amount NUMERIC(19,4) NOT NULL,
    message VARCHAR(500),
    triggered_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    acknowledged_at TIMESTAMPTZ,
    notified BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_budget_alert_budget ON budget_alerts (budget_id, triggered_at);

CREATE TABLE cost_anomalies (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    detection_date DATE NOT NULL,
    scope_type VARCHAR(40) NOT NULL,
    scope_key VARCHAR(190) NOT NULL,
    provider VARCHAR(10),
    service_name VARCHAR(190),
    region VARCHAR(80),
    project_id UUID,
    expected_amount NUMERIC(19,4) NOT NULL,
    actual_amount NUMERIC(19,4) NOT NULL,
    deviation_pct NUMERIC(12,4) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    method VARCHAR(80) NOT NULL,
    explanation VARCHAR(2000) NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'OPEN',
    investigation_notes VARCHAR(2000),
    investigated_by UUID,
    investigated_at TIMESTAMPTZ,
    fingerprint VARCHAR(160)
);
CREATE INDEX idx_anomaly_org_date ON cost_anomalies (organization_id, detection_date);
CREATE INDEX idx_anomaly_scope ON cost_anomalies (organization_id, scope_key);

CREATE TABLE cost_forecasts (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    scope_type VARCHAR(40) NOT NULL,
    scope_key VARCHAR(190),
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    forecast_amount NUMERIC(19,4) NOT NULL,
    lower_bound NUMERIC(19,4),
    upper_bound NUMERIC(19,4),
    confidence_level NUMERIC(5,2) DEFAULT 80,
    method VARCHAR(80) NOT NULL,
    assumptions VARCHAR(2000),
    generated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actual_amount NUMERIC(19,4),
    forecast_error_pct NUMERIC(12,4),
    historical_months INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX idx_forecast_org ON cost_forecasts (organization_id, period_start);

CREATE TABLE optimization_recommendations (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    resource_id VARCHAR(255),
    resource_name VARCHAR(255),
    provider VARCHAR(10),
    type VARCHAR(50) NOT NULL,
    reason VARCHAR(2000) NOT NULL,
    estimated_savings NUMERIC(19,4) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    calculation_assumptions VARCHAR(2000) NOT NULL,
    confidence VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    recommended_action VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    evidence VARCHAR(2000),
    annualized BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE INDEX idx_reco_org_status ON optimization_recommendations (organization_id, status);

CREATE TABLE optimization_approvals (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    recommendation_id UUID NOT NULL REFERENCES optimization_recommendations(id) ON DELETE CASCADE,
    approver_id UUID NOT NULL,
    decision VARCHAR(20) NOT NULL,
    notes VARCHAR(1000),
    decided_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE financial_reports (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    report_type VARCHAR(60) NOT NULL,
    title VARCHAR(190) NOT NULL,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    format VARCHAR(10) NOT NULL,
    content TEXT,
    parameters VARCHAR(2000),
    generated_by UUID,
    generated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    user_id UUID,
    type VARCHAR(40) NOT NULL,
    title VARCHAR(190) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'INFO',
    read_at TIMESTAMPTZ,
    metadata VARCHAR(2000)
);
CREATE INDEX idx_notification_org_user ON notifications (organization_id, user_id, created_at);
