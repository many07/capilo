# Research: Capilo V0

Decisiones técnicas tomadas para el plan. El stack (Quarkus, Angular, PostgreSQL) lo fijó el
usuario; aquí se resuelve cómo usarlo de la forma más simple.

## 1. Un solo despliegue: Quarkus sirve Angular

- **Decision**: Usar la extensión `quarkus-quinoa`, con `quarkus.quinoa.ui-dir=../frontend`. En
  producción el build de Maven compila Angular y lo sirve como estático; en `quarkus dev` arranca
  el servidor de desarrollo de Angular detrás de Quarkus. Las rutas de Angular (SPA) se resuelven
  con `quarkus.quinoa.enable-spa-routing=true`.
- **Rationale**: Mismo origen → la cookie de sesión funciona sin CORS ni `SameSite=None`; un solo
  artefacto que desplegar.
- **Alternatives considered**: Dos despliegues (API + hosting estático) — requiere CORS y cookies
  entre dominios. Copiar `dist/` a mano a `META-INF/resources` — funciona, pero es un paso manual
  propenso a olvidos.

## 2. Autenticación y sesión

- **Decision**: Autenticación por formulario de Quarkus (`quarkus.http.auth.form.enabled=true`)
  con cookie cifrada, y `quarkus-security-jpa` sobre la entidad `AppUser` (contraseña bcrypt, rol
  `ADMIN` o `MANAGER`). Login en `POST /api/auth/login` (`post-location` configurado, parámetros
  `email` y `password`); el frontend envía un formulario `application/x-www-form-urlencoded`.
  Respuestas 401 en vez de redirecciones (`landing-page`, `login-page` y `error-page` vacíos).
  La clave de cifrado de la cookie viene de la variable `CAPILO_SESSION_KEY`.
- **Rationale**: Es el mecanismo integrado más simple para una SPA del mismo origen; no hace falta
  emitir ni refrescar tokens.
- **Alternatives considered**: JWT propio (más código: emisión, expiración, almacenamiento en el
  navegador). OIDC/Keycloak (un servidor más que operar; exceso para V0).

## 3. Revocación y bloqueo "desde la siguiente operación" (RF-27, RF-33)

- **Decision**: La cookie solo prueba quién es el usuario. Un `SecurityIdentityAugmentor` lee
  `AppUser.blocked` de la BD en cada autenticación (login y cada petición con cookie) y, si está
  bloqueado, hace fallar la autenticación (401). Así el bloqueo impide iniciar sesión y corta la
  sesión abierta desde la siguiente petición (RF-33, CA-37). La consulta se hace con
  `AuthenticationRequestContext.runBlocking`. En el login el mensaje es genérico ("Correo o
  contraseña incorrectos, o la cuenta está bloqueada."), lo que además no revela qué cuentas
  existen. Cada endpoint de gestión bajo `/api/businesses/{businessId}/…` comprueba en la BD que
  exista la fila `business_access(businessId, userId)`.
- **Rationale**: Una consulta por clave primaria por petición es despreciable a esta escala y da
  revocación inmediata sin listas negras de sesiones.
- **Alternatives considered**: Un filtro de peticiones que responda 403 a los bloqueados (no
  impide el login en sí; queda como respaldo si el augmentor no pudiera fallar la autenticación).
  Poner permisos dentro de la cookie (no se revocan hasta que
  expira). Sesiones en servidor (más estado que mantener).

## 4. Cupo y confirmaciones simultáneas (RF-16, RN-12, CA-18, CA-27)

- **Decision**: Aprobar una solicitud y crear una reserva manual se hacen en una sola transacción
  que primero bloquea la fila del negocio (`SELECT … FOR UPDATE`, `LockModeType.PESSIMISTIC_WRITE`
  en Panache). Dentro del bloqueo: se relee el estado de la solicitud (solo `PENDING` puede
  aprobarse), se validan horario de atención y bloqueos, se cuentan las reservas `CONFIRMED` cuyo
  `starts_at` cae en la misma hora de reloj y se confirma si el conteo es menor que el cupo.
- **Rationale**: Serializa solo las confirmaciones de un mismo negocio; otros negocios no se
  afectan (CA-18). Aprobar dos veces la misma solicitud encuentra `CONFIRMED` y no hace nada más
  (CA-27).
- **Alternatives considered**: Bloqueo optimista con reintentos (más código). Restricción de
  exclusión en PostgreSQL (no expresa "N por hora"). Nivel SERIALIZABLE (obliga a reintentar).

## 5. Cálculo de disponibilidad (RF-06, RF-08, RF-11, CA-05, CA-09)

- **Decision**: Función pura en el backend: para una fecha y un servicio, recorre cada rango de
  atención de ese día de la semana en pasos de 15 minutos alineados al reloj; un inicio `t` es
  válido si `t + duración ≤ cierre`, `t` no es pasado, no hay bloqueo con
  `bloqueo.inicio < t + duración` y `bloqueo.fin > t` (bordes que se tocan son válidos), y las
  confirmadas que empiezan en la hora de `t` son menos que el cupo. La misma validación se reutiliza
  al enviar una solicitud, al crear una reserva manual y al aprobar.
- **Rationale**: Una sola regla en un solo lugar evita que la página pública y la aprobación
  discrepen. Fácil de probar con los ejemplos de los CA.
- **Alternatives considered**: Calcular en el frontend (duplicaría reglas y no es fiable).
  Pre-generar slots en una tabla (estado extra que hay que recalcular al cambiar horarios).

## 6. Fechas, horas y zona horaria

- **Decision**: Una sola zona horaria fija para toda la plataforma: `America/Santo_Domingo`
  (UTC−4), definida por el usuario. Va en `application.properties` como
  `capilo.timezone=America/Santo_Domingo`, no como variable de entorno. Las fechas de reservas y
  bloqueos se guardan como `timestamp without time zone` (hora local) y se manejan como
  `LocalDateTime`; los horarios de atención como `time` (`LocalTime`). "Ahora" (para descartar
  horarios pasados) se calcula siempre en esa zona, sin depender de la zona del servidor ni del
  navegador.
- **Rationale**: V0 apunta al mercado dominicano. República Dominicana no aplica horario de
  verano, así que no hay horas que se repitan o se salten: guardar hora local es exacto y evita
  conversiones.
- **Alternatives considered**: Zona por negocio (más campos y conversiones; no lo pide la spec).

## 7. Enlaces únicos (página pública y estado de solicitud)

- **Decision**: Cada negocio tiene un `slug` único generado del nombre (minúsculas, sin acentos,
  guiones; sufijo numérico si se repite): `/n/{slug}`. Cada solicitud tiene un `status_token` de
  128 bits aleatorios (`SecureRandom`, base64url): `/solicitud/{token}` (RF-34).
- **Rationale**: El slug es legible para compartir; el token no se puede adivinar.
- **Alternatives considered**: Usar el id numérico en la URL (enumerable: cualquiera vería
  solicitudes ajenas).

## 8. Restablecer contraseña (RF-36)

- **Decision**: `quarkus-mailer` vía SMTP configurado por variables de entorno
  (`QUARKUS_MAILER_HOST`, `…_USERNAME`, `…_PASSWORD`, `…_FROM`). Token aleatorio de 256 bits;
  en la BD solo se guarda su SHA-256, con `expires_at = ahora + 1 h` y `used_at`. La respuesta de
  la petición es siempre la misma, exista o no el correo. En desarrollo y pruebas,
  `quarkus.mailer.mock=true` (no envía; los correos se leen en el log o en `MockMailbox`).
- **Rationale**: Es lo mínimo seguro; el hash evita que una fuga de la BD permita usar los enlaces.
- **Alternatives considered**: Contraseña temporal enviada por correo (viaja en claro y queda
  válida). Proveedor de correo con SDK propio (más acoplamiento que SMTP).

## 9. Cuenta de administrador inicial

- **Decision**: Al arrancar, si no existe ningún `ADMIN`, se crea con `CAPILO_ADMIN_EMAIL` y
  `CAPILO_ADMIN_PASSWORD`. Si faltan esas variables, no se crea y se escribe un aviso en el log.
- **Rationale**: Cumple "no hay registro público de administradores" sin secretos en el código.

## 10. Validación del teléfono

- **Decision**: Se aceptan dígitos, espacios y un `+` inicial; tras quitar espacios deben quedar
  entre 7 y 15 dígitos. Se guarda normalizado (sin espacios). Validación en backend (fuente de
  verdad) y la misma regla en el formulario para avisar antes de enviar.

## 11. Mensajes de error en español

- **Decision**: Errores de la API con forma `{ "message": "…", "field": "…" }` (field opcional);
  `400` validación, `401` sin sesión, `403` sin permiso o bloqueado, `404` no existe o no
  pertenece al negocio, `409` horario no disponible / cupo agotado / estado no válido. Los mensajes
  se escriben en español en el backend y el frontend los muestra tal cual.
- **Rationale**: Un solo lugar para los textos de error; sin framework de i18n porque solo hay un
  idioma (Principio I).

## 12. Frontend y diseño responsive

- **Decision**: Angular con componentes standalone y signals, Reactive Forms, sin librería de
  componentes. CSS mobile-first con un solo punto de quiebre (`min-width: 768px`). Inputs nativos
  `type="date"` y `type="time"` (selector nativo en móvil). Los textos van directo en las
  plantillas, en español; `LOCALE_ID` `es-DO` para formatear fechas y precios (peso dominicano, `RD$`).
- **Rationale**: Menos dependencias y peso; los controles nativos ya son cómodos en celular.
- **Alternatives considered**: Angular Material (más peso y estilos que adaptar), `@angular/localize`
  (innecesario con un solo idioma).
