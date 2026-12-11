# Feature Specification: Capilo V0 — Reservas para salones de belleza

**Feature Branch**: `001-capilo-booking-v0`

**Created**: 2026-12-06

**Status**: Draft

**Input**: Especificación "Capilo V0" escrita por el usuario (HU1–HU9, RF-01–RF-28, RN-01–RN-12,
CA-01–CA-33, casos límite y fuera de alcance).

## Contexto

Capilo es una aplicación web para gestionar reservas en salones de belleza. Tiene tres tipos de
usuario:

- **Administrador de plataforma**: decide qué gestores tienen acceso a cada negocio, puede
  quitar ese acceso y puede bloquear o desbloquear la cuenta de un gestor.
- **Gestor del negocio**: se registra creando su cuenta y su negocio a la vez, e inicia sesión.
  Configura servicios, horarios, bloqueos y
  cupo de los negocios a los que tiene acceso, revisa la agenda, aprueba solicitudes y crea
  reservas manuales.
- **Cliente final**: no crea cuenta. Elige un servicio y un horario, deja su nombre completo y su
  teléfono, y envía una solicitud de reserva.

Estados de una reserva: **Pendiente** (solicitud del cliente final sin aprobar), **Confirmada**
(aprobada por el gestor o creada manualmente por él) y **Rechazada** (solicitud que el gestor
decidió no atender).

## Clarifications

### Session 2026-12-06

- Q: ¿Qué pasa con una solicitud Pendiente que el gestor no puede o no quiere atender? → A: El
  gestor puede rechazarla; pasa a estado Rechazada (RF-31).
- Q: ¿Quién da de alta un negocio nuevo en Capilo? → A: El gestor, al registrarse, crea su cuenta
  y su negocio a la vez y queda con acceso automático a él (RF-32).
- Q: ¿Qué significa que el administrador "bloquee" a un gestor? → A: Bloquea la cuenta completa:
  el gestor no puede iniciar sesión ni operar ningún negocio hasta que se desbloquee (RF-33).
- Q: ¿Con qué cupo por hora empieza un negocio recién registrado? → A: Cupo 1 hasta que el gestor
  lo cambie (RF-14).
- Q: ¿Cada cuánto se ofrecen horarios de inicio? → A: Cada 15 minutos en punto de reloj (:00, :15,
  :30, :45), tanto en solicitudes como en reservas manuales (RF-11, RF-17).
- Q: ¿Cómo se entera el cliente final de si su solicitud fue aprobada o rechazada? → A: Al enviarla
  recibe un enlace único donde puede consultar su estado (RF-34).
- Q: ¿Puede el gestor corregir o quitar un servicio después de crearlo? → A: Puede editarlo y
  desactivarlo (o reactivarlo); no se eliminan servicios (RF-35).
- Q: Si un gestor olvida su contraseña, ¿cómo recupera el acceso? → A: Con un enlace de
  restablecimiento enviado a su correo (RF-36).

## User Scenarios & Testing *(mandatory)*

Las historias conservan la numeración original (HU1–HU9). La prioridad indica el orden de valor;
el flujo mínimo útil es HU9 → HU7 → HU2 → HU4 → HU8.

### HU9 - Gestionar el acceso a los negocios (Priority: P1)

Como administrador de plataforma, quiero otorgar y revocar el acceso de los gestores a cada negocio
para controlar quién puede gestionar sus reservas y su configuración.

**Why this priority**: Sin acceso, ningún gestor puede configurar ni ver nada; es la puerta de
entrada de toda la gestión.

**Independent Test**: El administrador otorga acceso al negocio A a un gestor; el gestor inicia
sesión y ve el negocio A, pero no el B. Luego se revoca y el gestor deja de poder operar sobre A.

**Acceptance Scenarios**:

1. **CA-28** — **Given** un administrador de plataforma ha iniciado sesión, **When** consulte los
   permisos de un negocio, **Then** verá qué gestores tienen acceso a ese negocio.
2. **CA-29** — **Given** un administrador otorga a un gestor acceso al negocio A, **When** el
   gestor inicie sesión, **Then** podrá consultar y gestionar las funciones de ese negocio.
3. **CA-30** — **Given** un gestor tiene acceso al negocio A y no al B, **When** intente consultar
   o modificar datos del negocio B, **Then** el sistema denegará la operación sin mostrar ni
   modificar esos datos.
4. **CA-31** — **Given** un gestor tiene una sesión abierta y el administrador revoca su acceso al
   negocio A, **When** el gestor intente su siguiente operación sobre A, **Then** el sistema la
   denegará. Si conserva acceso al negocio B, podrá seguir gestionándolo.
5. **CA-32** — **Given** un gestor o un cliente final intenta consultar, otorgar o revocar
   permisos de gestión, **When** solicite cualquiera de esas operaciones, **Then** el sistema
   denegará el acceso.
6. **CA-33** — **Given** un gestor tiene permiso vigente para un negocio pero no ha iniciado
   sesión, **When** intente consultar la agenda o realizar una operación de gestión, **Then** el
   sistema le exigirá autenticarse antes de permitir el acceso.
7. **CA-35** — **Given** una persona sin cuenta, **When** se registre con correo, contraseña y
   nombre de negocio, **Then** podrá iniciar sesión y gestionar ese negocio, y el negocio tendrá
   su propia página pública para clientes finales.
8. **CA-36** — **Given** ya existe una cuenta con ese correo, **When** alguien intente
   registrarse con el mismo correo, **Then** el sistema rechazará el registro e indicará el
   motivo.
9. **CA-37** — **Given** un gestor con acceso a los negocios A y B y la sesión abierta, **When** el
   administrador bloquee su cuenta, **Then** su siguiente operación en cualquier negocio será
   denegada y no podrá volver a iniciar sesión.
10. **CA-38** — **Given** un gestor bloqueado, **When** el administrador lo desbloquee, **Then**
    podrá iniciar sesión y gestionar de nuevo los negocios a los que tenía acceso.
11. **CA-42** — **Given** un gestor olvidó su contraseña, **When** pida restablecerla con su
    correo y abra el enlace recibido antes de una hora, **Then** podrá definir una contraseña nueva
    e iniciar sesión con ella; el mismo enlace no servirá una segunda vez.
12. **CA-43** — **Given** alguien pide restablecer la contraseña de un correo que no está
    registrado, **When** envíe la solicitud, **Then** verá el mismo mensaje que si existiera y no
    se enviará ningún correo.

---

### HU7 - Registrar tipos de servicio (Priority: P1)

Como gestor del negocio, quiero registrar los servicios que ofrezco con su duración aproximada y
precio para que los clientes finales puedan elegir qué reservar.

**Why this priority**: Toda reserva se hace sobre un servicio; sin servicios no hay nada que
reservar.

**Independent Test**: El gestor crea un servicio de 30 minutos y lo ve disponible tanto en la
página pública del negocio como en el formulario de reserva manual.

**Acceptance Scenarios**:

1. **CA-22** — **Given** el gestor ingresó un nombre, una duración de 30 minutos y un precio de
   cero o mayor, **When** guarde el servicio, **Then** estará disponible para las solicitudes de
   clientes finales y las reservas manuales de ese negocio.
2. **CA-23** — **Given** el gestor omitió el nombre, ingresó una duración igual o menor que cero o
   un precio negativo, **When** intente guardar, **Then** el sistema rechazará el registro e
   indicará qué dato debe corregir.
3. **CA-40** — **Given** un servicio de 30 minutos con una reserva confirmada de 10:00 a 10:30,
   **When** el gestor cambie su duración a 45 minutos, **Then** las nuevas reservas durarán 45
   minutos y la reserva existente seguirá de 10:00 a 10:30.
4. **CA-41** — **Given** un servicio activo, **When** el gestor lo desactive, **Then** dejará de
   aparecer en la página pública y en la reserva manual, y las reservas que ya lo usan seguirán
   mostrándolo en la agenda.

---

### HU2 - Configurar horarios de atención (Priority: P1)

Como gestor del negocio, quiero configurar los horarios de atención de mi negocio para definir
cuándo pueden reservar los clientes finales.

**Why this priority**: Sin horarios de atención no hay horarios disponibles que ofrecer.

**Independent Test**: El gestor configura dos rangos el lunes y comprueba que los horarios
ofrecidos para un servicio respetan esos rangos.

**Acceptance Scenarios**:

1. **CA-03** — **Given** un gestor con acceso al negocio A, **When** configure el lunes de 9:00 a
   12:00 y de 13:00 a 17:00, **Then** ambos rangos quedarán registrados para los lunes de ese
   negocio.
2. **CA-04** — **Given** el lunes ya tiene un rango de 9:00 a 12:00, **When** el gestor intente
   agregar uno de 11:00 a 13:00, **Then** el sistema rechazará el cambio e indicará que los rangos
   se solapan. También rechazará un rango cuya hora de cierre sea igual o anterior a la apertura.
3. **CA-05** — **Given** un rango de 9:00 a 12:00 sin bloqueos y con cupo disponible, **When** se
   evalúen las 11:15 y las 11:30 para un servicio de 45 minutos, **Then** las 11:15 serán válidas
   y las 11:30 quedarán excluidas.
4. **CA-06** — **Given** un rango de atención configurado, **When** el gestor lo edite o elimine,
   **Then** la disponibilidad para nuevas reservas se calculará con los rangos vigentes.

---

### HU4 - Solicitar una reserva sin cuenta (Priority: P1)

Como cliente final, quiero seleccionar un servicio y solicitar una reserva en un negocio usando mi
nombre y teléfono para agendar una cita sin crear una cuenta.

**Why this priority**: Es el valor principal para el cliente final y la razón de ser de Capilo.

**Independent Test**: Sin iniciar sesión, una persona entra a la página del negocio, elige un
servicio y un horario, deja nombre y teléfono, y recibe el mensaje de que su solicitud está a la
espera de aprobación.

**Acceptance Scenarios**:

1. **CA-11** — **Given** un cliente final accede al negocio A sin iniciar sesión, **When**
   consulte los servicios, **Then** verá los servicios de ese negocio con duración aproximada y
   precio, y podrá seleccionar uno para consultar sus horarios disponibles.
2. **CA-12** — **Given** el cliente final seleccionó un servicio y un horario disponible e ingresó
   su nombre y un teléfono válido, **When** envíe la solicitud, **Then** quedará registrada como
   Pendiente en ese negocio y el sistema le informará que espera aprobación.
3. **CA-13** — **Given** falta el nombre o el teléfono, o el teléfono es inválido, **When** el
   cliente final envíe la solicitud, **Then** el sistema indicará el dato a corregir y no
   registrará la solicitud.
4. **CA-14** — **Given** el horario dejó de estar disponible después de seleccionarlo, **When** el
   cliente final envíe la solicitud, **Then** el sistema le informará que debe elegir otro horario
   y no registrará la solicitud.
5. **CA-39** — **Given** el cliente final envió una solicitud y guardó el enlace que se le mostró,
   **When** el gestor la apruebe o la rechace y el cliente abra el enlace, **Then** verá el estado
   actualizado (Confirmada o Rechazada) junto con el negocio, el servicio, la fecha y la hora.

---

### HU8 - Aprobar solicitudes de reserva (Priority: P1)

Como gestor del negocio, quiero aprobar las solicitudes de reserva de los clientes finales para
confirmar las citas que mi negocio puede atender.

**Why this priority**: Cierra el ciclo de la reserva: sin aprobación ninguna solicitud se
convierte en cita.

**Independent Test**: Con una solicitud Pendiente creada desde la página pública, el gestor la
aprueba y la ve como Confirmada en su agenda.

**Acceptance Scenarios**:

1. **CA-24** — **Given** un negocio tiene solicitudes pendientes, **When** un gestor con acceso
   las consulte, **Then** verá los datos del cliente final, el servicio y el horario solicitado en
   cada una.
2. **CA-25** — **Given** una solicitud Pendiente cuyo horario sigue disponible, **When** un gestor
   con acceso la apruebe, **Then** pasará a Confirmada y ocupará un cupo en la hora de inicio.
3. **CA-26** — **Given** una solicitud Pendiente cuyo horario quedó bloqueado, fuera del horario
   de atención o sin cupo, **When** el gestor intente aprobarla, **Then** seguirá Pendiente y el
   sistema indicará el motivo.
4. **CA-27** — **Given** una solicitud ya Confirmada, **When** se repita la aprobación, **Then**
   seguirá existiendo una sola reserva confirmada y su cupo se contará una sola vez.
5. **CA-34** — **Given** una solicitud Pendiente, **When** un gestor con acceso la rechace,
   **Then** pasará a Rechazada, dejará de aparecer entre las pendientes, no consumirá cupo y ya
   no podrá aprobarse.

---

### HU1 - Consultar reservas por rango de tiempo (Priority: P2)

Como gestor del negocio, quiero consultar las reservas y solicitudes de mi negocio por rango de
fecha y hora para revisar mi agenda.

**Why this priority**: Es la vista diaria del gestor; depende de que ya existan reservas.

**Independent Test**: Con reservas de 8:00–9:00 y 9:30–10:30, el gestor filtra de 10:00 a 11:00 y
solo ve la de 9:30–10:30.

**Acceptance Scenarios**:

1. **CA-01** — **Given** un gestor con acceso al negocio A, **When** consulte su agenda, **Then**
   verá las reservas y solicitudes de ese negocio con nombre y teléfono del cliente final,
   servicio, fecha y hora de inicio y de fin, y estado.
2. **CA-02** — **Given** el negocio A tiene una reserva de 9:30 a 10:30 y otra de 8:00 a 9:00,
   **When** el gestor filtre de 10:00 a 11:00 del mismo día, **Then** solo verá la de 9:30 a
   10:30.

---

### HU5 - Configurar el cupo por hora (Priority: P2)

Como gestor del negocio, quiero definir cuántas reservas pueden comenzar en una misma hora para
controlar la cantidad de citas que acepta mi negocio.

**Why this priority**: Evita sobrecupo; el flujo básico funciona con el valor por defecto.

**Independent Test**: Con cupo 1, el gestor confirma una reserva a las 10:45 y comprueba que ya no
puede confirmar otra que empiece entre 10:00 y 11:00, pero sí una a las 11:00.

**Acceptance Scenarios**:

1. **CA-15** — **Given** un gestor con acceso al negocio, **When** guarde un cupo entero mayor que
   cero, **Then** ese valor se aplicará al negocio. Cero, negativos o decimales serán rechazados.
2. **CA-16** — **Given** cupo 1 y una reserva manual confirmada de 10:45 a 11:30, **When** se
   consulte el cupo, **Then** el bloque de 10:00 a 11:00 estará lleno y la reserva no contará en
   el bloque de 11:00 a 12:00.
3. **CA-17** — **Given** un negocio con cupo disponible a las 10:00, **When** dos clientes
   soliciten ese mismo horario, **Then** ambas solicitudes quedarán Pendientes y el cupo seguirá
   disponible para su confirmación.
4. **CA-18** — **Given** un negocio con cupo 1 y dos solicitudes Pendientes para la misma hora,
   abiertas en dos ventanas, **When** el gestor pulse Aprobar en ambas, una tras otra lo más
   rápido posible, **Then** solo una quedará Confirmada, la otra seguirá Pendiente con el mensaje
   "El cupo de esa hora está agotado." y la agenda nunca mostrará más reservas Confirmadas que el
   cupo en esa hora. Lo mismo vale si una de las dos operaciones es una reserva manual. El cupo de
   otros negocios no se afecta.

---

### HU3 - Bloquear horarios específicos (Priority: P3)

Como gestor del negocio, quiero bloquear intervalos en los que mi negocio no puede recibir reservas
para reflejar cierres o interrupciones en la agenda.

**Why this priority**: Útil para excepciones (feriados, cierres), no imprescindible para operar.

**Independent Test**: El gestor bloquea de 12:00 a 13:00 y comprueba que los horarios ofrecidos
evitan ese intervalo.

**Acceptance Scenarios**:

1. **CA-07** — **Given** un gestor con acceso al negocio, **When** guarde un bloqueo con inicio y
   fin válidos, **Then** quedará registrado con o sin razón. Puede cubrir parte de un día, un día
   completo o varios días.
2. **CA-08** — **Given** el gestor ingresa un fin igual o anterior al inicio, **When** intente
   guardar el bloqueo, **Then** el sistema lo rechazará e indicará el motivo.
3. **CA-09** — **Given** un bloqueo de 12:00 a 13:00 con horarios y cupo suficientes, **When** se
   evalúen citas de 11:30–12:00, 11:45–12:15 y 13:00–13:30, **Then** la primera y la tercera serán
   válidas y la segunda quedará excluida.
4. **CA-10** — **Given** un bloqueo vigente, **When** el gestor lo edite o elimine, **Then** la
   disponibilidad reflejará el cambio respetando los demás bloqueos, horarios y cupo.

---

### HU6 - Crear una reserva manual (Priority: P3)

Como gestor del negocio, quiero registrar manualmente una reserva con el nombre y teléfono del
cliente final para incorporar a la agenda las citas que recibo por otros canales.

**Why this priority**: Complementa el canal principal (solicitudes en línea).

**Independent Test**: El gestor crea una reserva de un servicio de 45 minutos a las 10:00 y la ve
Confirmada de 10:00 a 10:45 en su agenda.

**Acceptance Scenarios**:

1. **CA-19** — **Given** el gestor ingresó nombre y teléfono del cliente, eligió un servicio de 45
   minutos del negocio y las 10:00 como inicio disponible, **When** guarde, **Then** la reserva
   quedará Confirmada de 10:00 a 10:45.
2. **CA-20** — **Given** el servicio seleccionado pertenece a otro negocio, **When** el gestor
   intente guardar, **Then** el sistema rechazará la operación e indicará que debe elegir un
   servicio del negocio que está gestionando.
3. **CA-21** — **Given** el horario está bloqueado, fuera del horario de atención o sin cupo,
   **When** el gestor intente guardar, **Then** el sistema indicará el motivo, conservará los
   datos ingresados y no registrará la reserva.

---

### Edge Cases

- Si el cliente final no completa nombre, teléfono y horario, no puede enviar la solicitud
  (CA-13).
- Un servicio que termina exactamente a la hora de cierre es válido (RN-06, CA-05).
- Una cita puede terminar justo cuando empieza un bloqueo o empezar justo cuando termina (RN-07,
  CA-09).
- Una reserva que empieza a las 10:45 y termina a las 11:30 solo cuenta en el cupo de 10:00–11:00
  (RN-08, CA-16).
- Varias solicitudes pueden quedar Pendientes para el mismo horario; al aprobar, solo se confirman
  mientras haya cupo (RN-09, CA-17, CA-18).
- Dos aprobaciones o reservas manuales simultáneas por el último cupo: solo una se confirma
  (RN-12, CA-18).
- Aprobar dos veces la misma solicitud no duplica la reserva ni el cupo (CA-27).
- Un gestor al que se le revoca el acceso con la sesión abierta queda bloqueado en su siguiente
  operación (CA-31).
- Un horario que estaba libre al elegirlo pero se ocupó o bloqueó antes de enviar la solicitud:
  se rechaza y se pide elegir otro (CA-14).

## Requirements *(mandatory)*

### Functional Requirements

**HU1 — Consultar reservas por rango de tiempo**

- **RF-01**: El sistema MUST permitir al gestor consultar las reservas y solicitudes del negocio
  que está gestionando.
- **RF-02**: El sistema MUST permitir filtrar por fecha y hora de inicio y de fin, incluyendo las
  reservas que se solapen con el rango aunque hayan comenzado antes.
- **RF-03**: El sistema MUST mostrar nombre y teléfono del cliente final, servicio, fecha y hora
  de inicio y de fin, y estado de cada reserva.

**HU2 — Configurar horarios de atención**

- **RF-04**: El sistema MUST permitir configurar uno o varios rangos de atención por día de la
  semana, cada uno con hora de apertura y de cierre.
- **RF-05**: El sistema MUST validar que el cierre sea posterior a la apertura y que los rangos de
  un mismo día no se solapen.
- **RF-06**: El sistema MUST permitir editar o eliminar rangos. Al ofrecer un horario, MUST
  comprobar que la duración completa del servicio cabe dentro de un rango de atención.

**HU3 — Bloquear horarios específicos**

- **RF-07**: El sistema MUST permitir bloquear un intervalo indicando fecha y hora de inicio y de
  fin y, opcionalmente, una razón. Admite bloqueos parciales, de un día o de varios días.
- **RF-08**: El sistema MUST excluir de la disponibilidad todo horario en el que alguna parte del
  servicio coincida con un bloqueo del negocio.
- **RF-09**: El sistema MUST permitir editar o eliminar bloqueos y recalcular la disponibilidad
  según horarios de atención, demás bloqueos y cupo.

**HU4 — Solicitar una reserva sin cuenta**

- **RF-10**: El sistema MUST permitir al cliente final, sin registrarse ni iniciar sesión, ver los
  servicios del negocio con duración aproximada y precio, y elegir uno.
- **RF-11**: El sistema MUST mostrar los horarios disponibles para el servicio elegido según su
  duración, horarios de atención, bloqueos y cupo del negocio. Los horarios de inicio se ofrecen
  cada 15 minutos (:00, :15, :30, :45).
- **RF-12**: El sistema MUST exigir nombre y teléfono válido. Antes de guardar, MUST volver a
  validar que el horario siga disponible.
- **RF-13**: El sistema MUST registrar la solicitud con estado Pendiente e informar al cliente que
  fue recibida y espera aprobación.
- **RF-34**: Al registrar la solicitud, el sistema MUST mostrar al cliente final un enlace único y
  difícil de adivinar para consultar su estado (Pendiente, Confirmada o Rechazada) sin iniciar
  sesión. La página muestra negocio, servicio, fecha y hora; no muestra el teléfono ni permite
  modificar nada. Quien no tenga el enlace no puede ver la solicitud.

**HU5 — Configurar el cupo por hora**

- **RF-14**: El sistema MUST permitir configurar un máximo de reservas confirmadas por hora para
  el negocio (entero mayor que cero). Un negocio nuevo empieza con cupo 1.
- **RF-15**: El sistema MUST contar las reservas confirmadas, incluidas las manuales, en la hora en
  que comienzan. Las solicitudes pendientes no consumen cupo.
- **RF-16**: El sistema MUST verificar el cupo y registrar la confirmación como una sola operación,
  de modo que confirmaciones simultáneas nunca superen el máximo.

**HU6 — Crear una reserva manual**

- **RF-17**: El sistema MUST permitir al gestor crear una reserva indicando nombre y teléfono del
  cliente, servicio, y fecha y hora de inicio (en múltiplos de 15 minutos).
- **RF-18**: El sistema MUST calcular la hora de fin con la duración del servicio y validar
  horario de atención, bloqueos y cupo. Si todo se cumple, la guarda como Confirmada; si no,
  indica el motivo y conserva los datos ingresados.

**HU7 — Registrar tipos de servicio**

- **RF-19**: El sistema MUST permitir registrar un servicio con nombre, duración aproximada en
  minutos y precio.
- **RF-20**: El sistema MUST exigir nombre, duración mayor que cero y precio mayor o igual a cero.
  Precio cero significa servicio gratuito.
- **RF-21**: El sistema MUST ofrecer el servicio en las solicitudes y reservas manuales del
  negocio y usar su duración para calcular la hora de fin y los horarios ofrecidos.
- **RF-35**: El sistema MUST permitir al gestor editar nombre, duración y precio de un servicio
  (con las mismas validaciones de RF-20) y desactivarlo o reactivarlo. Un servicio desactivado no
  se ofrece en nuevas solicitudes ni reservas manuales. Las reservas y solicitudes existentes
  conservan su servicio y su hora de inicio y de fin. Los servicios no se eliminan.

**HU8 — Aprobar solicitudes de reserva**

- **RF-22**: El sistema MUST permitir al gestor ver las solicitudes pendientes con datos del
  cliente, servicio y horario solicitado.
- **RF-23**: El sistema MUST permitir aprobar una solicitud pendiente, volviendo a comprobar
  horario de atención, bloqueos y cupo antes de confirmarla.
- **RF-24**: Si el horario sigue disponible, el estado pasa a Confirmada; si no, sigue Pendiente y
  se informa el motivo. Una solicitud solo puede confirmarse una vez.
- **RF-31**: El sistema MUST permitir al gestor rechazar una solicitud Pendiente. Una solicitud
  Rechazada no consume cupo y no puede aprobarse después. Solo se rechazan solicitudes Pendientes.

**HU9 — Gestionar el acceso a los negocios**

- **RF-25**: El sistema MUST permitir al administrador ver qué gestores tienen acceso a cada
  negocio.
- **RF-26**: El sistema MUST permitir al administrador otorgar o revocar a un gestor el acceso a un
  negocio específico.
- **RF-27**: El sistema MUST verificar sesión iniciada y acceso vigente antes de que un gestor
  consulte o modifique reservas, servicios, horarios, bloqueos o cupo de un negocio. La revocación
  aplica desde la siguiente operación, aunque la sesión siga abierta.
- **RF-28**: Solo el administrador de plataforma MUST poder consultar y modificar permisos de
  gestión.
- **RF-32**: El sistema MUST permitir que una persona se registre como gestor indicando su correo,
  una contraseña y el nombre de su negocio. Al registrarse se crean la cuenta y el negocio, y el
  gestor recibe acceso a ese negocio sin intervención del administrador. Este es el único acceso
  que no otorga el administrador; el administrador puede revocarlo como cualquier otro (RF-26).
- **RF-33**: El sistema MUST permitir al administrador bloquear y desbloquear la cuenta de un
  gestor. Un gestor bloqueado no puede iniciar sesión ni realizar ninguna operación, en ningún
  negocio, desde su siguiente operación aunque tenga la sesión abierta. Sus permisos se conservan
  y vuelven a valer al desbloquearlo. Los negocios y sus páginas públicas no se ven afectados.
- **RF-36**: El sistema MUST permitir a un gestor que olvidó su contraseña pedir un enlace de
  restablecimiento indicando su correo. El enlace se envía a ese correo, sirve una sola vez y
  vence a la hora. El mensaje en pantalla es el mismo exista o no la cuenta, para no revelar qué
  correos están registrados. Restablecer la contraseña no desbloquea una cuenta bloqueada.

**Transversales (de la constitución)**

- **RF-29**: Todos los textos visibles para los usuarios MUST estar en español.
- **RF-30**: Todas las pantallas MUST poder usarse cómodamente en computadora y en celular.

### Business Rules

- **RN-01 — Administración de permisos** (HU9): Solo el administrador de plataforma puede otorgar o
  revocar a un gestor el acceso a un negocio específico. Única excepción: al registrarse, el gestor
  recibe automáticamente acceso al negocio que creó (RF-32).
- **RN-02 — Alcance del gestor** (HU1–HU9): El gestor necesita sesión iniciada y permiso vigente
  para consultar o gestionar un negocio. El permiso de un negocio no da acceso a otros. La
  revocación aplica desde la siguiente operación.
- **RN-03 — Datos del cliente final** (HU4, HU6): Toda reserva requiere nombre y teléfono válido.
  El cliente final no necesita cuenta.
- **RN-04 — Servicio asociado al negocio** (HU4, HU6, HU7): Cada reserva corresponde a un solo
  servicio del negocio donde se hace. El servicio tiene nombre, duración > 0 minutos y precio ≥ 0
  (0 = gratuito).
- **RN-05 — Duración de la reserva**: Hora de fin = hora de inicio + duración del servicio.
- **RN-06 — Horarios de atención**: Varios rangos por día, sin solaparse, cada uno con cierre
  posterior a la apertura. La reserva completa debe caber en un solo rango; puede terminar
  exactamente al cierre.
- **RN-07 — Bloqueos**: Aplican solo al negocio que los define; fin posterior al inicio; razón
  opcional. Una reserva no puede coincidir ni parcialmente con un bloqueo, pero puede terminar
  justo al inicio o empezar justo al final de este.
- **RN-08 — Cupo por negocio y hora de inicio**: Entero > 0. Limita las reservas confirmadas que
  comienzan en cada hora de reloj (10:45–11:30 cuenta en 10:00–11:00). Las manuales confirmadas
  cuentan; las pendientes no.
- **RN-09 — Solicitud del cliente final**: Se registra como Pendiente si al enviarla cumple
  horario, bloqueos y cupo. Puede haber varias pendientes para el mismo horario. La confirmación
  depende de la aprobación y de que el horario siga disponible.
- **RN-10 — Reserva manual**: Queda Confirmada al registrarse si cumple horario, bloqueos y cupo.
- **RN-11 — Aprobación de solicitudes**: Solo un gestor con acceso vigente aprueba. Si al aprobar
  se cumplen las reglas, pasa a Confirmada; si no, sigue Pendiente.
- **RN-12 — Confirmación única y respeto del cupo**: Cada solicitud se confirma una sola vez. Si
  varias operaciones compiten por el último cupo de una hora en un negocio, solo una se confirma.

### Key Entities

- **Administrador de plataforma**: persona que gestiona los permisos de los gestores.
- **Gestor del negocio**: persona con cuenta (correo único y contraseña) que gestiona uno o
  varios negocios según sus permisos. Su cuenta está Activa o Bloqueada.
- **Negocio**: salón de belleza, creado por un gestor al registrarse. Tiene nombre, página
  pública propia, servicios, horarios de atención, bloqueos, un cupo por hora
  y reservas.
- **Permiso de gestión**: relación vigente entre un gestor y un negocio.
- **Servicio**: pertenece a un negocio; nombre, duración en minutos, precio y si está activo.
- **Rango de atención**: pertenece a un negocio; día de la semana, hora de apertura y de cierre.
- **Bloqueo**: pertenece a un negocio; fecha y hora de inicio y de fin, razón opcional.
- **Reserva**: pertenece a un negocio y a un servicio; nombre y teléfono del cliente final, fecha y
  hora de inicio y de fin, estado (Pendiente, Confirmada o Rechazada) y origen (solicitud o
  manual). Transiciones: Pendiente → Confirmada, Pendiente → Rechazada; una reserva manual nace
  Confirmada. Las solicitudes tienen además un enlace único de consulta para el cliente final.

## Success Criteria *(mandatory)*

Todos se comprueban usando la app, sin leer código (Principio IV).

### Measurable Outcomes

- **SC-001**: Una persona sin cuenta completa una solicitud de reserva (elegir servicio, horario,
  nombre y teléfono) en menos de 2 minutos, en computadora y en celular.
- **SC-002**: Un gestor deja configurado un negocio desde cero (un servicio, horarios de una
  semana y cupo) en menos de 10 minutos.
- **SC-003**: Los 43 criterios de aceptación (CA-01 a CA-43) se cumplen al recorrerlos a mano en
  la app. Como respaldo, una prueba automática repite CA-18 con operaciones realmente simultáneas.
- **SC-004**: En ninguna prueba se ofrece ni se confirma una reserva que quede fuera del horario de
  atención, se cruce con un bloqueo o supere el cupo de su hora.
- **SC-005**: Un gestor nunca puede ver ni modificar datos de un negocio al que no tiene acceso, ni
  siquiera escribiendo la dirección a mano.
- **SC-006**: El cliente final solo debe escribir dos datos personales: nombre y teléfono.
- **SC-007**: Todas las pantallas se pueden usar sin desplazamiento horizontal en un celular de
  360 px de ancho y en una pantalla de escritorio.

## Assumptions

- **Acceso del cliente final al negocio**: cada negocio tiene su propia página pública (un enlace
  que el negocio comparte). No hay buscador ni listado de negocios.
- **Negocios adicionales**: cada registro crea un solo negocio. Para que un gestor gestione otro
  negocio, el administrador le otorga acceso a uno existente (HU9).
- **Cuenta del gestor**: el gestor se identifica con correo y contraseña; el correo es único.
- **Contraseña**: mínimo 8 caracteres.
- **Cuenta del administrador**: existe al menos una cuenta de administrador creada al instalar la
  plataforma; no hay registro público de administradores.
- **Teléfono válido**: solo dígitos (se admite un "+" inicial y espacios), entre 7 y 15 dígitos.
- **Zona horaria**: todas las fechas y horas son hora de República Dominicana
  (America/Santo_Domingo), para todos los negocios.
- **Cambios de configuración**: editar horarios, bloqueos o cupo afecta solo a nuevas reservas y
  aprobaciones; las reservas ya Confirmadas no se modifican.
- **Horarios pasados**: no se ofrecen ni se aceptan horarios que ya pasaron.
- **Precio**: se muestra en la moneda local del negocio, sin pagos en línea.
- **Envío de correos**: la plataforma cuenta con un servicio de envío de correos, usado solo para
  restablecer contraseñas (RF-36). Sus credenciales van fuera del código (Principio V).

## Out of Scope

- Facturación: Capilo solo muestra los precios, no genera facturas.
- Por no estar en la spec (Principio III), V0 tampoco incluye: pagos en línea, cancelar reservas
  Confirmadas, editar reservas, notificaciones (SMS, WhatsApp, o correos distintos al de
  restablecer contraseña), recordatorios,
  eliminar servicios (solo se desactivan), asignar profesionales o estilistas, ni buscador de negocios. Si se
  necesitan, se proponen como cambio a la spec.
