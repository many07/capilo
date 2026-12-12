# Feature Specification: Cuenta con teléfono validado y negocios agregados después del registro

**Feature Branch**: `003-account-signup-businesses`

**Created**: 2026-12-11

**Status**: Draft

**Input**: User description: "Es necesario hacer cambios en el flujo de registro. Cuando el usuario hace un registro debe poder crear su cuenta, no su negocio, una vez ingresado se le debe permitir agregar su negocio, un usuario puede tener varios negocios. Para crear su cuenta, al usuario se de debe solicitar el número de teléfono y se le debe pedir validación, el correo electrónico no será necesario que se valide al momento de registro, puede quedar pendiente de validación, dentro de su perfil, el cliente podrá validar su correo electrónico, pero no será necesario hacer esa validación para agregar un negocio. Para crear una cuenta también se le debe solicitar al usuario ingresar su documento de identidad, que sería en este caso una cédula o un pasaporte. […] Al momento de agregar el negocio se debe solicitar el nombre, la dirección y el RNC, pero el RNC sería un valor opcional. Al crear el negocio se le deben agregar los servicios que ofrece por defecto, serían estos: Lavado de cabello 10-15 min; Lavado y secado con blower 45-60 min; Lavado, rolos y secado 60-90 min; Lavado, blower y plancha 60-90 min; Secado con blower 30-45 min; Planchado 20-40 min; Ondas con tenaza 30-60 min; Definición de rizos 45-90 min; Peinado sencillo 20-30 min; Peinado para eventos 60-90 min; Peinado de novia 90-120 min. A cada valor se toma por defecto el tiempo máximo en la lista, pero el usuario podrá editarlo o quitarlo y agregar otro servicio"

**Contexto**: Cambia el registro de gestores de Capilo V0 (spec 001, RF-32) y de la spec 002. Hoy
la persona crea en un solo paso su cuenta y su negocio, y debe confirmar su correo con un código
antes de ingresar. Con este cambio:
- La cuenta se crea primero y se activa confirmando el **teléfono**.
- La persona ingresa con su teléfono y su contraseña.
- Después de ingresar, agrega uno o varios negocios.
- El correo se puede confirmar más tarde desde el perfil.

## Clarifications

### Session 2026-12-11

- Q: La frase "Al momento de crear un negocio se le debe solicitar al usuario no tener en cuenta" quedó incompleta; ¿qué significa? → A: Se descarta: fue un error de redacción. Al crear el negocio se pide nombre, dirección y RNC opcional.
- Q: ¿Qué precio llevan los servicios por defecto, que no traen precio? → A: El precio pasa a ser opcional en todos los servicios; sin precio, la página pública muestra "Precio a consultar".
- Q: ¿Con qué dato inicia sesión el usuario? → A: Con su teléfono y su contraseña.
- Q: ¿Cómo recupera su contraseña quien la olvidó? → A: Con un código de 6 dígitos por SMS a su teléfono; reemplaza el enlace por correo.
- Q: ¿Qué pasa con los gestores registrados antes de este cambio, que no tienen teléfono ni documento? → A: Se descartan: la base de desarrollo se vacía y se empieza de cero con el registro nuevo (no hay datos de producción).
- Q: ¿Qué teléfonos se aceptan para crear una cuenta? → A: Solo dominicanos: 10 dígitos que empiezan por 809, 829 u 849.
- Q: ¿Por qué canal llega el código al teléfono? → A: Por WhatsApp; si el envío por WhatsApp falla, por SMS. Los códigos pedidos de nuevo llegan por SMS. Aplica al registro y a recuperar la contraseña.
- Q: ¿Se pide el nombre de la persona? → A: Sí, el nombre completo, además del documento. Identifica al titular de la cuenta.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Crear la cuenta y confirmar el teléfono (Priority: P1)

La persona abre "Crear cuenta" y llena el formulario:
- nombre completo;
- teléfono;
- correo;
- documento de identidad: elige cédula o pasaporte y escribe el número;
- contraseña.

La app le envía un código de 6 dígitos a ese teléfono por WhatsApp (o por SMS si WhatsApp falla).
Al escribir el código correcto, la
cuenta queda activa y la persona entra a la app. El correo queda "pendiente de validar" y eso no
le impide nada.

**Why this priority**: Es la puerta de entrada. Sin una cuenta activa no se puede agregar ningún
negocio, y el teléfono confirmado es el dato con el que la persona ingresará siempre.

**Independent Test**: Crear una cuenta con un teléfono propio, recibir el código (por WhatsApp o
SMS) y escribirlo. Comprobar que se entra a la app y que no se pidió nombre de negocio en el registro.

**Acceptance Scenarios**:

1. **CA-01** — **Given** una persona sin cuenta, **When** envíe el formulario de registro con
   nombre completo, teléfono, correo, tipo y número de documento y contraseña válidos, **Then**
   verá "Te enviamos un código de 6 dígitos al <teléfono>. Escríbelo para activar tu cuenta." y
   recibirá ese código por WhatsApp (o por SMS si WhatsApp falla).
2. **CA-02** — **Given** una persona que recibió el código, **When** lo escriba correctamente
   antes de que venza, **Then** su cuenta quedará activa y entrará a la app sin tener que
   confirmar su correo.
3. **CA-03** — **Given** el formulario de registro, **When** la persona deje vacío el nombre
   completo, el teléfono, el correo, el documento o la contraseña, escriba un teléfono, correo o documento con formato
   inválido, o una contraseña de menos de 8 caracteres, **Then** el sistema no creará la cuenta e
   indicará junto a cada campo qué debe corregir.
4. **CA-04** — **Given** ya existe una cuenta activa con ese teléfono, ese correo o ese número de
   documento, **When** alguien intente registrarse con él, **Then** verá "Ya existe una cuenta
   con ese teléfono.", "Ya existe una cuenta con ese correo." o "Ya existe una cuenta con ese
   documento.", según el caso.
5. **CA-05** — **Given** una cuenta que aún no confirmó su teléfono, **When** intente ingresar
   con su teléfono y contraseña correctos, **Then** no entrará; verá "Debes confirmar tu teléfono
   antes de ingresar." y la opción de recibir un código nuevo.
6. **CA-06** — **Given** una persona con la cuenta activa, **When** ingrese con su teléfono y su
   contraseña, **Then** entrará a la app. Con un teléfono o una contraseña incorrectos verá
   "Teléfono o contraseña incorrectos, o la cuenta está bloqueada.".
7. **CA-23** — **Given** una persona con la cuenta activa que olvidó su contraseña, **When** pulse
   "¿Olvidaste tu contraseña?", escriba su teléfono, escriba el código que recibió en su teléfono y una
   contraseña nueva, **Then** podrá ingresar con la contraseña nueva y la anterior dejará de
   servir.
8. **CA-07** — **Given** la pantalla del código, **When** la persona escriba un código
   equivocado, pida uno nuevo antes de 60 segundos, use uno vencido (más de 15 minutos) o falle 5
   veces, **Then** se comportará igual que el código de correo de la spec 002: los mismos mensajes
   y las mismas reglas. Un código pedido de nuevo llega por SMS.

---

### User Story 2 - Agregar un negocio con servicios por defecto (Priority: P1)

Después de ingresar, si la persona aún no tiene negocios, la app la lleva a "Agrega tu negocio".
Ahí escribe:
- el nombre;
- la dirección;
- el RNC, que es opcional.

Debajo ve ya cargada la lista de servicios habituales de un salón, cada uno con su duración
máxima. Puede cambiar el nombre, la duración o el precio de cada servicio, quitar los que no
ofrece y agregar otros. Al guardar, el negocio queda creado con esos servicios y la persona entra
a su agenda.

**Why this priority**: Sin negocio no hay agenda ni página de reservas. Los servicios por defecto
ahorran escribir uno por uno los más comunes.

**Independent Test**: Con una cuenta recién activada:
1. Agregar un negocio dejando los 11 servicios por defecto y comprobar que aparecen en Servicios
   y en la página pública con sus duraciones.
2. Agregar un segundo negocio quitando 2 servicios, cambiando la duración de otro y agregando
   uno propio, y comprobar que el resultado coincide.

**Acceptance Scenarios**:

1. **CA-08** — **Given** una persona con la cuenta activa y sin negocios, **When** ingrese,
   **Then** verá la pantalla "Agrega tu negocio".
2. **CA-09** — **Given** la pantalla "Agrega tu negocio", **When** se abra, **Then** mostrará ya
   cargados estos 11 servicios sin precio, con estas duraciones:

   | Servicio | Duración |
   |----------|----------|
   | Lavado de cabello | 15 min |
   | Lavado y secado con blower | 60 min |
   | Lavado, rolos y secado | 90 min |
   | Lavado, blower y plancha | 90 min |
   | Secado con blower | 45 min |
   | Planchado | 40 min |
   | Ondas con tenaza | 60 min |
   | Definición de rizos | 90 min |
   | Peinado sencillo | 30 min |
   | Peinado para eventos | 90 min |
   | Peinado de novia | 120 min |
3. **CA-10** — **Given** la lista de servicios en "Agrega tu negocio", **When** la persona cambie
   el nombre, la duración o el precio de un servicio, quite servicios o agregue uno nuevo, y
   guarde, **Then** el negocio quedará con exactamente la lista que veía al guardar.
4. **CA-11** — **Given** el formulario del negocio, **When** la persona deje vacío el nombre o la
   dirección, escriba un RNC con formato inválido, o deje un servicio sin nombre o con una
   duración de cero o menos, **Then** el negocio no se creará y se indicará qué corregir.
5. **CA-12** — **Given** el formulario del negocio con nombre y dirección válidos y el RNC vacío,
   **When** la persona guarde, **Then** el negocio se creará sin RNC.
6. **CA-13** — **Given** una persona que guardó su negocio, **When** termine, **Then** entrará a
   la agenda de ese negocio, tendrá acceso automático a él como en la spec 001 y el negocio
   tendrá su página pública con los servicios guardados.

---

### User Story 3 - Tener y cambiar entre varios negocios (Priority: P2)

Una persona con un negocio puede agregar otro desde "Mis negocios", con el mismo formulario. Desde
ahí ve todos sus negocios y entra a la gestión del que elija.

**Why this priority**: Un mismo dueño puede tener varios salones. El formulario es el mismo de la
historia 2; aquí solo se agrega poder volver a usarlo y elegir el negocio.

**Independent Test**: Con un negocio ya creado, agregar un segundo desde "Mis negocios".
Comprobar que los dos aparecen en la lista y que al elegir cada uno se ven su agenda y sus
servicios, sin mezclarse.

**Acceptance Scenarios**:

1. **CA-14** — **Given** una persona con al menos un negocio, **When** abra "Mis negocios",
   **Then** verá la lista de los negocios a los que tiene acceso y la opción "Agregar negocio".
2. **CA-15** — **Given** una persona con los negocios A y B, **When** elija B en "Mis negocios",
   **Then** entrará a la gestión de B, y los servicios, horarios y reservas de A no aparecerán.
3. **CA-16** — **Given** una persona con negocios, **When** ingrese, **Then** entrará a su primer
   negocio y podrá ir a "Mis negocios" desde la barra superior en cualquier momento.

---

### User Story 4 - Validar el correo desde el perfil (Priority: P3)

En "Mi perfil" la persona ve su nombre completo, su teléfono, su correo con su estado ("Validado" o "Pendiente de
validar") y su documento. Si el correo está pendiente, puede pedir que le envíen un código de 6
dígitos a ese correo y escribirlo ahí mismo para validarlo.

**Why this priority**: Es opcional y no bloquea nada; solo deja constancia de que el correo es
de la persona.

**Independent Test**: Con una cuenta recién creada, abrir "Mi perfil" y ver el correo como
"Pendiente de validar". Pedir el código, escribirlo y ver el correo como "Validado".

**Acceptance Scenarios**:

1. **CA-17** — **Given** una persona con el correo sin validar, **When** abra "Mi perfil",
   **Then** verá su nombre completo, su teléfono, su documento (tipo y número), su correo marcado "Pendiente de
   validar" y el botón "Validar correo".
2. **CA-18** — **Given** "Mi perfil" con el correo pendiente, **When** la persona pulse "Validar
   correo" y escriba el código que recibió en ese correo, **Then** el correo quedará marcado
   "Validado".
3. **CA-19** — **Given** el código del correo, **When** sea equivocado, esté vencido, se haya
   reemplazado o haya acumulado 5 fallos, **Then** se aplicarán los mismos mensajes y reglas de la
   spec 002 (15 minutos, 5 intentos, un código nuevo cada 60 segundos).
4. **CA-20** — **Given** una persona con el correo sin validar, **When** agregue un negocio,
   **Then** podrá hacerlo sin que se le pida validar el correo.

---

### User Story 5 - Validar el registro en pruebas automáticas sin enviar mensajes ni correos (Priority: P3)

Cuando la app corre en el entorno de pruebas no se envían mensajes al teléfono (WhatsApp o SMS) ni
correos. Los códigos quedan
guardados para que una prueba automática pueda leerlos y completar el registro y la validación
del correo por el mismo camino que una persona. En desarrollo, los envíos se simulan y el código
aparece en el registro de la aplicación, como ya ocurre con el correo.

**Why this priority**: Permite comprobar el flujo completo sin un teléfono ni un buzón reales. No
cambia lo que vive el usuario final.

**Independent Test**: Ejecutar las pruebas automáticas. Una prueba crea una cuenta, lee el código
del teléfono guardado, lo confirma, ingresa con teléfono y contraseña y agrega un negocio, sin que
salga ningún mensaje ni correo.

**Acceptance Scenarios**:

1. **CA-21** — **Given** la app en el entorno de pruebas, **When** alguien se registre o pida
   validar su correo, **Then** no se enviará ningún WhatsApp, SMS ni correo y el código quedará guardado
   junto a la cuenta.
2. **CA-22** — **Given** una prueba que leyó el código guardado, **When** lo confirme por el
   camino normal, **Then** el resultado será el mismo que en el uso real.

---

### Edge Cases

- **Registrarse de nuevo con un teléfono que no se confirmó**: se acepta. Se reemplazan los datos
  de la cuenta pendiente (nombre, correo, documento y contraseña) por los nuevos y se envía un código
  nuevo; el anterior deja de servir. Es la misma regla de la spec 002, ahora sobre el teléfono.
- **Correo o documento de una cuenta pendiente que nunca se confirmó**: no bloquea a nadie. Solo
  cuentan como "ya registrados" los de cuentas activas. Si otra persona confirma su cuenta con ese
  correo o documento, la cuenta pendiente se descarta.
- **Teléfono con +1 o 1 delante** (por ejemplo "+1 809 555 1234"): se acepta y se guarda como los
  10 dígitos. Un número de otro país se rechaza con "Escribe un teléfono dominicano de 10 dígitos
  (809, 829 u 849).".
- **Teléfono, cédula o RNC con espacios o guiones**: se ignoran. Así "809-555-1234",
  "001-1234567-8" y "1-01-12345-6" son válidos.
- **Quitar todos los servicios por defecto**: se permite guardar el negocio sin servicios; la
  persona puede agregarlos después en Servicios, como hoy.
- **Dos servicios con el mismo nombre en la lista**: se permite, igual que hoy en Servicios.
- **Nombre de negocio repetido**: se permite, como hoy. Cada negocio recibe su propia dirección de
  página pública.
- **Recuperar la contraseña con un teléfono que no tiene cuenta activa**: se muestra el mismo
  mensaje que si existiera ("Si hay una cuenta con ese teléfono, te enviamos un código.") y no se
  envía nada, para no revelar qué teléfonos están registrados.
- **Precio vacío en servicios ya existentes**: los servicios con precio lo conservan. Al editar
  cualquier servicio, el precio se puede dejar vacío.
- **Cuenta bloqueada por el administrador**: sigue igual que en la spec 001; no puede ingresar ni
  agregar negocios.

## Requirements *(mandatory)*

### Functional Requirements

**Cuenta**

- **RF-01**: El registro MUST pedir:
  - nombre completo;
  - teléfono;
  - correo;
  - tipo de documento (cédula o pasaporte) y número;
  - contraseña.

  MUST NOT pedir datos del negocio.
- **RF-02**: El sistema MUST validar los formatos:
  - nombre completo: de 2 a 120 caracteres, sin contar los espacios al inicio y al final;
  - teléfono: dominicano, 10 dígitos que empiezan por 809, 829 u 849;
  - correo: formato válido;
  - cédula: 11 dígitos;
  - pasaporte: de 6 a 20 letras o números;
  - contraseña: mínimo 8 caracteres.

  En teléfono y cédula se ignoran espacios y guiones.
- **RF-03**: El teléfono, el correo y el número de documento MUST ser únicos entre las cuentas
  activas.
- **RF-04**: Al registrarse, la cuenta MUST quedar "pendiente de confirmar teléfono", y el sistema
  MUST enviar al teléfono un código de 6 dígitos al azar por WhatsApp; si el envío por WhatsApp
  falla, por SMS. Los códigos pedidos de nuevo se envían por SMS. La cuenta se activa solo al escribir el
  código correcto, vigente y no usado.
- **RF-05**: Los códigos (de teléfono y de correo) MUST:
  - vencer a los 15 minutos;
  - servir una sola vez;
  - anularse tras 5 intentos fallidos;
  - poder pedirse de nuevo como máximo uno cada 60 segundos, y el nuevo anula los anteriores.

  Los mensajes son los de la spec 002, cambiando "correo" por "teléfono" cuando corresponde.
- **RF-06**: Una cuenta pendiente de confirmar teléfono MUST NOT poder ingresar, agregar negocios
  ni recibir acceso a negocios. Si alguien ingresa con su teléfono y contraseña correctos, el
  sistema MUST indicar que falta confirmar el teléfono y ofrecer un código nuevo.
- **RF-07**: Si alguien se registra con un teléfono cuya cuenta sigue pendiente, el sistema MUST
  reemplazar los datos de esa cuenta y enviar un código nuevo, en lugar de rechazar el registro.
- **RF-08**: El ingreso MUST hacerse con teléfono y contraseña. Esto aplica también al
  administrador, cuya cuenta inicial se crea desde la configuración con su teléfono.
- **RF-09**: La confirmación del correo MUST NOT ser necesaria para ingresar, agregar negocios ni
  operar la app.

**Perfil**

- **RF-10**: El sistema MUST ofrecer "Mi perfil" con:
  - el nombre completo;
  - el teléfono;
  - el tipo y número de documento;
  - el correo y su estado ("Validado" o "Pendiente de validar").
- **RF-11**: Desde "Mi perfil", el sistema MUST permitir validar un correo pendiente: enviar un
  código de 6 dígitos a ese correo y marcarlo "Validado" al escribir el código correcto (RF-05).
- **RF-12**: Para recuperar la contraseña, la persona MUST escribir su teléfono, recibir en él un
  código de 6 dígitos (mismo canal de RF-04 y mismas reglas de RF-05) y, con el código correcto, crear una contraseña
  nueva de mínimo 8 caracteres. Esto reemplaza el enlace por correo de la spec 001 (RF-36). Al
  pedirlo se muestra siempre el mismo mensaje, exista o no la cuenta. Las cuentas pendientes o
  bloqueadas no reciben código.

**Negocios**

- **RF-13**: Una persona con la cuenta activa MUST poder agregar negocios indicando:
  - nombre (obligatorio);
  - dirección (obligatoria);
  - RNC (opcional: 9 u 11 dígitos, sin contar espacios ni guiones).

  Puede tener varios negocios y recibe acceso automático a cada uno que crea. El administrador
  puede revocar ese acceso como cualquier otro (spec 001, RF-26).
- **RF-14**: El formulario de negocio MUST mostrar ya cargados los 11 servicios por defecto de
  CA-09, con la duración máxima de cada uno y sin precio. Antes de guardar, la persona puede
  editar el nombre, la duración y el precio de cada uno, quitarlos y agregar otros.
- **RF-15**: Al guardar, el negocio MUST quedar con exactamente los servicios de la lista, activos
  y ofrecidos en su página pública. Crear el negocio y sus servicios es un solo paso: o se guarda
  todo, o nada.
- **RF-16**: Tras ingresar, una persona sin negocios MUST ver "Agrega tu negocio". Una persona con
  negocios entra a su primer negocio y MUST poder ir a "Mis negocios" (lista y "Agregar negocio")
  desde la barra superior.

**Servicios** (cambia la spec 001, RF-20)

- **RF-17**: El precio de un servicio MUST ser opcional. Si se indica, debe ser mayor o igual a
  cero. Un servicio sin precio MUST mostrarse en la página pública con "Precio a consultar".

**Entornos y textos**

- **RF-18**: En el entorno de pruebas automáticas el sistema MUST NOT enviar WhatsApp, SMS ni correos
  y MUST conservar cada código de forma legible para poder validarlo. En desarrollo, esos envíos
  se simulan y el código aparece en el registro de la aplicación.
- **RF-19**: Todos los textos nuevos MUST estar en español, y las pantallas nuevas MUST usarse
  cómodamente en celular y en escritorio con el estilo de cuadro centrado de las pantallas de
  ingreso y registro (Principios II y VI). El campo de código MUST abrir el teclado numérico en
  celular.

### Key Entities *(include if feature involves data)*

- **Cuenta** (cambia):
  - Gana nombre completo, teléfono (único, es con lo que se ingresa), tipo de documento (cédula o pasaporte) y
    número de documento (único).
  - Tiene un estado de confirmación del teléfono (pendiente o confirmado) y otro del correo
    (pendiente o validado).
  - Puede tener acceso a varios negocios.
- **Código de verificación** (amplía el de la spec 002): pertenece a una cuenta e indica su uso:
  confirmar el teléfono, validar el correo o recuperar la contraseña. Guarda el código, cuándo se envió, cuándo vence, los intentos
  fallidos y si se usó o se anuló.
- **Negocio** (cambia): gana dirección (obligatoria) y RNC (opcional). Ya no se crea en el
  registro, sino después, desde la cuenta activa.
- **Servicio** (cambia): el precio pasa a ser opcional.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Una persona crea su cuenta, confirma su teléfono y agrega su primer negocio con los
  servicios por defecto en menos de 4 minutos, sin escribir ningún servicio a mano.
- **SC-002**: En el 100 % de los intentos, una cuenta sin el teléfono confirmado no puede
  ingresar ni agregar negocios. Se comprueba intentando ingresar antes de escribir el código.
- **SC-003**: Al guardar un negocio sin tocar la lista, aparecen sus 11 servicios con las
  duraciones de CA-09, tanto en Servicios como en la página pública.
- **SC-004**: Una persona con dos negocios entra a cada uno desde "Mis negocios", y ningún dato
  de uno aparece en el otro.
- **SC-005**: Una persona con el correo sin validar agrega un negocio y opera su agenda sin que se
  le pida validar el correo. Después lo valida desde "Mi perfil" en menos de 2 minutos.
- **SC-006**: Las pruebas automáticas recorren registro, confirmación del teléfono, ingreso,
  creación de un negocio y validación del correo sin enviar ningún WhatsApp, SMS ni correo.
- **SC-007**: Los criterios CA-01 a CA-20 y CA-23 se cumplen al recorrerlos a mano en la app, en
  escritorio y en celular.

## Assumptions

**Envíos y validaciones**

- **Mensajes al teléfono:** se envían con un proveedor de mensajería por WhatsApp, y por SMS si
  WhatsApp falla. Sus credenciales van en variables
  de entorno, nunca en el código (Principio V). Solo se aceptan teléfonos de República Dominicana
  (809, 829 y 849; aclaración del 2026-12-11). Los números extranjeros quedan fuera de alcance.
- **Si el código no se puede enviar** (fallan WhatsApp y SMS): se muestra "No pudimos enviar el código.
  Intenta de nuevo." y la cuenta sigue pendiente, igual que con el correo en la spec 002.
- **Cédula:** se valida solo que tenga 11 dígitos, sin comprobar el dígito verificador.
- **Pasaporte:** se acepta cualquier combinación de 6 a 20 letras y números.
- **RNC:** debe tener 9 dígitos (empresa) u 11 (persona física con cédula).

**Datos de la cuenta y del negocio**

- **Para qué sirve cada dato** (Principio V, constitución 1.1.0). No se piden otros datos:
  - **Nombre completo:** identificar al titular de la cuenta. Se ve en "Mi perfil" y en la lista
    de cuentas del administrador.
  - **Teléfono:** ingresar, confirmar la cuenta y recuperar la contraseña.
  - **Correo:** contacto de la plataforma con la persona; se puede validar desde "Mi perfil".
  - **Documento (cédula o pasaporte):** que cada persona tenga una sola cuenta (RF-03).
  - **Dirección del negocio:** identificar el local. La ven el gestor y el administrador.
  - **RNC (opcional):** identificar fiscalmente al negocio.
- **Datos del negocio:** la dirección y el RNC se guardan y se ven en la gestión del negocio. En
  esta versión no se muestran en la página pública; mostrarlos queda como propuesta futura
  (Principio III).
- **Perfil:** "Mi perfil" solo muestra los datos y permite validar el correo. Editar nombre,
  teléfono, correo o documento queda fuera de alcance.

**Ingreso y migración**

- **Datos existentes:** la app aún no está en producción. Las cuentas, negocios y reservas creados
  antes de este cambio (solo datos de desarrollo) se descartan. Al aplicar el cambio, la base de
  desarrollo se vacía y la app arranca sin cuentas, salvo el administrador inicial. No hay
  conversión de cuentas antiguas, y deja de aplicar RF-10 de la spec 002 ("las cuentas existentes
  quedan confirmadas").
- **Administrador inicial:** se crea con teléfono, correo y contraseña desde variables de entorno.
  Su nombre completo es "Administrador".
- **Recuperar la contraseña:** se hace con un código al teléfono (aclaración del 2026-12-11). El enlace
  por correo de la spec 001 deja de usarse.

**Fuera de alcance**

- Borrar negocios.
- Una plantilla de servicios por defecto configurable por el administrador.
- Validar el documento contra registros oficiales.
- El borrado automático de cuentas nunca confirmadas.
