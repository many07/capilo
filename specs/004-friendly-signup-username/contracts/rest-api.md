# REST API Contract: Registro por pasos y nombre de usuario (cambios sobre la spec 003)

Base `/api`. Formato de errores: `{ "message", "field" }`. Lo que no aparece aquí sigue como en el
[contrato de la spec 003](../../003-account-signup-businesses/contracts/rest-api.md).

**Mensaje de formato del usuario** (`field: "username"`): "El usuario debe tener de 3 a 30
caracteres: letras, números, punto o guion bajo, y empezar con una letra."

## Registro (públicos, sin sesión)

| Método y ruta | Cuerpo | Respuesta | RF / CA |
|---------------|--------|-----------|---------|
| `POST /auth/register/check-identity` | `{ email, documentType, documentNumber }` | `204` si ambos están libres. `400` con los mensajes de formato de la spec 003 (`email`, `documentType`, `documentNumber`). `409 { field: "email", message: "Ya existe una cuenta con ese correo." }` o `409 { field: "documentNumber", message: "Ya existe una cuenta con ese documento." }` | RF-01, RF-02 · CA-01..CA-03 |
| `POST /auth/register/check-username` | `{ username }` | `204` si está libre. `400` con el mensaje de formato. `409 { field: "username", message: "Ese nombre de usuario ya está en uso." }` si lo tiene cualquier otra cuenta, activa o pendiente | RF-02, RF-04 · CA-04..CA-06 |
| `POST /auth/register` | `{ username, fullName, phone, email, documentType, documentNumber, password }` | **Cambia**: agrega `username`. `201 { phone, channel, pending: true }`. Todo `409` trae `field` (`phone`, `email`, `documentNumber` o `username`) | RF-03 · CA-07, CA-09, CA-10 |
| `POST /auth/verification/status` | **Cambia**: `{ login, password }` | `200 { pending: true, phone }` solo si la contraseña es correcta y la cuenta está pendiente; `401` en otro caso (research §6) | CA-14 |
| `POST /auth/login` (formulario) | **Cambia**: `login`, `password` | `login` es el usuario (cualquier mayúscula) o el teléfono (cualquier formato). `200` y cookie `capilo-session`, o `401` | RF-06, RF-07 · CA-11..CA-13 |

## Perfil y administración

| Método y ruta | Cambio |
|---------------|--------|
| `GET /me` | Agrega `username` |
| `GET /admin/managers`, `GET /admin/businesses` | Cada gestor agrega `username` |

## Negocios

| Método y ruta | Cuerpo | Respuesta | RF / CA |
|---------------|--------|-----------|---------|
| `POST /businesses` | **Cambia**: `{ name, address, rnc? }` | `201 { id, name, slug }`. Crea siempre los 11 servicios por defecto. Si llega `services`, se ignora | RF-08, RF-09 · CA-15..CA-18 |

## Se elimina

- `GET /businesses/default-services`.

## Frontend

| Ruta | Pantalla |
|------|----------|
| `/registro` | **Cambia**: tres pasos en el mismo cuadro `.auth-card`, que cambia de contenido, cada uno con "Paso N de 3", "Continuar" y, desde el paso 2, "Volver". Paso 3: "Enviar código" → `/confirmar-telefono` |
| `/ingresar` | **Cambia**: campo "Teléfono o usuario". Error: "Usuario, teléfono o contraseña incorrectos, o la cuenta está bloqueada." |
| `/negocios/nuevo` | **Cambia**: solo nombre, dirección y "RNC (opcional)", más una nota: "Te agregaremos los servicios más comunes; podrás cambiarlos en Servicios." |
| `/perfil`, barra superior, `/admin` | Muestran el usuario |
