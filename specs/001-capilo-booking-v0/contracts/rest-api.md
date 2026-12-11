# REST API Contract: Capilo V0

Base: `/api`. JSON en UTF-8. Fechas `YYYY-MM-DD`, horas `HH:mm`, fecha-hora
`YYYY-MM-DDTHH:mm` (hora local, sin zona). Precios como número decimal.

**Errores** (research §11): `{ "message": "texto en español", "field": "campo opcional" }`
con `400` validación · `401` sin sesión o cuenta bloqueada · `403` sin permiso · `404` no existe
o no pertenece al negocio · `409` horario no disponible, cupo agotado o estado no válido.

**Roles**: 🌐 público · 👤 gestor con sesión y acceso al negocio · 🛡️ administrador.

## Público (sin sesión)

| Método y ruta | Rol | Cuerpo / parámetros | Respuesta | RF |
|---------------|-----|---------------------|-----------|----|
| `GET /public/businesses/{slug}` | 🌐 | — | `{ name, services: [{ id, name, durationMinutes, price }] }` solo activos | RF-10 |
| `GET /public/businesses/{slug}/availability` | 🌐 | `?serviceId&date` | `{ date, slots: ["09:00", "09:15", …] }` | RF-11 |
| `POST /public/businesses/{slug}/requests` | 🌐 | `{ serviceId, startsAt, clientName, clientPhone }` | `201 { statusToken, status: "PENDING" }`; `409` si el horario ya no está disponible (CA-14) | RF-12, RF-13, RF-34 |
| `GET /public/requests/{statusToken}` | 🌐 | — | `{ businessName, serviceName, startsAt, endsAt, status }` (sin teléfono) | RF-34 |

## Autenticación

| Método y ruta | Rol | Cuerpo / parámetros | Respuesta | RF |
|---------------|-----|---------------------|-----------|----|
| `POST /auth/register` | 🌐 | `{ email, password, businessName }` (contraseña ≥ 8 caracteres) | `201`; `409` si el correo existe (CA-36) | RF-32 |
| `POST /auth/login` | 🌐 | formulario `email`, `password` | `200` + cookie de sesión; `401` si no coinciden o la cuenta está bloqueada | RF-27 |
| `POST /auth/logout` | 👤🛡️ | — | `204`, borra la cookie | — |
| `GET /me` | 👤🛡️ | — | `{ email, role, businesses: [{ id, name, slug }] }`; `401` si está bloqueado | RF-27, RF-33 |
| `POST /auth/password-reset` | 🌐 | `{ email }` | siempre `202` con el mismo mensaje (CA-43) | RF-36 |
| `POST /auth/password-reset/confirm` | 🌐 | `{ token, newPassword }` | `204`; `400` si el enlace venció o ya se usó | RF-36 |

## Gestor — `/businesses/{businessId}/…`

Todas exigen sesión, cuenta no bloqueada y acceso vigente al negocio; si no, `401`/`403`
(RF-27, CA-30, CA-31, CA-33).

| Método y ruta | Cuerpo / parámetros | Respuesta | RF |
|---------------|---------------------|-----------|----|
| `GET /businesses/{id}` | — | `{ id, name, slug, hourlyQuota }` | — |
| `PUT /businesses/{id}/quota` | `{ hourlyQuota }` entero > 0 | `200` | RF-14 |
| `GET /businesses/{id}/services` | — | `[{ id, name, durationMinutes, price, active }]` | RF-19 |
| `POST /businesses/{id}/services` | `{ name, durationMinutes, price }` | `201` | RF-19, RF-20 |
| `PUT /businesses/{id}/services/{serviceId}` | `{ name, durationMinutes, price, active }` | `200` | RF-35 |
| `GET /businesses/{id}/opening-hours` | — | `[{ id, dayOfWeek, opensAt, closesAt }]` | RF-04 |
| `POST /businesses/{id}/opening-hours` | `{ dayOfWeek, opensAt, closesAt }` | `201`; `400` si se solapa o cierre ≤ apertura | RF-04, RF-05 |
| `PUT /businesses/{id}/opening-hours/{rangeId}` | igual | `200` | RF-06 |
| `DELETE /businesses/{id}/opening-hours/{rangeId}` | — | `204` | RF-06 |
| `GET /businesses/{id}/blocks` | `?from&to` opcional | `[{ id, startsAt, endsAt, reason }]` | RF-07 |
| `POST /businesses/{id}/blocks` | `{ startsAt, endsAt, reason? }` | `201`; `400` si fin ≤ inicio | RF-07 |
| `PUT /businesses/{id}/blocks/{blockId}` | igual | `200` | RF-09 |
| `DELETE /businesses/{id}/blocks/{blockId}` | — | `204` | RF-09 |
| `GET /businesses/{id}/availability` | `?serviceId&date` | igual que la pública | RF-18 |
| `GET /businesses/{id}/bookings` | `?from&to&status` (todos opcionales) | `[{ id, clientName, clientPhone, serviceName, startsAt, endsAt, status, origin }]` | RF-01–RF-03, RF-22 |
| `POST /businesses/{id}/bookings` | `{ serviceId, startsAt, clientName, clientPhone }` | `201` `CONFIRMED`; `409` con motivo (CA-21) | RF-17, RF-18 |
| `POST /businesses/{id}/bookings/{bookingId}/approve` | — | `200` `CONFIRMED` (también si ya lo estaba, CA-27); `409` con motivo y sigue `PENDING` (CA-26) | RF-23, RF-24 |
| `POST /businesses/{id}/bookings/{bookingId}/reject` | — | `200` `REJECTED`; `409` si no está `PENDING` | RF-31 |

Motivos de `409` (texto exacto en español, para que el gestor sepa qué ajustar):
`"El horario está fuera del horario de atención."` ·
`"El horario coincide con un bloqueo."` ·
`"El cupo de esa hora está agotado."` ·
`"El horario ya pasó."` ·
`"La solicitud ya fue rechazada."`

## Administrador — `/admin/…`

Solo `ADMIN`; gestores y anónimos reciben `403`/`401` (RF-28, CA-32).

| Método y ruta | Cuerpo | Respuesta | RF |
|---------------|--------|-----------|----|
| `GET /admin/businesses` | — | `[{ id, name, slug, managers: [{ id, email, blocked }] }]` | RF-25 |
| `GET /admin/managers` | — | `[{ id, email, blocked, businesses: [{ id, name }] }]` | RF-25, RF-33 |
| `PUT /admin/businesses/{id}/managers/{userId}` | — | `204` otorga acceso (idempotente) | RF-26 |
| `DELETE /admin/businesses/{id}/managers/{userId}` | — | `204` revoca acceso | RF-26 |
| `POST /admin/managers/{userId}/block` | — | `204` | RF-33 |
| `POST /admin/managers/{userId}/unblock` | — | `204` | RF-33 |

## Rutas del frontend (Angular)

| Ruta | Pantalla | Quién |
|------|----------|-------|
| `/n/{slug}` | Servicios del negocio → horarios → datos → confirmación con enlace de estado | Cliente final |
| `/solicitud/{token}` | Estado de la solicitud | Cliente final |
| `/ingresar`, `/registro`, `/olvide-contrasena`, `/nueva-contrasena?token=` | Acceso | Gestor / admin |
| `/gestion/{businessId}/agenda` | Agenda con filtro de rango y pendientes (aprobar / rechazar) | Gestor |
| `/gestion/{businessId}/reserva-manual` | Reserva manual | Gestor |
| `/gestion/{businessId}/servicios`, `/horarios`, `/bloqueos`, `/cupo` | Configuración | Gestor |
| `/admin` | Negocios, gestores, accesos y bloqueo | Administrador |

Las rutas del frontend van en español porque las ve el usuario; los nombres de componentes y
archivos van en inglés.
