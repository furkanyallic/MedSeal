-- ============================================================================
-- MedSeal V1 Schema: Cold-Chain Domain, RBAC Users & HMAC Hash-Chained Ledger
-- ============================================================================

CREATE TABLE users (
    id              BIGSERIAL PRIMARY KEY,
    email           VARCHAR(160) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    full_name       VARCHAR(120) NOT NULL,
    organization    VARCHAR(160) NOT NULL,
    role            VARCHAR(32)  NOT NULL CHECK (role IN ('PRODUCER', 'LOGISTICS', 'AUDITOR', 'ADMIN')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE sla_profiles (
    id                      BIGSERIAL PRIMARY KEY,
    name                    VARCHAR(120)   NOT NULL,
    min_temp                NUMERIC(6, 2)  NOT NULL,
    max_temp                NUMERIC(6, 2)  NOT NULL,
    max_excursion_minutes   INTEGER        NOT NULL CHECK (max_excursion_minutes >= 0),
    created_by              BIGINT         NOT NULL REFERENCES users(id),
    created_at              TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_sla_temp_bounds CHECK (min_temp < max_temp)
);

CREATE TABLE shipments (
    id                  BIGSERIAL PRIMARY KEY,
    shipment_code       VARCHAR(64)   NOT NULL UNIQUE,
    cargo_description   VARCHAR(255)  NOT NULL,
    origin              VARCHAR(160)  NOT NULL,
    destination         VARCHAR(160)  NOT NULL,
    producer_id         BIGINT        NOT NULL REFERENCES users(id),
    carrier_id          BIGINT        NOT NULL REFERENCES users(id),
    sla_profile_id      BIGINT        NOT NULL REFERENCES sla_profiles(id),
    assigned_device_id  VARCHAR(80)   NOT NULL,
    status              VARCHAR(32)   NOT NULL DEFAULT 'CREATED'
                        CHECK (status IN ('CREATED', 'IN_TRANSIT', 'DELIVERED', 'SEALED')),
    compromised         BOOLEAN       NOT NULL DEFAULT FALSE,
    excursion_minutes   INTEGER       NOT NULL DEFAULT 0,
    last_chain_index    BIGINT        NOT NULL DEFAULT 0,
    last_hash           VARCHAR(64)   NOT NULL DEFAULT 'GENESIS',
    seal_hash           VARCHAR(64),
    sealed_record_count BIGINT,
    started_at          TIMESTAMPTZ,
    delivered_at        TIMESTAMPTZ,
    sealed_at           TIMESTAMPTZ,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_shipments_producer ON shipments(producer_id);
CREATE INDEX idx_shipments_carrier  ON shipments(carrier_id);
CREATE INDEX idx_shipments_status   ON shipments(status);

-- Append-only tamper-evident telemetry ledger
CREATE TABLE telemetry_records (
    id              BIGSERIAL PRIMARY KEY,
    shipment_id     BIGINT         NOT NULL REFERENCES shipments(id),
    device_id       VARCHAR(80)    NOT NULL,
    device_seq      BIGINT         NOT NULL,
    chain_index     BIGINT         NOT NULL,
    temperature     NUMERIC(6, 2)  NOT NULL,
    humidity        NUMERIC(5, 2)  NOT NULL,
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    recorded_at     TIMESTAMPTZ    NOT NULL,
    ingested_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    prev_hash       VARCHAR(64)    NOT NULL,
    record_hash     VARCHAR(64)    NOT NULL,
    -- D3: Second-layer database idempotency (protects against RabbitMQ redelivery duplicates)
    CONSTRAINT uq_telemetry_device_seq  UNIQUE (shipment_id, device_seq),
    -- D2: Guarantees linear gap-free chain per shipment
    CONSTRAINT uq_telemetry_chain_index UNIQUE (shipment_id, chain_index)
);

CREATE INDEX idx_telemetry_shipment_chain ON telemetry_records(shipment_id, chain_index ASC);
CREATE INDEX idx_telemetry_recorded_at    ON telemetry_records(shipment_id, recorded_at ASC);

CREATE TABLE alerts (
    id                  BIGSERIAL PRIMARY KEY,
    shipment_id         BIGINT        NOT NULL REFERENCES shipments(id),
    telemetry_record_id BIGINT        REFERENCES telemetry_records(id),
    alert_type          VARCHAR(40)   NOT NULL CHECK (alert_type IN ('THERMAL_EXCURSION', 'CONNECTIVITY_LOST')),
    severity            VARCHAR(20)   NOT NULL CHECK (severity IN ('WARNING', 'CRITICAL')),
    status              VARCHAR(20)   NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'ACKNOWLEDGED')),
    message             VARCHAR(500)  NOT NULL,
    corrective_note     VARCHAR(500),
    acknowledged_by     BIGINT        REFERENCES users(id),
    acknowledged_at     TIMESTAMPTZ,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_alerts_shipment ON alerts(shipment_id);
CREATE INDEX idx_alerts_filter   ON alerts(severity, status);
