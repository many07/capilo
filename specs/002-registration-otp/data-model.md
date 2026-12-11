# Data Model: Verificación del correo con código al registrarse

Amplía el modelo de [V0](../001-capilo-booking-v0/data-model.md). Migración:
`V2__email_verification.sql`. Fechas en hora local de `America/Santo_Domingo`
(`timestamp without time zone`), como en V0.

## Cambios en entidades existentes

### AppUser (`app_user`)

| Campo | Tipo | Reglas |
|-------|------|--------|
| `email_verified` | boolean | NOT NULL, DEFAULT `true` (cuentas existentes y admin quedan verificados, RF-10). El registro la crea en `false`; pasa a `true` al confirmar el código. Con `false` la cuenta no puede autenticarse (research §1) |

### Business (`business`)

| Campo | Tipo | Reglas |
|-------|------|--------|
| `pending_verification` | boolean | NOT NULL, DEFAULT `false`. El registro la crea en `true`; pasa a `false` cuando su gestor confirma el código. Con `true`: sin página pública (404) y oculto al administrador |

## Entidad nueva

### EmailVerificationCode (`email_verification_code`)

| Campo | Tipo | Reglas |
|-------|------|--------|
| `id` | bigint identity | PK |
| `user_id` | bigint | NOT NULL, FK → `app_user.id` ON DELETE CASCADE; índice |
| `code` | varchar(6) | NOT NULL; exactamente 6 dígitos (`CHECK (code ~ '^[0-9]{6}$')`); guardado legible (aclaración 2026-12-06) |
| `sent_at` | timestamp | NOT NULL; base de la espera de 60 s entre envíos |
| `expires_at` | timestamp | NOT NULL; `sent_at + 15 min` (RF-04) |
| `failed_attempts` | integer | NOT NULL, DEFAULT 0, `CHECK (failed_attempts BETWEEN 0 AND 5)` |
| `used_at` | timestamp | NULL; se llena al confirmar con éxito |
| `voided_at` | timestamp | NULL; se llena al enviar un código nuevo para la misma cuenta |

## Reglas derivadas

- **Código vigente** de una cuenta: el último por `sent_at` con `used_at`, `voided_at` NULL,
  `failed_attempts < 5` y `expires_at > ahora`. Como mucho hay uno: enviar uno nuevo anula los
  anteriores.
- **Confirmar** `(email, code)`:
  1. Normalizar el código (quitar espacios y guiones). Si no son 6 dígitos → 400 "El código debe
     tener 6 dígitos." (no cuenta como intento).
  2. Buscar la cuenta pendiente y su último código no anulado, con bloqueo de fila. Si no existe
     → 400 "El código no es correcto." (no revela si el correo existe).
  3. Si `used_at` no es NULL → "El código no es correcto."; si `failed_attempts = 5` → "Superaste
     los intentos permitidos. Pide un código nuevo."; si venció → "El código venció. Pide uno
     nuevo.".
  4. Si no coincide → `failed_attempts + 1`; si llega a 5, el mensaje es el de intentos
     superados; si no, "El código no es correcto.".
  5. Si coincide → `used_at = ahora`, `app_user.email_verified = true` y
     `business.pending_verification = false` en los negocios a los que la cuenta tiene acceso.
- **Reenviar**: solo si la cuenta está pendiente y `ahora − sent_at del último código ≥ 60 s`.

## Transiciones de estado

```text
Cuenta:   (registro) ──► PENDIENTE ──(código correcto)──► VERIFICADA
                          │  ▲
                          └──┘ re-registro / reenvío: nuevos datos o nuevo código

Código:   ENVIADO ──► USADO
             ├──► VENCIDO     (15 min)
             ├──► AGOTADO     (5 fallos)
             └──► ANULADO     (se envió uno nuevo)
```
