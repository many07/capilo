# Research: Verificación del correo con código al registrarse

No quedaron puntos "NEEDS CLARIFICATION" en el contexto técnico; estas son las decisiones de
diseño.

## 1. Cómo se bloquea el ingreso de una cuenta pendiente

- **Decision**: `UserLookup.activeUserId` devuelve `null` también cuando `email_verified = false`;
  el `BlockedAccountAugmentor` existente hace fallar la autenticación con 401, tanto en el login
  como en cualquier petición con cookie.
- **Rationale**: Es el mismo punto que ya rechaza cuentas bloqueadas (V0, research §3) y está
  probado; un solo lugar decide quién puede entrar.
- **Alternatives considered**: Dejar entrar con un rol "pendiente" y filtrar en cada endpoint
  (más superficie de error); comprobarlo solo en `/me` (las demás rutas quedarían abiertas).

## 2. Cómo muestra el login "Debes confirmar tu correo" sin revelar cuentas (CA-04, RF-07)

- **Decision**: El login sigue devolviendo 401 genérico. Ante un 401, la pantalla de ingreso llama
  a `POST /auth/verification/status` con el mismo correo y contraseña; responde `200
  {pending: true}` solo si la contraseña es correcta y la cuenta está pendiente, y 401 en
  cualquier otro caso.
- **Rationale**: El mecanismo de formulario de Quarkus no deja personalizar el cuerpo del 401.
  El endpoint exige la contraseña, así que no revela nada que el propio login no revele.
- **Alternatives considered**: Un manejador propio para fallos del form auth (frágil, depende de
  detalles internos); un mensaje distinto sin comprobar la contraseña (revelaría qué correos
  tienen cuenta).

## 3. Código: generación, guardado y comparación

- **Decision**: `SecureRandom.nextInt(1_000_000)` con ceros a la izquierda (`%06d`). Se guarda
  **legible** en `email_verification_code.code` en todos los entornos (aclaración 2026-12-06). La
  comparación usa `MessageDigest.isEqual` para no filtrar información por tiempos.
- **Rationale**: Lo pide la spec (RF-08) y simplifica la prueba automática: lee la fila y confirma
  por el camino normal.
- **Alternatives considered**: Guardar solo un hash (descartado en la aclaración).

## 4. Intentos, vencimiento y concurrencia

- **Decision**: Cada confirmación bloquea la fila del código vigente (`PESSIMISTIC_WRITE`), suma
  `failed_attempts` en cada fallo y lo anula al llegar a 5 (CA-09: el sexto intento falla aunque
  sea correcto). Vence a los 15 min (`expires_at`). Al usarse se marca `used_at`.
- **Rationale**: Sin el bloqueo, varias peticiones en paralelo podrían superar los 5 intentos;
  es el mismo patrón de bloqueo que V0 usa para las confirmaciones de reservas.
- **Alternatives considered**: Contador en memoria (se pierde al reiniciar y no escala).

## 5. Reenvío y espera de 60 s sin revelar cuentas

- **Decision**: `POST /auth/verification/resend {email}` responde siempre 202 con el mismo
  mensaje. Solo envía si existe una cuenta pendiente con ese correo y el último código se envió
  hace ≥ 60 s; al enviar, anula los códigos anteriores (`voided_at`). La pantalla del código
  cuenta los 60 s y muestra "Espera un momento antes de pedir otro código." (CA-07).
- **Rationale**: Mismo criterio que el restablecimiento de contraseña (CA-43 de V0): ninguna
  respuesta distingue si el correo existe.
- **Alternatives considered**: Responder 429 en el servidor (revelaría que existe una cuenta
  pendiente con ese correo).

## 6. Re-registro con un correo pendiente (aclaración 2026-12-06)

- **Decision**: `POST /auth/register` con un correo cuya cuenta está pendiente actualiza la
  contraseña, el nombre del negocio y su slug (regenerado), y envía un código nuevo siguiendo la
  regla de 60 s: si el último envío fue hace menos de 60 s, actualiza los datos pero conserva el
  código vigente y no envía otro correo.
- **Rationale**: Nadie queda trabado y no se puede abusar del registro para enviar correos en
  ráfaga.

## 7. Qué ve el resto del sistema mientras la cuenta está pendiente

- **Decision**: Columna `business.pending_verification`. La página pública devuelve 404 para esos
  negocios; el administrador no ve negocios pendientes ni gestores sin verificar, y no puede darles
  acceso (404 como si no existieran). Restablecer contraseña no envía nada a cuentas pendientes
  (mismo 202 genérico).
- **Rationale**: Una bandera explícita es más simple de leer que deducir el estado por joins en
  cada consulta pública.
- **Alternatives considered**: Crear el negocio solo al confirmar, guardando el nombre aparte
  (duplica datos y complica el re-registro).

## 8. Iniciar sesión tras confirmar (CA-02)

- **Decision**: El frontend guarda correo y contraseña del registro (o del login fallido) en un
  servicio **solo en memoria** (`PendingCredentialsService`); tras un `204` de confirmación llama
  al login normal y navega a la agenda. Si la página se recargó y ya no están, muestra "Tu cuenta
  está activa. Ingresa con tu correo y contraseña." y lleva a `/ingresar`.
- **Rationale**: Reutiliza el login existente sin crear sesiones desde el servidor; la contraseña
  nunca se guarda en el navegador (Principio V).
- **Alternatives considered**: Crear la cookie de sesión en el endpoint de confirmación (exige
  usar internos del mecanismo de formulario).

## 9. Correo y entornos (RF-08, US3)

- **Decision**: Mismo `Mailer` que el restablecimiento. `%dev` y `%test` ya usan
  `quarkus.mailer.mock=true`: en pruebas no sale ningún correo; en desarrollo además se registra
  en el log `[correo simulado] Código para <correo>: 123456`. Si el envío real falla, se responde
  "No pudimos enviar el código. Intenta de nuevo." y la cuenta queda pendiente (punto pendiente
  de bajo impacto de la aclaración).

## 10. Cuentas existentes (RF-10)

- **Decision**: `V2` agrega `app_user.email_verified boolean not null default true` y
  `business.pending_verification boolean not null default false`; las filas existentes quedan
  verificadas/publicadas sin pasos manuales. El registro crea las nuevas con los valores
  contrarios; `AdminBootstrap` no cambia (usa el valor por defecto).
