-- Spec 007: optional client phone on invoices, to look up a client's service history.
-- Only adds a nullable column and an index; existing invoices keep client_phone = NULL.
ALTER TABLE invoice ADD COLUMN client_phone VARCHAR(16);

CREATE INDEX invoice_business_phone_idx ON invoice (business_id, client_phone);
