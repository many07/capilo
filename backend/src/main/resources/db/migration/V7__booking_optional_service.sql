-- Spec 008: a booking may have no service (service_id NULL = "Sin servicio indicado").
-- Existing bookings keep their service.
ALTER TABLE booking ALTER COLUMN service_id DROP NOT NULL;
