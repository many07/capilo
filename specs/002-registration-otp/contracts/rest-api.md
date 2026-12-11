# REST API Contract: Verificación del correo (cambios sobre V0)

Base `/api`; formato de errores igual que en
[V0](../../001-capilo-booking-v0/contracts/rest-api.md): `{ "message", "field" }`.

## Endpoints nuevos (públicos, sin sesión)

| Método y ruta | Cuerpo | Respuesta | RF / CA |
|---------------|--------|-----------|---------|
| `POST /auth/verification/confirm` | `{ email, code }` | `204` cuenta y negocio activos. `400` con `field: "code"` y uno de: "El código debe tener 6 dígitos." · "El código no es correcto." · "El código venció. Pide uno nuevo." · "Superaste los intentos permitidos. Pide un código nuevo." | RF-02, RF-04 · CA-02, CA-03, CA-08, CA-09 |
| `POST /auth/verification/resend` | `{ email }` | Siempre `202 { message: "Si hay una cuenta pendiente con ese correo, te enviamos un código nuevo." }`. Envía solo si la cuenta está pendiente y pasaron ≥ 60 s; anula el código anterior | RF-05 · CA-06, CA-07 |
| `POST /auth/verification/status` | `{ email, password }` | `200 { pending: true }` solo si la contraseña es correcta y la cuenta está pendiente; `401` en cualquier otro caso | RF-07 · CA-04 |

## Endpoints que cambian

| Método y ruta | Cambio |
|---------------|--------|
| `POST /auth/register` | Respuesta `201 { email, pending: true }` (ya no `{ businessId, slug }`). Crea cuenta y negocio pendientes y envía el código. Si el correo pertenece a una cuenta **pendiente**: actualiza contraseña, nombre y slug del negocio, y envía un código nuevo si pasaron ≥ 60 s (`201` igual). Si pertenece a una cuenta **verificada**: `409` "Ya existe una cuenta con ese correo." (sin cambios). Si el correo no se puede enviar: `503` "No pudimos enviar el código. Intenta de nuevo." |
| `POST /auth/login` | Una cuenta pendiente recibe `401`, igual que una contraseña incorrecta (RF-03) |
| `GET /me` y rutas de gestor | `401` para cuentas pendientes (no pueden tener sesión) |
| `POST /auth/password-reset` | Sigue devolviendo siempre `202`; no envía enlace a cuentas pendientes |
| `GET /public/businesses/{slug}` y `/availability`, `POST …/requests` | `404` si el negocio está pendiente (RF-03, CA-05) |
| `GET /admin/businesses`, `GET /admin/managers` | Omiten negocios pendientes y gestores sin verificar (CA-05) |
| `PUT /admin/businesses/{id}/managers/{userId}` | `404` si el gestor o el negocio están pendientes |

## Frontend

| Ruta | Pantalla |
|------|----------|
| `/confirmar-correo` | Nueva. Muestra "Te enviamos un código de 6 dígitos a <correo>. Escríbelo para activar tu cuenta.", casilla del código (`inputmode="numeric"`, `autocomplete="one-time-code"`), botón "Confirmar" y "Enviar un código nuevo" (desactivado 60 s). Recibe el correo por `?correo=` |
| `/registro` | Tras `201` navega a `/confirmar-correo?correo=<correo>` |
| `/ingresar` | Ante `401`, consulta `status`; si `pending`, muestra "Debes confirmar tu correo antes de ingresar." con el botón "Enviar un código nuevo", que reenvía y lleva a `/confirmar-correo` |

## Correo

- **Asunto**: "Capilo: tu código de verificación"
- **Cuerpo**: "Hola:\n\nTu código para activar tu cuenta de Capilo es: 123456\n\nVence en 15
  minutos. Si no creaste una cuenta, ignora este correo."
