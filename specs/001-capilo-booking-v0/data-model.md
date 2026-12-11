# Data Model: Capilo V0

Nombres de tablas y campos en inglés (Principio II). Todas las tablas tienen `id bigint`
generado, salvo `business_access`. Fechas y horas en hora local de la plataforma (research §6).

## Diagrama

```text
app_user 1──* business_access *──1 business
app_user 1──* password_reset_token
business 1──* service
business 1──* opening_hours
business 1──* availability_block
business 1──* booking *──1 service
```

## app_user — `AppUser`

Administradores y gestores (el cliente final no tiene cuenta).

| Campo | Tipo | Reglas |
|-------|------|--------|
| email | varchar(254) | obligatorio, único (sin distinguir mayúsculas; se guarda en minúsculas) — RF-32, CA-36 |
| password_hash | varchar(100) | bcrypt; nunca se expone |
| role | varchar(10) | `ADMIN` o `MANAGER` |
| blocked | boolean | por defecto `false`; solo aplica a `MANAGER` — RF-33 |
| created_at | timestamp | |

## business — `Business`

| Campo | Tipo | Reglas |
|-------|------|--------|
| name | varchar(120) | obligatorio |
| slug | varchar(140) | único; generado del nombre (research §7) |
| hourly_quota | integer | `> 0`, por defecto `1` — RF-14, CHECK en BD |
| created_at | timestamp | |

Se crea solo al registrarse un gestor (RF-32), en la misma transacción que su `app_user` y su
`business_access`.

## business_access — `BusinessAccess`

Permiso vigente de un gestor sobre un negocio (RF-25 a RF-28).

| Campo | Tipo | Reglas |
|-------|------|--------|
| business_id | FK business | PK compuesta |
| user_id | FK app_user | PK compuesta; el usuario debe ser `MANAGER` |
| granted_at | timestamp | |

Revocar = borrar la fila. Otorgar dos veces no duplica (PK).

## service — `ServiceOffering`

(`Service` choca con nombres comunes de Java; por eso `ServiceOffering`.)

| Campo | Tipo | Reglas |
|-------|------|--------|
| business_id | FK business | obligatorio |
| name | varchar(120) | obligatorio, no vacío — RF-20 |
| duration_minutes | integer | `> 0` — RF-20, CHECK |
| price | numeric(10,2) | `>= 0`; `0` = gratuito — RF-20, CHECK |
| active | boolean | por defecto `true`; inactivo no se ofrece — RF-35 |

No se elimina nunca (RF-35).

## opening_hours — `OpeningHours`

| Campo | Tipo | Reglas |
|-------|------|--------|
| business_id | FK business | obligatorio |
| day_of_week | smallint | 1 (lunes) a 7 (domingo), ISO |
| opens_at | time | obligatorio |
| closes_at | time | `> opens_at` — RF-05, CHECK |

Rangos del mismo `business_id` y `day_of_week` no pueden solaparse (`a.opens < b.closes` y
`b.opens < a.closes`): se valida en el servicio, con la fila del negocio bloqueada — RF-05, CA-04.
Que se toquen (12:00–13:00 y 13:00–17:00) está permitido.

## availability_block — `AvailabilityBlock`

| Campo | Tipo | Reglas |
|-------|------|--------|
| business_id | FK business | obligatorio |
| starts_at | timestamp | obligatorio |
| ends_at | timestamp | `> starts_at` — RF-07, CA-08, CHECK |
| reason | varchar(200) | opcional |

## booking — `Booking`

Solicitudes del cliente final y reservas manuales.

| Campo | Tipo | Reglas |
|-------|------|--------|
| business_id | FK business | obligatorio |
| service_id | FK service | obligatorio; el servicio debe ser del mismo negocio — RN-04, CA-20 |
| client_name | varchar(120) | obligatorio — RN-03 |
| client_phone | varchar(16) | obligatorio; normalizado, 7–15 dígitos con `+` opcional — research §10 |
| starts_at | timestamp | obligatorio; minutos en 00/15/30/45 — RF-11, RF-17 |
| ends_at | timestamp | `starts_at + duration_minutes` del servicio al crearla; no cambia si luego se edita el servicio — RN-05, CA-40 |
| status | varchar(10) | `PENDING`, `CONFIRMED`, `REJECTED` |
| origin | varchar(10) | `REQUEST` (cliente final) o `MANUAL` (gestor) |
| status_token | varchar(43) | único; solo en `origin = REQUEST` — RF-34 |
| created_at | timestamp | |
| decided_at | timestamp | cuándo pasó a `CONFIRMED` o `REJECTED` |

Índice: `(business_id, status, starts_at)` para la agenda y el conteo del cupo.

### Estados

```text
REQUEST:  PENDING ──aprobar (reglas OK)──▶ CONFIRMED
          PENDING ──aprobar (reglas fallan)──▶ PENDING   (se informa el motivo)
          PENDING ──rechazar──▶ REJECTED
MANUAL:   (nace) CONFIRMED
```

`CONFIRMED` y `REJECTED` son finales. Aprobar una `CONFIRMED` no cambia nada (CA-27); aprobar o
rechazar una `REJECTED` responde 409 (CA-34).

### Reglas derivadas

- **Cupo** (RN-08): confirmadas del negocio con `starts_at` en `[hora:00, hora+1:00)` deben ser
  `< hourly_quota` antes de confirmar otra. Las `PENDING` y `REJECTED` no cuentan.
- **Disponibilidad** (RN-06, RN-07): ver research §5.
- **Agenda** (RF-02): un registro entra en el filtro `[from, to)` si `starts_at < to` y
  `ends_at > from`.

## password_reset_token — `PasswordResetToken`

| Campo | Tipo | Reglas |
|-------|------|--------|
| user_id | FK app_user | obligatorio |
| token_hash | char(64) | SHA-256 del token; único |
| expires_at | timestamp | creación + 1 h — RF-36 |
| used_at | timestamp | nulo hasta usarse; un solo uso — CA-42 |
