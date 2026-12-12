# Research: Registro por pasos y nombre de usuario

Decisiones técnicas del plan [plan.md](plan.md). Cada una indica qué se eligió, por qué y qué se
descartó.

## §1 Ingresar con usuario o teléfono: un proveedor de identidad propio

**Problema**: Security JPA toma como usuario una sola columna (`@Username`, hoy `phone`). El
ingreso debe aceptar el teléfono o el usuario.

**Decisión**: se quita Security JPA y se agrega `AccountIdentityProvider`, que implementa los dos
proveedores que la autenticación por formulario necesita:

1. **`UsernamePasswordAuthenticationRequest`** (el formulario de ingreso):
   - Si lo escrito es un teléfono dominicano (`DominicanPhone.normalize`), busca por teléfono; si
     no, por `username` en minúsculas. Ambos son únicos entre todas las cuentas, así que la
     búsqueda da como máximo una cuenta, activa o pendiente (§3).
   - Compara la contraseña con `BcryptUtil.matches`, el mismo hash bcrypt de hoy.
   - Si no coincide o la cuenta no existe, lanza `AuthenticationFailedException`.
   - Devuelve una identidad con principal = **teléfono** y el rol de la cuenta.
2. **`TrustedAuthenticationRequest`** (cada petición con la cookie de sesión): busca por el
   teléfono guardado en la cookie y reconstruye la identidad con su rol.

El principal sigue siendo el teléfono, así que `BlockedAccountAugmentor` y `UserLookup` no
cambian: siguen rechazando cuentas bloqueadas o pendientes en cada petición.

- Formulario: `quarkus.http.auth.form.username-parameter=login`.
- Dependencia: `quarkus-security-jpa` se cambia por `quarkus-elytron-security-common`, que ya
  venía dentro y contiene `BcryptUtil`. Si al compilar falta el núcleo de seguridad, se agrega
  `quarkus-security`, que también ya está en el árbol de dependencias.
- Bonus: como el proveedor normaliza el teléfono, "809-555-1234" funciona también desde la API
  (en la spec 003 solo lo normalizaba la pantalla).

**Alternativas descartadas**:
- **Dos proveedores para el mismo tipo de petición** (Security JPA más uno propio): Quarkus no
  documenta cómo los encadena cuando el primero falla. Depender de eso es frágil.
- **Un endpoint que traduzca el usuario a teléfono antes de ingresar**: revelaría el teléfono de
  cualquier usuario.
- **Una columna calculada que contenga ambos**: no existe una forma de que una columna valga dos
  cosas a la vez.

## §2 Registro en tres pasos sin guardar nada hasta el final

**Decisión**:
- `/registro` es un componente con una señal `step` (1, 2 o 3). Recargar la página reinicia el
  componente en el paso 1, que cumple el caso límite "abrir el paso 2 o 3 directamente".
- **Paso 1**: `POST /auth/register/check-identity { email, documentType, documentNumber }`.
- **Paso 2**: `POST /auth/register/check-username { username }`.
- Ambos validan el formato con los mismos mensajes que el registro. Responden `204` si está libre
  y `409 { message, field }` si ya está en uso: el correo o el documento, por una cuenta activa;
  el usuario, por cualquier cuenta (§3).
- **Paso 3**: `POST /auth/register` con todos los datos. Si algo ya está en uso, el `409` trae
  `field` (`email`, `documentNumber`, `username` o `phone`). La pantalla vuelve al paso que
  contiene ese campo y muestra el mensaje junto a él (CA-09).
- `ApiExceptions.BusinessRule` gana un `field` opcional; el mapeador ya escribe `{ message, field }`.
- Los datos viven en el componente; la contraseña se borra al volver de paso (CA-08).

**Alternativas descartadas**:
- Tres rutas (`/registro/1`, `/2`, `/3`) con los datos en un servicio: más código y la misma
  pérdida al recargar.
- Crear la cuenta pendiente en el paso 1 y completarla después: guarda datos que la persona
  quizás no termine de dar (Principio V) y deja cuentas a medias.

## §3 Reglas del nombre de usuario

- Se quitan los espacios de los extremos y se pasa a minúsculas.
- Debe cumplir `^[a-z][a-z0-9._]{2,29}$`: de 3 a 30 caracteres y empieza con letra.
- Índice único **completo** sobre `username`, sin `WHERE`: el usuario es único entre todas las
  cuentas, activas o pendientes (aclaración del 2026-12-11). A diferencia del correo y el
  documento, no hay dos cuentas con el mismo usuario.
- Consecuencia: teléfono y usuario identifican, cada uno, una sola cuenta. El ingreso y
  `/auth/verification/status` encuentran siempre como máximo una cuenta (§1, §6).
- Al confirmar el teléfono no hace falta comprobar el usuario: nadie más puede tenerlo.
- Registrarse de nuevo con el teléfono de una cuenta pendiente reemplaza su usuario; el nuevo
  usuario no puede ser el de otra cuenta.
- Un usuario tomado por una cuenta pendiente abandonada queda ocupado. No se agrega un
  vencimiento de cuentas pendientes (Principio III).
- Si el usuario no está disponible: `409 { field: "username", message: "Ese nombre de usuario ya
  está en uso." }`.

## §4 Negocio siempre con los servicios por defecto

- `POST /businesses { name, address, rnc? }` crea el negocio, los 11 servicios de
  `DefaultServices` (sin precio, activos) y el acceso del creador en una transacción.
- Se elimina `DefaultServicesResource` (`GET /businesses/default-services`): ya nadie lo usa
  (Principio III).
- Si el cuerpo trae `services`, se ignora.

## §5 Datos anteriores: se vacía la base otra vez

- `V4__username.sql` empieza con `TRUNCATE … RESTART IDENTITY CASCADE` y agrega `username NOT NULL`.
- No hay producción. Así no hay que inventar usuarios para las cuentas de prueba.
- El administrador se recrea al arrancar con el usuario fijo `admin` (constante en
  `AdminBootstrap`; no necesita variable nueva).

## §6 Ingreso de una cuenta pendiente

- La pantalla de ingreso necesita el teléfono para llevar a `/confirmar-telefono`, pero la persona
  pudo escribir su usuario.
- Decisión: `POST /auth/verification/status` recibe `{ login, password }` y responde
  `{ pending: true, phone }` solo con la contraseña correcta. No revela nada que la persona no
  sepa ya.
