# Data Model: Cuenta con teléfono validado y negocios después del registro

Cambios sobre el modelo de [V0](../001-capilo-booking-v0/data-model.md) y de la
[spec 002](../002-registration-otp/data-model.md). Migración nueva: `V3__account_phone_businesses.sql`.
Antes de cambiar el esquema, vacía todos los datos (research §6).

## AppUser (`app_user`), cambia

| Campo | Tipo | Reglas |
|-------|------|--------|
| `fullName` (`full_name`) | VARCHAR(120) | **Nuevo**. `NOT NULL`, se guarda sin espacios al inicio ni al final, `CHECK (length(full_name) BETWEEN 2 AND 120)`. Identifica al titular (spec, "Para qué sirve cada dato"). El administrador inicial se crea con "Administrador" |
| `phone` | VARCHAR(10) | **Nuevo**. `NOT NULL`, `UNIQUE`, `CHECK (phone ~ '^(809\|829\|849)[0-9]{7}$')`. Es el usuario con el que se ingresa (`@Username`). Se guarda sin espacios, guiones ni `+1` (research §9) |
| `email` | VARCHAR(254) | `NOT NULL`, en minúsculas. **Deja de ser `UNIQUE`**: pasa a un índice único parcial `WHERE phone_verified` (research §5). Deja de ser `@Username` |
| `documentType` (`document_type`) | VARCHAR(10) | **Nuevo**. `CHECK IN ('CEDULA','PASSPORT')`. `NULL` solo para el administrador (lo crea la configuración y no se registra): `CHECK (role = 'ADMIN' OR document_type IS NOT NULL)` |
| `documentNumber` (`document_number`) | VARCHAR(20) | **Nuevo**. Cédula: 11 dígitos. Pasaporte: 6 a 20 letras mayúsculas o números. `NULL` solo junto con `documentType`. Índice único parcial `(document_type, document_number) WHERE phone_verified` |
| `phoneVerified` (`phone_verified`) | BOOLEAN | **Nuevo**. `NOT NULL DEFAULT FALSE`. Solo las cuentas con `true` pueden ingresar (augmentor) |
| `emailVerified` (`email_verified`) | BOOLEAN | Cambia de significado: ya no bloquea el ingreso, solo indica "Validado" en el perfil. Valor por defecto `FALSE` |
| `passwordHash`, `role`, `blocked`, `createdAt` | — | Sin cambios |

**Reglas**:
- Activar la cuenta (confirmar `PHONE`) pone `phoneVerified = true`.
- En esa misma transacción se borran las cuentas pendientes con el mismo correo o documento.
- Si ya hay una cuenta activa con ese correo o documento, la confirmación falla con `409`.

## VerificationCode (`verification_code`), reemplaza a `email_verification_code`

| Campo | Tipo | Reglas |
|-------|------|--------|
| `id` | BIGSERIAL | |
| `userId` (`user_id`) | BIGINT | FK a `app_user` `ON DELETE CASCADE` |
| `purpose` | VARCHAR(20) | **Nuevo**. `CHECK IN ('PHONE','EMAIL','PASSWORD_RESET')` |
| `channel` | VARCHAR(10) | **Nuevo**. Por dónde salió: `CHECK IN ('WHATSAPP','SMS','EMAIL')` |
| `code` | VARCHAR(6) | `CHECK (code ~ '^[0-9]{6}$')`. Se guarda legible (aclaración de la spec 002) |
| `sentAt`, `expiresAt` | TIMESTAMP | Vence a los 15 minutos |
| `failedAttempts` (`failed_attempts`) | INTEGER | Entre 0 y 5 |
| `usedAt`, `voidedAt` | TIMESTAMP | Usado o anulado |

**Reglas**:
- Generar un código para una cuenta y un propósito anula los anteriores no anulados del **mismo
  propósito**.
- El reenvío exige que hayan pasado 60 s desde el último del mismo propósito.
- Canal de envío (research §1):
  - el primer código `PHONE` o `PASSWORD_RESET` va por `WHATSAPP`, o por `SMS` si WhatsApp falla
    al instante;
  - los reenvíos van por `SMS`;
  - los códigos `EMAIL` van por `EMAIL`.
- Índice: `(user_id, purpose)`.

## Business (`business`), cambia

| Campo | Tipo | Reglas |
|-------|------|--------|
| `address` | VARCHAR(200) | **Nuevo**. `NOT NULL`, `CHECK (length(trim(address)) > 0)` |
| `rnc` | VARCHAR(11) | **Nuevo**. `NULL` o `CHECK (rnc ~ '^([0-9]{9}\|[0-9]{11})$')` |
| `pendingVerification` (`pending_verification`) | — | **Se elimina**: los negocios solo los crean cuentas activas |
| `name`, `slug`, `hourlyQuota`, `createdAt` | — | Sin cambios |

## ServiceOffering (`service`), cambia

| Campo | Tipo | Reglas |
|-------|------|--------|
| `price` | NUMERIC(10,2) | **Ahora admite `NULL`** ("Precio a consultar"). Si hay valor: `CHECK (price >= 0)` |

## DefaultServices (constante del backend, no es tabla)

Lista ordenada de CA-09 (nombre y duración en minutos), sin precio. Se entrega en
`GET /businesses/default-services` y no se guarda en la base.

| Nombre | Minutos |
|--------|---------|
| Lavado de cabello | 15 |
| Lavado y secado con blower | 60 |
| Lavado, rolos y secado | 90 |
| Lavado, blower y plancha | 90 |
| Secado con blower | 45 |
| Planchado | 40 |
| Ondas con tenaza | 60 |
| Definición de rizos | 90 |
| Peinado sencillo | 30 |
| Peinado para eventos | 90 |
| Peinado de novia | 120 |

## Se elimina

- **Tabla `password_reset_token`**: la recuperación pasa a hacerse con `VerificationCode` de
  propósito `PASSWORD_RESET` (research §4).

## Estados de la cuenta

```text
(registro) ──► PENDIENTE (phoneVerified=false) ──código PHONE correcto──► ACTIVA (phoneVerified=true)
                   │  registro con el mismo teléfono: reemplaza datos y reenvía
                   │  otra cuenta activa usa su correo o documento: se borra
ACTIVA ──admin bloquea──► BLOQUEADA ──admin desbloquea──► ACTIVA
Correo: PENDIENTE DE VALIDAR (emailVerified=false) ──código EMAIL correcto──► VALIDADO
```
