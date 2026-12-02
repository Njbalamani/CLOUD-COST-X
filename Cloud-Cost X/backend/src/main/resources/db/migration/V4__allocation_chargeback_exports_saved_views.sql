-- Cost allocation rules (tag / provider / service based)
CREATE TABLE allocation_rules (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    name VARCHAR(190) NOT NULL,
    description VARCHAR(1000),
    tag_key VARCHAR(120),
    tag_value VARCHAR(255),
    provider VARCHAR(10),
    service_name VARCHAR(190),
    target_project_id UUID,
    target_department_id UUID,
    target_cost_center_id UUID,
    priority INTEGER NOT NULL DEFAULT 100,
    active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE INDEX idx_allocation_rule_org ON allocation_rules (organization_id, active, priority);

-- Chargeback / showback statements
CREATE TABLE chargeback_statements (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    title VARCHAR(190) NOT NULL,
    dimension VARCHAR(20) NOT NULL,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    total_amount NUMERIC(19,4) NOT NULL DEFAULT 0,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    line_items TEXT,
    notes VARCHAR(1000),
    generated_by UUID,
    generated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    issued_by UUID,
    issued_at TIMESTAMPTZ
);
CREATE INDEX idx_chargeback_statement_org ON chargeback_statements (organization_id, generated_at);

-- Scheduled report delivery
CREATE TABLE report_schedules (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    name VARCHAR(190) NOT NULL,
    report_type VARCHAR(60) NOT NULL,
    format VARCHAR(10) NOT NULL DEFAULT 'CSV',
    frequency VARCHAR(20) NOT NULL,
    day_of_week INTEGER,
    day_of_month INTEGER,
    recipients VARCHAR(2000),
    delivery_channel VARCHAR(20) NOT NULL DEFAULT 'NOTIFICATION',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    next_run_at TIMESTAMPTZ,
    last_run_at TIMESTAMPTZ,
    last_status VARCHAR(20),
    last_message VARCHAR(1000),
    last_report_id UUID,
    created_by UUID
);
CREATE INDEX idx_report_schedule_due ON report_schedules (active, next_run_at);
CREATE INDEX idx_report_schedule_org ON report_schedules (organization_id, next_run_at);

-- Unified data export history
CREATE TABLE data_exports (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    dataset VARCHAR(60) NOT NULL,
    format VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED',
    file_name VARCHAR(255),
    row_count INTEGER NOT NULL DEFAULT 0,
    content TEXT,
    parameters VARCHAR(2000),
    requested_by UUID,
    generated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_data_export_org ON data_exports (organization_id, generated_at);

-- Saved views / filters
CREATE TABLE saved_views (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ,
    organization_id UUID NOT NULL,
    user_id UUID NOT NULL,
    name VARCHAR(190) NOT NULL,
    resource_type VARCHAR(60) NOT NULL,
    filters TEXT NOT NULL,
    shared BOOLEAN NOT NULL DEFAULT FALSE,
    is_default BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_saved_view_org ON saved_views (organization_id, resource_type);
CREATE INDEX idx_saved_view_user ON saved_views (user_id);
