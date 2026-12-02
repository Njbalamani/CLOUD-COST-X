ALTER TABLE billing_import_jobs
    ADD COLUMN payload TEXT,
    ADD COLUMN date_from DATE,
    ADD COLUMN date_to DATE;
