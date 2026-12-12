# Feature Specification: Registro por pasos y nombre de usuario

**Feature Branch**: `004-friendly-signup-username`

**Created**: 2026-12-11

**Status**: Draft

**Input**: User description: "Es necesario modificar el flujo de registro para que sea más amigable, también quisiera que se agregue un username a la cuenta. Para el flujo de registro quisiera que primero aparezca una pantalla donde el usuario ingresaría solamente su correo electrónico y su cédula, aquí se evaluaría si ambos están disponibles antes de pasar a la siguiente página, luego pasaría a otra donde el usuario ingresaría sus datos username, nombre completo y contraseña, aquí evaluaría si el username está disponible, y luego le solicitaría en una pantalla que ingrese su número de teléfono para hacer la validación. Para el registro del negocio vamos a quitar la parte de los servicios en el registro, vamos a dejar los que tiene por defecto agregados sin que el usuario los modifique, luego el usuario podrá modificarlos dentro de la cuenta"

Cambia el registro y el alta de negocios de la [spec 003](../003-account-signup-businesses/spec.md).
Lo que esta spec no menciona sigue igual que en la 003: el código de 6 dígitos al teléfono, sus
reglas, la recuperación de contraseña, "Mis negocios" y "Mi perfil".

## Clarifications

### Session 2026-12-11

- Q: ¿Para qué sirve el nombre de usuario? → A: Para ingresar. En la pantalla de ingreso se escribe el usuario **o** el teléfono, más la contraseña.
- Q: La primera pantalla pide correo y cédula; ¿se deja de aceptar el pasaporte? → A: No. Se mantiene el selector Cédula/Pasaporte de la spec 003.
- Q: ¿El usuario de una cuenta pendiente (sin teléfono confirmado) cuenta como ocupado? → A: Sí. El usuario es único entre **todas** las cuentas, activas o pendientes.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Crear la cuenta en tres pasos cortos (Priority: P1)

La persona pulsa "Crear cuenta" y llena el registro en tres pantallas, cada una con pocos campos:

1. **Correo y documento**: escribe su correo, elige cédula o pasaporte y escribe el número. Al
   pulsar "Continuar", la app comprueba que ninguno de los dos pertenezca ya a otra cuenta. Si
   alguno está en uso, se lo dice ahí mismo y no avanza.
2. **Tus datos**: escribe un nombre de usuario, su nombre completo y una contraseña. Al pulsar
   "Continuar", la app comprueba que el nombre de usuario esté libre.
3. **Tu teléfono**: escribe su teléfono y pulsa "Enviar código". Recibe el código de 6 dígitos y
   lo confirma en la pantalla de la spec 003.

En cualquier paso puede volver al anterior sin perder lo que escribió.

**Why this priority**: Es la puerta de entrada. Un formulario largo de una sola vez obliga a
corregir varios errores al final; por pasos, cada problema se avisa en cuanto aparece.

**Independent Test**: Crear una cuenta recorriendo los tres pasos. Comprobar que un correo ya
registrado se rechaza en el paso 1 y un usuario ya tomado en el paso 2, sin llegar al teléfono.

**Acceptance Scenarios**:

1. **CA-01** — **Given** la pantalla "Crear cuenta" (paso 1), **When** la persona escriba un correo
   y un documento válidos que nadie usa y pulse "Continuar", **Then** pasará al paso 2.
2. **CA-02** — **Given** el paso 1, **When** el correo o el documento pertenezcan a una cuenta
   activa, **Then** no avanzará y verá "Ya existe una cuenta con ese correo." o "Ya existe una
   cuenta con ese documento." junto al campo.
3. **CA-03** — **Given** el paso 1, **When** el correo o el documento tengan un formato inválido,
   **Then** no avanzará y verá los mensajes de formato de la spec 003.
4. **CA-04** — **Given** el paso 2, **When** la persona escriba un usuario libre, un nombre
   completo y una contraseña válidos y pulse "Continuar", **Then** pasará al paso 3.
5. **CA-05** — **Given** el paso 2, **When** el usuario ya pertenezca a otra cuenta, activa o pendiente,
   **Then** no avanzará y verá "Ese nombre de usuario ya está en uso." junto al campo.
6. **CA-06** — **Given** el paso 2, **When** el usuario no cumpla las reglas (RF-04), el nombre
   completo esté vacío o la contraseña tenga menos de 8 caracteres, **Then** no avanzará y verá
   junto a cada campo qué corregir.
7. **CA-07** — **Given** el paso 3, **When** la persona escriba un teléfono dominicano válido y
   pulse "Enviar código", **Then** la cuenta quedará pendiente con todos los datos de los tres
   pasos y verá la pantalla para escribir el código, como en la spec 003.
8. **CA-08** — **Given** el paso 2 o el 3, **When** la persona pulse "Volver", **Then** verá el
   paso anterior con lo que ya había escrito, salvo la contraseña.
9. **CA-09** — **Given** el paso 3, **When** al enviar, otra persona haya activado entretanto una
   cuenta con ese correo o documento, o registrado una cuenta con ese usuario, **Then** no se creará la cuenta y la app llevará a
   la persona al paso donde está el dato en conflicto, con el mensaje correspondiente.
10. **CA-10** — **Given** el paso 3, **When** el teléfono pertenezca a una cuenta activa, **Then**
    verá "Ya existe una cuenta con ese teléfono." y no avanzará.

---

### User Story 2 - Ingresar con usuario o teléfono (Priority: P1)

En "Ingresar", el primer campo dice "Teléfono o usuario". La persona escribe cualquiera de los dos
y su contraseña.

**Why this priority**: El usuario es más fácil de recordar que el teléfono, y quien ya ingresa con
el teléfono no pierde esa forma.

**Independent Test**: Con una cuenta activa, ingresar una vez con el usuario y otra con el
teléfono, ambas con la misma contraseña.

**Acceptance Scenarios**:

1. **CA-11** — **Given** una cuenta activa, **When** la persona ingrese con su usuario (en
   mayúsculas o minúsculas) y su contraseña, **Then** entrará a la app.
2. **CA-12** — **Given** una cuenta activa, **When** ingrese con su teléfono y su contraseña,
   **Then** entrará a la app, como en la spec 003.
3. **CA-13** — **Given** la pantalla de ingreso, **When** el usuario o teléfono no exista o la
   contraseña sea incorrecta, **Then** verá "Usuario, teléfono o contraseña incorrectos, o la
   cuenta está bloqueada.".
4. **CA-14** — **Given** una cuenta pendiente de confirmar teléfono, **When** ingrese con su
   usuario o su teléfono y la contraseña correcta, **Then** verá "Debes confirmar tu teléfono
   antes de ingresar." y la opción de recibir un código nuevo, como en la spec 003.

---

### User Story 3 - Agregar un negocio sin editar servicios (Priority: P1)

"Agrega tu negocio" pide solo nombre, dirección y RNC (opcional). Al guardar, el negocio queda
creado con los 11 servicios por defecto de la spec 003. La persona los cambia, quita o agrega
después en Servicios, dentro de la gestión del negocio.

**Why this priority**: Agregar el negocio pasa a ser un paso de segundos; ajustar los servicios
se hace después, con calma, en la pantalla que ya existe para eso.

**Independent Test**: Agregar un negocio llenando solo los tres campos. Comprobar que en
Servicios y en la página pública aparecen los 11 servicios por defecto con sus duraciones.

**Acceptance Scenarios**:

1. **CA-15** — **Given** la pantalla "Agrega tu negocio", **When** se abra, **Then** mostrará solo
   nombre, dirección y "RNC (opcional)", sin lista de servicios.
2. **CA-16** — **Given** el formulario con datos válidos, **When** la persona guarde, **Then** el
   negocio quedará creado con los 11 servicios por defecto (nombres y duraciones de la spec 003,
   CA-09), sin precio, activos y visibles en la página pública.
3. **CA-17** — **Given** un negocio recién creado, **When** la persona abra Servicios, **Then**
   podrá editar, desactivar o agregar servicios como hoy.
4. **CA-18** — **Given** el formulario, **When** falte el nombre o la dirección, o el RNC tenga
   un formato inválido, **Then** no se creará el negocio y verá qué corregir (spec 003, CA-11).

---

### User Story 4 - Ver el nombre de usuario en la app (Priority: P3)

El usuario aparece en "Mi perfil", en la barra superior y en la lista de gestores del
administrador.

**Why this priority**: Es la forma corta de reconocer la cuenta; no bloquea ningún flujo.

**Independent Test**: Con una cuenta activa, ver el usuario en la barra superior y en "Mi
perfil"; como administrador, verlo en la lista de gestores.

**Acceptance Scenarios**:

1. **CA-19** — **Given** una persona con sesión, **When** mire la barra superior, **Then** verá su
   nombre de usuario.
2. **CA-20** — **Given** "Mi perfil", **When** se abra, **Then** mostrará el usuario junto al
   nombre completo, el teléfono, el documento y el correo.
3. **CA-21** — **Given** el administrador, **When** vea la lista de gestores, **Then** cada uno
   mostrará su usuario, su nombre completo, su teléfono y su correo.

---

### Edge Cases

- **Recargar la página a mitad del registro**: lo escrito se pierde y el registro empieza de nuevo
  en el paso 1. Los datos solo se guardan al enviar el paso 3.
- **Abrir el paso 2 o el 3 directamente** (por ejemplo, con un enlace): la app lleva al paso 1.
- **Un dato queda libre en un paso pero otra persona lo toma antes del paso 3**: se aplica CA-09.
  La comprobación de los pasos 1 y 2 avisa antes, pero la que vale es la del paso 3.
- **Correo o documento de una cuenta pendiente que nunca se confirmó**: no cuentan como "en uso",
  igual que en la spec 003. Al confirmar otra cuenta con ese dato, la pendiente se descarta.
- **Usuario de una cuenta pendiente**: sí cuenta como "en uso". El usuario es único entre todas
  las cuentas, activas o pendientes. Solo se libera si esa misma cuenta se registra de nuevo con
  otro usuario.
- **Volver a registrarse con el teléfono de una cuenta pendiente**: se reemplazan todos sus datos,
  usuario incluido, y se envía un código nuevo (spec 003, RF-07).
- **Usuario escrito con mayúsculas**: se guarda en minúsculas. "AnaPerez" y "anaperez" son el
  mismo usuario.
- **Usuario que parece un teléfono**: no puede pasar, porque el usuario debe empezar con una letra
  (RF-04). Así el campo "Teléfono o usuario" nunca es ambiguo.
- **Quitar en Servicios todos los servicios por defecto**: se permite, como hoy.

## Requirements *(mandatory)*

### Functional Requirements

**Registro por pasos**

- **RF-01**: El registro MUST tener tres pasos, en este orden:
  1. correo y documento (cédula o pasaporte y número);
  2. nombre de usuario, nombre completo y contraseña;
  3. teléfono.

  Cada paso MUST validar sus campos antes de dejar avanzar, con los mensajes de la spec 003 para
  los datos que ya existían.
- **RF-02**: Al avanzar del paso 1, el sistema MUST comprobar que el correo y el documento no
  pertenezcan a una cuenta activa. Al avanzar del paso 2, MUST comprobar que el usuario no
  pertenezca a ninguna otra cuenta, activa o pendiente.
- **RF-03**: La cuenta MUST crearse solo al enviar el paso 3, quedando pendiente de confirmar
  teléfono como en la spec 003. En ese momento el sistema MUST volver a comprobar todos los datos
  y, si alguno ya está en uso, indicar en qué paso corregirlo.
- **RF-04**: El nombre de usuario MUST:
  - tener de 3 a 30 caracteres;
  - usar solo letras sin tilde (a-z), números, punto (.) y guion bajo (_);
  - empezar con una letra;
  - guardarse en minúsculas;
  - ser único entre todas las cuentas, activas o pendientes, sin distinguir mayúsculas.

  Si no cumple, el mensaje es "El usuario debe tener de 3 a 30 caracteres: letras, números, punto
  o guion bajo, y empezar con una letra.".
- **RF-05**: El usuario MUST poder volver a un paso anterior sin perder lo escrito, salvo la
  contraseña. Lo escrito MUST guardarse solo mientras la página siga abierta (Principio V).

**Ingreso**

- **RF-06**: El ingreso MUST aceptar el usuario o el teléfono, más la contraseña. Si lo escrito es
  un teléfono dominicano válido se busca por teléfono; si no, por usuario.
- **RF-07**: Las reglas de la spec 003 para el ingreso se mantienen: cuentas pendientes y
  bloqueadas no entran, y el mensaje de error no dice cuál dato falló.

**Negocios**

- **RF-08**: "Agrega tu negocio" MUST pedir solo nombre, dirección y RNC opcional. Reemplaza
  RF-14 de la spec 003: ya no se muestra ni se edita la lista de servicios.
- **RF-09**: Al guardar, el sistema MUST crear el negocio con los 11 servicios por defecto de la
  spec 003 (CA-09), sin precio y activos, junto con el acceso del creador, en un solo paso: o se
  guarda todo, o nada.

**Usuario en la app**

- **RF-10**: El usuario MUST mostrarse en la barra superior, en "Mi perfil" y en la lista de
  gestores del administrador.

**Textos y pantallas**

- **RF-11**: Los textos nuevos MUST estar en español. Los tres pasos MUST usar el cuadro centrado
  de las pantallas de ingreso, mostrar en qué paso está la persona ("Paso 1 de 3") y usarse
  cómodamente en celular y escritorio (Principios II y VI).

### Key Entities *(include if feature involves data)*

- **Cuenta** (cambia): gana **nombre de usuario** (único entre todas las cuentas, activas o pendientes, en minúsculas). Se
  puede ingresar con él o con el teléfono.
- **Negocio** (sin cambios de datos): al crearse recibe siempre los 11 servicios por defecto.
- **Datos del registro en curso** (no se guardan): lo escrito en los pasos 1 y 2 vive solo en la
  página abierta hasta enviar el paso 3.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Una persona crea su cuenta en los tres pasos y confirma su teléfono en menos de
  3 minutos.
- **SC-002**: En el 100 % de los intentos, un correo, documento o usuario ya en uso se avisa en el
  paso donde se escribió, antes de pedir el teléfono.
- **SC-003**: Una persona agrega su negocio escribiendo solo 2 o 3 campos y en menos de
  1 minuto; el negocio aparece con sus 11 servicios por defecto.
- **SC-004**: Una persona ingresa con su usuario y, en otra ocasión, con su teléfono, en ambos
  casos sin error.
- **SC-005**: Los criterios CA-01 a CA-21 se cumplen al recorrerlos a mano en la app, en escritorio
  y en celular.

## Assumptions

**Para qué sirve cada dato** (Principio V, constitución 1.1.0). Se agrega uno a la lista de la
spec 003:

- **Nombre de usuario**: ingresar a la app y reconocer la cuenta en la barra superior, en "Mi
  perfil" y en la administración.

**Registro**

- La comprobación de disponibilidad en los pasos 1 y 2 dice si un correo, un documento o un
  usuario ya están en uso. El registro de la spec 003 ya lo decía al enviar el formulario; aquí
  solo se adelanta el aviso.
- La pantalla para escribir el código y las reglas del código no cambian (spec 003).
- El primer paso mantiene el selector Cédula/Pasaporte (aclaración del 2026-12-11).

**Datos existentes**

- La app aún no está en producción. Las cuentas actuales (solo de prueba) no tienen usuario: al
  aplicar el cambio, la base de desarrollo se vacía otra vez, como en la spec 003, y la app
  arranca solo con el administrador inicial.
- **Administrador inicial**: su usuario es "admin". También puede ingresar con su teléfono.

**Fuera de alcance**

- Cambiar el nombre de usuario después de crear la cuenta.
- Sugerir usuarios libres cuando el elegido está tomado.
- Comprobar la disponibilidad mientras se escribe; se comprueba al pulsar "Continuar".
- Guardar el registro a medias para continuarlo otro día.
