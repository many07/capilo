# REST API Contract: Cuenta con teléfono y negocios (cambios sobre V0 y la spec 002)

Base `/api`. El formato de errores es el de
[V0](../../001-capilo-booking-v0/contracts/rest-api.md): `{ "message", "field" }`.

En todos los cuerpos, el teléfono se acepta con espacios, guiones o `+1`; el backend lo normaliza
(research §9).

**Mensajes de código** (los mismos de la spec 002, con `field: "code"`):
- "El código debe tener 6 dígitos."
- "El código no es correcto."
- "El código venció. Pide uno nuevo."
- "Superaste los intentos permitidos. Pide un código nuevo."

## Cuenta (públicos, sin sesión)

| Método y ruta | Cuerpo | Respuesta | RF / CA |
|---------------|--------|-----------|---------|
| `POST /auth/register` | `{ fullName, phone, email, documentType: "CEDULA"\|"PASSPORT", documentNumber, password }` | `201 { phone, channel: "WHATSAPP"\|"SMS", pending: true }`. Ver detalle abajo | RF-01..RF-04, RF-07 · CA-01, CA-03, CA-04 |
| `POST /auth/verification/confirm` | `{ phone, code }` | `204`: cuenta activa. `400`: mensajes de código. `409`: "Ya existe una cuenta con ese correo." o "…con ese documento." si otra cuenta lo activó antes (research §5) | RF-04, RF-05 · CA-02, CA-07 |
| `POST /auth/verification/resend` | `{ phone }` | Siempre `202 { message: "Si hay una cuenta pendiente con ese teléfono, te enviamos un código nuevo por SMS." }`. Solo envía a cuentas pendientes, si pasaron ≥ 60 s; siempre por SMS | RF-05 · CA-07 |
| `POST /auth/verification/status` | `{ phone, password }` | `200 { pending: true }` solo si la contraseña es correcta y la cuenta está pendiente; `401` en cualquier otro caso | RF-06 · CA-05 |
| `POST /auth/login` (formulario) | `phone`, `password` (`application/x-www-form-urlencoded`) | `200` y cookie `capilo-session`. `401` si los datos son incorrectos, la cuenta está pendiente o bloqueada | RF-08 · CA-06 |
| `POST /auth/password-reset` | `{ phone }` | Siempre `202 { message: "Si hay una cuenta con ese teléfono, te enviamos un código." }`. Envía un código `PASSWORD_RESET` solo a cuentas activas y no bloqueadas, si pasaron ≥ 60 s | RF-12 · CA-23 |
| `POST /auth/password-reset/confirm` | `{ phone, code, newPassword }` | `204`: contraseña cambiada y códigos anulados. `400`: mensajes de código, o `field: "newPassword"` "La contraseña debe tener al menos 8 caracteres." | RF-12 · CA-23 |

**Detalle de `POST /auth/register`**:
- **Errores de formato** (`400`, con `field`):
  - `fullName`: "Escribe tu nombre completo." (vacío, menos de 2 o más de 120 caracteres tras quitar los espacios al inicio y al final)
  - `phone`: "Escribe un teléfono dominicano de 10 dígitos (809, 829 u 849)."
  - `email`: "Ingresa un correo válido."
  - `documentNumber`: "La cédula debe tener 11 dígitos." o "El pasaporte debe tener de 6 a 20 letras o números."
  - `password`: "La contraseña debe tener al menos 8 caracteres."
- **Datos ya usados por una cuenta activa** (`409`):
  - "Ya existe una cuenta con ese teléfono."
  - "Ya existe una cuenta con ese correo."
  - "Ya existe una cuenta con ese documento."
- **Teléfono de una cuenta pendiente**: reemplaza sus datos (nombre, correo, documento y contraseña) y envía un código nuevo (por SMS) si
  pasaron ≥ 60 s. Responde `201` igual que un registro nuevo.
- **Si no se puede enviar**: `503` "No pudimos enviar el código. Intenta de nuevo."

## Perfil (con sesión de gestor)

| Método y ruta | Cuerpo | Respuesta | RF / CA |
|---------------|--------|-----------|---------|
| `GET /me` | — | `200 { fullName, phone, email, emailVerified, documentType, documentNumber, role, businesses: [{ id, name, slug }] }` (**cambia**: antes solo `{ email, role, businesses }`) | RF-10, RF-16 · CA-08, CA-14, CA-17 |
| `POST /me/email-verification` | — | `202 { message: "Te enviamos un código a <correo>." }`. `409` "Tu correo ya está validado." `429` "Espera un momento antes de pedir otro código." si no pasaron 60 s. `503` si no se pudo enviar | RF-11 · CA-18, CA-19 |
| `POST /me/email-verification/confirm` | `{ code }` | `204`: correo validado. `400`: mensajes de código | RF-11 · CA-18, CA-19 |

## Negocios (con sesión de gestor)

| Método y ruta | Cuerpo | Respuesta | RF / CA |
|---------------|--------|-----------|---------|
| `GET /businesses/default-services` | — | `200 [{ name, durationMinutes }]`: los 11 de CA-09, en orden | RF-14 · CA-09 |
| `POST /businesses` | `{ name, address, rnc?, services: [{ name, durationMinutes, price? }] }` | `201 { id, name, slug }`. Crea negocio, servicios activos y acceso del creador en una transacción. `400` con `field`: `name`, `address`, `rnc` ("El RNC debe tener 9 u 11 dígitos.") o `services[i].name` / `services[i].durationMinutes` / `services[i].price` | RF-13, RF-15 · CA-10..CA-13, CA-20 |

## Endpoints que cambian

| Método y ruta | Cambio |
|---------------|--------|
| `POST/PUT /businesses/{id}/services[/{serviceId}]` | `price` puede ser `null` (RF-17) |
| `GET /public/businesses/{slug}` | `services[].price` puede ser `null` |
| `GET /admin/managers`, `GET /admin/businesses` | Los gestores se muestran con `fullName`, `phone` y `email`; solo se listan cuentas activas (`phoneVerified`) |
| `POST /auth/password-reset/confirm` | Antes recibía `{ token, newPassword }`; ahora `{ phone, code, newPassword }` |

## Endpoints que se eliminan

- `POST /auth/register` ya no recibe `businessName` ni crea negocios.
- Desaparece el negocio pendiente y todo filtro por `pendingVerification` en las rutas públicas y
  de administración.

## Frontend

| Ruta | Pantalla |
|------|----------|
| `/registro` | **Cambia**: campos teléfono, correo, documento (selector Cédula/Pasaporte y número) y contraseña con Mostrar. Tras `201` va a `/confirmar-telefono?telefono=…&canal=…` |
| `/confirmar-telefono` | **Nueva** (reemplaza `/confirmar-correo`): "Te enviamos un código de 6 dígitos por WhatsApp (o SMS) al 809-555-1234. Escríbelo para activar tu cuenta." Botón "Enviar un código nuevo por SMS" (espera de 60 s) |
| `/ingresar` | **Cambia**: campo "Teléfono" en lugar de "Correo"; si está pendiente: "Debes confirmar tu teléfono antes de ingresar." Sin negocios va a `/negocios/nuevo` |
| `/olvide-contrasena` | **Cambia**: paso 1, teléfono; paso 2, código y contraseña nueva. Se elimina `/nueva-contrasena` |
| `/negocios/nuevo` | **Nueva**: "Agrega tu negocio". Nombre, dirección, RNC (opcional) y lista editable de servicios cargada desde `default-services` (nombre, duración, precio opcional, Quitar, "Agregar servicio") |
| `/negocios` | **Nueva**: "Mis negocios", con la lista para entrar a cada uno y "Agregar negocio" |
| `/perfil` | **Nueva**: "Mi perfil", con teléfono, documento y correo ("Validado" o "Pendiente de validar"). "Validar correo" envía el código y muestra la casilla para escribirlo |
| Barra superior | Con sesión de gestor: enlaces "Mis negocios" y "Mi perfil" |
| `/gestion/:id/servicios` y `/n/:slug` | El precio es opcional. Sin precio se muestra "Precio a consultar" |
