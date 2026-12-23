# Data Model: Reservar sin elegir un servicio

## Migración `V7__booking_optional_service.sql`

```sql
ALTER TABLE booking ALTER COLUMN service_id DROP NOT NULL;
```

No cambia ningún dato: todas las citas existentes tienen servicio y lo conservan.

## Booking (cambia)

| Campo | Antes | Ahora |
|-------|-------|-------|
| `service` (`service_id`) | Obligatorio | **Opcional**. `NULL` = "Sin servicio indicado" |
| `ends_at` | `starts_at` + duración del servicio | `starts_at` + duración del servicio, o + **60 min** si no hay servicio. Se calcula al crear y no se recalcula |

Reglas:
- Si hay servicio, debe ser activo y del mismo negocio al crear la cita (spec 001, sin cambios).
- Sin servicio, la cita usa 60 minutos para el horario de atención, los bloqueos, las horas pasadas
  y la cuadrícula de 15 minutos (spec RF-03). El cupo se cuenta por la hora de inicio, como
  cualquier cita (RF-08).
- Estados y transiciones sin cambios: solicitud Pendiente → Confirmada o Rechazada. La reserva
  manual nace Confirmada.

## ServiceOffering (sin cambios)

Nombre, duración, precio y activo. Una cita sin servicio no se relaciona con ninguno.

## Duración sin servicio (constante, no se guarda)

`AvailabilityService.NO_SERVICE_MINUTES = 60`, la misma para todos los negocios y sin pantalla para
cambiarla (spec, Clarifications).
