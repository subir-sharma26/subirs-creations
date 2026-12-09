CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS filing_metadata (
    id BIGSERIAL PRIMARY KEY,
    cik VARCHAR(16) NOT NULL,
    accession_number VARCHAR(32) NOT NULL UNIQUE,
    form_type VARCHAR(16) NOT NULL,
    filing_date DATE NOT NULL,
    report_date DATE,
    fiscal_year INTEGER NOT NULL,
    fiscal_period VARCHAR(8) NOT NULL,
    primary_document VARCHAR(255),
    source_url VARCHAR(512) NOT NULL,
    ingested_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS financial_metrics (
    id BIGSERIAL PRIMARY KEY,
    filing_id BIGINT REFERENCES filing_metadata(id) ON DELETE CASCADE,
    fiscal_year INTEGER NOT NULL,
    fiscal_period VARCHAR(8) NOT NULL,
    metric_code VARCHAR(48) NOT NULL,
    metric_label VARCHAR(128) NOT NULL,
    value_amount NUMERIC(20, 4) NOT NULL,
    unit VARCHAR(24) NOT NULL,
    xbrl_tag VARCHAR(128) NOT NULL,
    calculation_type VARCHAR(24) NOT NULL,
    period_start DATE,
    period_end DATE,
    source_url VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_metric_period UNIQUE (fiscal_year, fiscal_period, metric_code)
);

CREATE INDEX IF NOT EXISTS idx_financial_metrics_year_code
    ON financial_metrics (fiscal_year, metric_code);

CREATE TABLE IF NOT EXISTS ingestion_audit (
    id BIGSERIAL PRIMARY KEY,
    ticker VARCHAR(16) NOT NULL,
    status VARCHAR(24) NOT NULL,
    filings_processed INTEGER NOT NULL DEFAULT 0,
    metrics_upserted INTEGER NOT NULL DEFAULT 0,
    chunks_embedded INTEGER NOT NULL DEFAULT 0,
    message TEXT,
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ
);
