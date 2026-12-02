INSERT INTO cloud_providers (id, created_at, code, display_name, active, capabilities)
VALUES
    (gen_random_uuid(), CURRENT_TIMESTAMP, 'AWS', 'Amazon Web Services', TRUE, 'CUR,COST_EXPLORER,CSV'),
    (gen_random_uuid(), CURRENT_TIMESTAMP, 'AZURE', 'Microsoft Azure', TRUE, 'COST_MANAGEMENT_EXPORT,CSV'),
    (gen_random_uuid(), CURRENT_TIMESTAMP, 'GCP', 'Google Cloud Platform', TRUE, 'BILLING_EXPORT,CSV');
