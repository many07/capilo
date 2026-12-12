-- Spec 006: simple invoices. Only creates tables; existing data is untouched.
-- Invoices are immutable copies: business data, service names and prices as they were
-- when generated (data-model.md, research §4).

CREATE TABLE invoice (
    id               BIGSERIAL PRIMARY KEY,
    business_id      BIGINT        NOT NULL REFERENCES business (id),
    number           INTEGER       NOT NULL CHECK (number >= 1),
    issued_at        TIMESTAMP     NOT NULL,
    client_name      VARCHAR(120),
    business_name    VARCHAR(120)  NOT NULL,
    business_address VARCHAR(200)  NOT NULL,
    business_rnc     VARCHAR(11),
    subtotal         NUMERIC(12, 2) NOT NULL,
    itbis            NUMERIC(12, 2) NOT NULL,
    total            NUMERIC(12, 2) NOT NULL CHECK (total >= 0),
    CONSTRAINT invoice_number_per_business UNIQUE (business_id, number),
    CONSTRAINT invoice_amounts_add_up CHECK (subtotal + itbis = total)
);

CREATE TABLE invoice_line (
    id           BIGSERIAL PRIMARY KEY,
    invoice_id   BIGINT         NOT NULL REFERENCES invoice (id),
    position     INTEGER        NOT NULL CHECK (position BETWEEN 1 AND 100),
    service_name VARCHAR(120)   NOT NULL,
    price        NUMERIC(10, 2) NOT NULL CHECK (price >= 0),
    CONSTRAINT invoice_line_position_unique UNIQUE (invoice_id, position)
);
