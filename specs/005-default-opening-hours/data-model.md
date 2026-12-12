# Data Model: Horario por defecto al agregar un negocio

**Sin cambios de esquema ni migración.** Se usa la entidad `OpeningHours` (`opening_hours`) de la
[spec 001](../001-capilo-booking-v0/data-model.md) con sus reglas actuales: un día de la semana,
la apertura antes que el cierre y sin solapes en el mismo día.

## Horario por defecto (constante, no se guarda aparte)

| Día (`dayOfWeek`, ISO) | `opensAt` | `closesAt` |
|------------------------|-----------|------------|
| 1 lunes … 7 domingo | 09:00 | 18:00 |

- Se inserta como siete filas `OpeningHours` al crear un negocio, en la misma transacción que el
  negocio, sus servicios y el acceso del creador (research §1).
- Las filas son iguales a las que crea Horarios: no hay campo que las distinga.
- Los negocios existentes no cambian.

## Estado del recordatorio (frontend, no se guarda)

| Dato | Dónde vive | Cuándo se borra |
|------|------------|-----------------|
| Id del negocio recién creado | `NewBusinessNoticeService`, en memoria | La primera vez que la agenda de ese negocio lo lee, o al recargar |
