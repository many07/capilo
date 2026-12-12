# Research: Cuenta con teléfono validado y negocios después del registro

Decisiones técnicas del plan [plan.md](plan.md). Cada una indica qué se eligió, por qué y qué se
descartó.

## §1 Envío de códigos al teléfono: Twilio, WhatsApp primero y SMS de respaldo

**Decisión**: El usuario pidió usar una cuenta de Twilio (aún por asignar), enviar el código por
WhatsApp y, si falla, por SMS. El backend llama directamente a la API REST de Twilio
(`POST /2010-04-01/Accounts/{AccountSid}/Messages.json`) con el `HttpClient` del JDK:

1. **WhatsApp**: `To=whatsapp:+1XXXXXXXXXX` y `From=whatsapp:<número del remitente>`.
   - El primer mensaje de una empresa a un usuario de WhatsApp solo puede usar una **plantilla
     aprobada por Meta**. Se usa una plantilla de categoría *Authentication* registrada en Twilio
     (Content API).
   - Se envían `ContentSid=<plantilla>` y `ContentVariables={"1":"123456"}`.
2. **SMS de respaldo**: si la llamada a WhatsApp falla (error HTTP o excepción), se envía
   `To=+1XXXXXXXXXX`, `From=<número SMS>` y `Body="Tu código de Capilo es 123456. Vence en 15 minutos."`.
3. **Si ambos fallan**: `503` "No pudimos enviar el código. Intenta de nuevo." y la transacción se
   revierte, igual que con el correo en la spec 002.

**Fallos que Twilio informa después**: una parte de los fallos de WhatsApp llega más tarde, por
ejemplo cuando el número no tiene WhatsApp (error 63003). Twilio acepta el envío (`201`) y lo
marca como fallido después. Detectarlo exigiría recibir *status callbacks* en una dirección
pública. En su lugar, se usa una regla simple:

- el **primer** código de cada cuenta y propósito va por WhatsApp (con SMS si WhatsApp falla al
  instante);
- **cada reenvío** ("Enviar un código nuevo", permitido cada 60 s) va **directo por SMS**.

Así, quien no recibió el WhatsApp tiene el SMS con un solo toque. La pantalla dice por qué canal se
envió cada código.

**Credenciales**: solo variables de entorno, nunca en el código (Principio V):

| Variable | Uso |
|----------|-----|
| `CAPILO_TWILIO_ACCOUNT_SID` | Cuenta de Twilio |
| `CAPILO_TWILIO_AUTH_TOKEN` | Clave de la cuenta |
| `CAPILO_TWILIO_WHATSAPP_FROM` | Remitente de WhatsApp, p. ej. `+18095550000` |
| `CAPILO_TWILIO_WHATSAPP_TEMPLATE_SID` | `HX…` de la plantilla aprobada |
| `CAPILO_TWILIO_SMS_FROM` | Remitente de SMS |

**Desarrollo y pruebas**:
- En `%dev` y `%test`, `capilo.phone-messages.mock=true`: no se llama a Twilio.
- En desarrollo se escribe `[mensaje simulado] Código para 8095551234: 123456` en el log, como el
  correo simulado.
- En pruebas, el código se lee de la base de datos (RF-18).

**Alternativas descartadas**:
- **SDK oficial `twilio-java`**: agrega una dependencia grande para dos llamadas HTTP (Principio I).
- **Twilio Verify**: genera y valida sus propios códigos. Capilo no podría guardarlos ni leerlos en
  las pruebas (RF-18) y las reglas de 15 min y 5 intentos quedarían en Twilio, distintas de las del
  correo. Además cobra por verificación.
- ***Status callbacks* para reintentar por SMS automáticamente**: requiere una URL pública,
  validar la firma de Twilio y un proceso en segundo plano. La regla del reenvío por SMS cubre el
  caso con mucho menos.

**Antes de producción** (no bloquea el desarrollo):
- la cuenta de Twilio;
- un remitente de WhatsApp aprobado;
- la plantilla *Authentication* aprobada;
- un número para SMS a República Dominicana.

## §2 Ingreso con teléfono: el teléfono pasa a ser el usuario de Security JPA

**Decisión**:
- `@Username` se mueve de `AppUser.email` a `AppUser.phone`, guardado como 10 dígitos.
- El formulario de ingreso envía `phone` y `password`
  (`quarkus.http.auth.form.username-parameter=phone`).
- El frontend normaliza el teléfono antes de enviarlo.
- El backend también lo normaliza en `UserLookup`, para que "809-555-1234" y "8095551234" sean el
  mismo usuario.

Se mantiene el mismo `SecurityIdentityAugmentor`: ahora exige `!blocked && phoneVerified`.

**Alternativas descartadas**: un mecanismo de autenticación propio. Security JPA ya resuelve la
contraseña, la cookie y los roles.

## §3 Un solo código de verificación con propósito

**Decisión**: la tabla `email_verification_code` de la spec 002 se convierte en
`verification_code`, con una columna `purpose`:

- `PHONE`: confirmar la cuenta;
- `EMAIL`: validar el correo desde el perfil;
- `PASSWORD_RESET`: recuperar la contraseña.

Las reglas (15 min, 5 intentos, 60 s, el nuevo anula los anteriores) se aplican por cuenta y
propósito, con el mismo código de la spec 002 generalizado (`VerificationCodeService`). El envío
se separa por canal: correo (`Mailer`) para `EMAIL`, y teléfono (`PhoneMessenger`, §1) para
`PHONE` y `PASSWORD_RESET`.

**Alternativas descartadas**: tablas separadas por propósito, que duplican la lógica.

## §4 Recuperar la contraseña por código al teléfono

**Decisión**:
- `POST /auth/password-reset { phone }` responde siempre `202` con el mismo mensaje. Envía un
  código `PASSWORD_RESET` solo a cuentas activas, no bloqueadas, con el teléfono confirmado y si
  pasaron 60 s desde el anterior.
- `POST /auth/password-reset/confirm { phone, code, newPassword }` valida el código con las mismas
  reglas y cambia la contraseña.
- Se elimina la tabla `password_reset_token` y la pantalla `/nueva-contrasena`. El enlace por
  correo se reemplaza (aclaración del 2026-12-11).

**Alternativas descartadas**: mantener los dos caminos, que duplica el trabajo y las pruebas.

## §5 Unicidad de teléfono, correo y documento

**Decisión**:
- **Teléfono**: `UNIQUE` simple. Una cuenta pendiente con ese teléfono se **reutiliza** al
  registrarse de nuevo (RF-07), así que nunca hay dos filas con el mismo teléfono.
- **Correo y documento**: índices únicos **parciales** `WHERE phone_verified`. Solo chocan entre
  cuentas activas (RF-03).
- **Al confirmar el teléfono**, en la misma transacción:
  - se borran las cuentas pendientes que tengan el mismo correo o documento (caso límite de la
    spec);
  - si ya existe una cuenta activa con ese correo o documento, la confirmación devuelve `409`
    con el mensaje de RF-03, porque alguien lo confirmó primero.
- **El documento** se identifica por tipo y número (`CEDULA` + 11 dígitos, o `PASSPORT` +
  alfanumérico en mayúsculas).

**Alternativas descartadas**:
- Unicidad estricta sobre todas las cuentas: una cuenta pendiente con un correo mal escrito
  bloquearía al dueño real.

## §6 Datos anteriores: se vacía la base (aclaración del 2026-12-11)

**Decisión**:
- La migración `V3__account_phone_businesses.sql` empieza con `TRUNCATE … CASCADE` de todas las
  tablas de datos y después cambia el esquema.
- No hay producción, así que no se pierde nada real. Así las columnas nuevas pueden ser
  `NOT NULL` sin valores inventados.
- El administrador se vuelve a crear al arrancar, desde las variables de entorno, ahora con
  `CAPILO_ADMIN_PHONE` además de correo y contraseña.

**Alternativas descartadas**: convertir las cuentas anteriores, que se descartó en la aclaración.

## §7 Negocio y servicios en un solo paso

**Decisión**:
- `POST /businesses { name, address, rnc?, services: [{ name, durationMinutes, price? }] }` crea
  el negocio, sus servicios y el acceso del creador en **una transacción** (RF-15).
- La lista por defecto vive en el backend (`DefaultServices`) y el formulario la pide a
  `GET /businesses/default-services` al abrirse. Así hay una sola fuente y las pruebas pueden
  verificar CA-09.
- Se elimina `business.pending_verification`: los negocios ya solo los crean cuentas activas.

**Alternativas descartadas**:
- Una constante en el frontend: el backend no podría probar CA-09.
- Crear el negocio y luego cada servicio por separado: si falla a la mitad, el negocio queda con
  servicios incompletos.

## §8 Precio opcional

**Decisión**:
- `service.price` admite `NULL`. La API acepta `price: null` y, si viene, exige que sea ≥ 0 con
  dos decimales como hoy.
- El frontend muestra "Precio a consultar" cuando falta, tanto en la página pública como en la
  lista de servicios del gestor.
- El precio 0 se sigue mostrando "Gratis", como hoy.

## §9 Validaciones de formato

- **Nombre completo**: se quitan los espacios de los extremos; debe quedar de 2 a 120 caracteres.
  Mismo patrón que la dirección; no se valida su forma (letras, apellidos).
- **Teléfono**: se quitan espacios, guiones, puntos, paréntesis y un prefijo `+1` o `1` si el
  resultado tiene 11 dígitos. Debe quedar `^(809|829|849)\d{7}$`. La utilidad actual
  `PhoneNumbers` (7 a 15 dígitos) se mantiene para el teléfono de los clientes finales en las
  reservas, porque esa regla no cambia. Se agrega `DominicanPhone` para las cuentas.
- **Cédula**: se quitan espacios y guiones; debe quedar `^\d{11}$`.
- **Pasaporte**: se quitan espacios y se pasa a mayúsculas; debe quedar `^[A-Z0-9]{6,20}$`.
- **RNC**: se quitan espacios y guiones; debe quedar vacío, `^\d{9}$` o `^\d{11}$`.
- **Dirección**: de 1 a 200 caracteres sin contar los espacios de los extremos.
- **Nombre del negocio**: igual que hoy, de 1 a 120 caracteres.

## §10 Pantallas y navegación

- **Pantallas en cuadro centrado** (estilo `.auth-card`):
  - registro (`/registro`);
  - confirmar teléfono (`/confirmar-telefono`, reemplaza `/confirmar-correo`);
  - ingreso;
  - recuperar contraseña (`/olvide-contrasena`, en dos pasos: teléfono, y luego código más
    contraseña nueva);
  - "Agrega tu negocio" (`/negocios/nuevo`).
- **Pantallas dentro de la app**: "Mis negocios" (`/negocios`) y "Mi perfil" (`/perfil`).
- **"Agrega tu negocio" en celular**: la lista de servicios es editable y apilada (nombre arriba;
  duración, precio y "Quitar" abajo) para que quepa sin desplazamiento horizontal.
- **Barra superior**: con sesión de gestor muestra "Mis negocios" y "Mi perfil".
- **Al ingresar**: sin negocios se va a `/negocios/nuevo`; con negocios, al primero.
