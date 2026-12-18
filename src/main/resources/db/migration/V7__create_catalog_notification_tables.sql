CREATE TABLE billers (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    adapter_type VARCHAR(50) NOT NULL,
    base_url VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE biller_services (
    id BIGSERIAL PRIMARY KEY,
    biller_id BIGINT NOT NULL REFERENCES billers(id),
    code VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    required_fields VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (biller_id, code)
);

INSERT INTO billers (code, name, adapter_type, base_url)
VALUES
('ELECTROCO', 'ElectroCo', 'ELECTROCO', 'http://app:8080/mock/electroco'),
('AQUACO', 'AquaCo', 'AQUACO', 'http://app:8080/mock/aquaco'),
('TOPUPNET', 'TopUpNet', 'TOPUPNET', 'http://app:8080/mock/topupnet');

INSERT INTO biller_services
(biller_id, code, name, required_fields)
VALUES
((SELECT id FROM billers WHERE code = 'ELECTROCO'),
 'ELECTRICITY', 'Electricity', 'meterNumber'),
((SELECT id FROM billers WHERE code = 'AQUACO'),
 'WATER', 'Water', 'meterNumber'),
((SELECT id FROM billers WHERE code = 'TOPUPNET'),
 'MOBILE_TOPUP', 'Mobile Top Up', 'phoneNumber');

CREATE TABLE notifications (
    id BIGSERIAL PRIMARY KEY,
    payment_reference VARCHAR(80),
    recipient VARCHAR(255) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    payload VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE notification_events (
    id BIGSERIAL PRIMARY KEY,
    event_type VARCHAR(50) NOT NULL,
    payment_reference VARCHAR(80) NOT NULL,
    payload VARCHAR(2000) NOT NULL,
    broker_status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
