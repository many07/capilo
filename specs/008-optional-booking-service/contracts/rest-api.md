# REST API: cambios de la spec 008

Todos los endpoints bajo `/api`. Solo se listan los que cambian. En todos, **`serviceId` pasa a ser
opcional**: ausente o `null` significa "sin servicio" (60 minutos). Si viene, se valida como hoy.

## Página pública (sin sesión)

### `GET /public/businesses/{slug}/availability?date=YYYY-MM-DD[&serviceId=]`

- Sin `serviceId`: horas en las que caben 60 minutos.
- Con `serviceId`: igual que hoy.
- `200` → `{ "date": "2026-12-28", "slots": ["09:00", "09:15", …] }` (sin cambios).
- `400` `date` → "Elige una fecha." (sin cambios).
- `400` `serviceId` → "Elige un servicio de este negocio." solo si el servicio **viene** y es
  inválido o inactivo.

### `POST /public/businesses/{slug}/requests`

```json
{ "serviceId": null, "startsAt": "2026-12-28T10:00", "clientName": "Ana Pérez", "clientPhone": "8095551234" }
```

- `serviceId` puede omitirse o ser `null`.
- Ya **no** responde `400` "Elige un servicio." cuando falta.
- `201` → `{ "statusToken": "…", "status": "PENDING" }` (sin cambios).
- `409` → "Ese horario ya no está disponible. Elige otro." (sin cambios).

### `GET /public/requests/{token}`

```json
{ "businessName": "Salón Ana", "serviceName": null, "startsAt": "2026-12-28T10:00",
  "endsAt": "2026-12-28T11:00", "status": "PENDING" }
```

- `serviceName` puede ser `null`. La pantalla muestra "Sin servicio indicado".

## Gestión (con sesión y acceso al negocio)

### `GET /businesses/{businessId}/availability?date=YYYY-MM-DD[&serviceId=]`

- Mismo cambio que el `GET` público.
- `400` `serviceId` → "Selecciona un servicio del negocio que estás gestionando." solo si viene y
  es inválido.

### `POST /businesses/{businessId}/bookings` (reserva manual)

```json
{ "serviceId": null, "startsAt": "2026-12-28T10:00", "clientName": "Ana Pérez", "clientPhone": "8095551234" }
```

- `serviceId` opcional. Sin él, `endsAt = startsAt + 60 min`.
- `409` con los motivos de siempre, por ejemplo "El horario está fuera del horario de atención."
  (CA-13).
- Un cuerpo vacío ya no responde con el error de `serviceId`, sino con el de `startsAt`, porque el
  servicio dejó de ser obligatorio.
- `201` → `BookingView` (ver abajo).

### `GET /businesses/{businessId}/bookings` y respuestas de aprobar o rechazar

`BookingView`: `serviceName` puede ser `null`. Las citas sin servicio **sí** aparecen en la lista.

```json
{ "id": 42, "clientName": "Ana Pérez", "clientPhone": "8095551234", "serviceName": null,
  "startsAt": "2026-12-28T10:00", "endsAt": "2026-12-28T11:00", "status": "PENDING", "origin": "REQUEST" }
```

- Aprobar una solicitud sin servicio valida con 60 minutos (CA-10). Los errores son los de hoy.
