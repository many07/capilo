# Feature Specification: Horario por defecto al agregar un negocio

**Feature Branch**: `005-default-opening-hours`

**Created**: 2026-12-12

**Status**: Draft

**Input**: User description: "Quisiera que al agregar un negocio se establezca un horario por defecto donde se abra todos los días de 9:00 A.M. a 6:00 P.M. Se le notificaría al usuario al registrarse, luego el tendría que modificarlo."

Cambia "Agrega tu negocio" de la [spec 004](../004-friendly-signup-username/spec.md) (US3). Hoy un
negocio nuevo empieza sin horario de atención y su página pública no ofrece ningún horario hasta
que el gestor lo configura. Con esta spec, empieza abierto todos los días de 9:00 a.m. a 6:00 p.m.
La pantalla Horarios y sus reglas (spec 001, HU2) no cambian.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - El negocio nuevo empieza con un horario de atención (Priority: P1)

La persona agrega su negocio con nombre, dirección y RNC, como en la spec 004. Al guardar, el
negocio queda abierto de lunes a domingo, de 9:00 a.m. a 6:00 p.m., además de tener sus 11
servicios por defecto. Sus clientes ya pueden pedir citas en la página pública sin que la persona
tenga que configurar nada más.

**Why this priority**: Sin horario, la página pública del negocio no ofrece ninguna hora y nadie
puede pedir una cita. Con un horario por defecto, el negocio funciona desde el primer momento.

**Independent Test**: Agregar un negocio y abrir Horarios: los siete días tienen un rango de 9:00 a
18:00. Abrir la página pública: ofrece horas entre las 9:00 y las 18:00 cualquier día.

**Acceptance Scenarios**:

1. **CA-01** — **Given** una persona con cuenta activa, **When** guarde un negocio nuevo con datos
   válidos, **Then** el negocio tendrá un rango de atención de 9:00 a 18:00 para cada día de la
   semana, de lunes a domingo.
2. **CA-02** — **Given** un negocio recién creado, **When** se abra Horarios, **Then** se verán
   los siete rangos de 9:00 a 18:00, iguales a los que la persona hubiera escrito a mano.
3. **CA-03** — **Given** un negocio recién creado y un servicio de 60 minutos, **When** un cliente
   consulte las horas disponibles de cualquier día futuro en la página pública, **Then** verá
   horas a partir de las 9:00 y la última será las 17:00, cada 15 minutos (spec 001).
4. **CA-04** — **Given** un negocio que no se pudo guardar por un dato inválido, **When** la
   persona vea el error, **Then** no se habrá creado ni el negocio, ni sus servicios, ni su horario.

---

### User Story 2 - La persona sabe que debe revisar el horario (Priority: P1)

Al agregar el negocio, la pantalla avisa que el negocio abrirá todos los días de 9:00 a.m. a
6:00 p.m. Después de guardarlo, la primera pantalla de la gestión lo recuerda con un enlace a
Horarios, para que la persona lo ajuste a su horario real.

**Why this priority**: Un horario que no es el real hace que los clientes pidan citas a horas en
que el negocio está cerrado. La persona tiene que saber que existe y dónde cambiarlo.

**Independent Test**: Abrir "Agrega tu negocio" y leer el aviso. Guardar el negocio y comprobar
que la agenda muestra el recordatorio con el enlace a Horarios.

**Acceptance Scenarios**:

1. **CA-05** — **Given** la pantalla "Agrega tu negocio", **When** se abra, **Then** dirá que el
   negocio se creará con los servicios más comunes y abierto todos los días de 9:00 a.m. a
   6:00 p.m., y que ambos se cambian después en Servicios y en Horarios.
2. **CA-06** — **Given** la persona acaba de guardar el negocio, **When** llegue a la agenda,
   **Then** verá el aviso "Tu negocio abre todos los días de 9:00 a.m. a 6:00 p.m. Cámbialo en
   Horarios si no es tu horario real." con un enlace a Horarios.
3. **CA-07** — **Given** el aviso de CA-06, **When** la persona pulse el enlace, **Then** llegará a
   Horarios de ese negocio y podrá editar o eliminar los rangos como hoy (spec 001, CA-03 a CA-06).
4. **CA-08** — **Given** la persona ya vio el aviso, **When** vuelva más tarde a la agenda (otra
   pestaña de la gestión, otro día o después de recargar), **Then** el aviso no aparecerá otra
   vez.

---

### Edge Cases

- **La persona borra todos los rangos en Horarios**: se permite, como hoy. La página pública deja
  de ofrecer horas.
- **Negocios creados antes de esta spec**: se quedan como están; no reciben el horario por defecto.
- **Un día de hoy, ya pasadas las 9:00**: la página pública ofrece solo las horas que aún no han
  pasado, como hoy (spec 001).
- **La persona agrega un segundo negocio**: también empieza con el horario por defecto y ve el
  aviso.
- **El cupo por hora**: no cambia; el negocio nuevo empieza con cupo 1, como hoy (spec 001).

## Requirements *(mandatory)*

### Functional Requirements

- **RF-01**: Al guardar un negocio nuevo, el sistema MUST crearle un rango de atención de 9:00 a
  18:00 para cada uno de los siete días de la semana, en la hora de República Dominicana.
- **RF-02**: El horario MUST guardarse junto con el negocio, sus servicios por defecto y el acceso
  del creador, en un solo paso: o se guarda todo, o nada (spec 004, RF-09).
- **RF-03**: El horario por defecto MUST ser igual a uno escrito a mano en Horarios. La persona
  MUST poder editarlo o eliminarlo con las reglas de siempre.
- **RF-04**: "Agrega tu negocio" MUST avisar, antes de guardar, que el negocio abrirá todos los días
  de 9:00 a.m. a 6:00 p.m. y que eso se cambia en Horarios.
- **RF-05**: Justo después de guardar, la primera pantalla de la gestión MUST mostrar el
  recordatorio de CA-06 con un enlace a Horarios de ese negocio. Se muestra una sola vez.
- **RF-06**: Los textos nuevos MUST estar en español y leerse bien en celular y escritorio
  (Principios II y VI).

### Key Entities *(include if feature involves data)*

- **Negocio** (sin cambios de datos): al crearse recibe, además de los 11 servicios por defecto,
  siete rangos de atención de 9:00 a 18:00.
- **Rango de atención** (sin cambios): día de la semana, hora de apertura y hora de cierre (spec
  001). Los del horario por defecto no se distinguen de los escritos a mano.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Un negocio recién creado ofrece horas en su página pública los 7 días de la semana,
  sin que la persona configure nada.
- **SC-002**: El 100 % de las personas que agregan un negocio ven el aviso del horario antes de
  guardar y el recordatorio justo después.
- **SC-003**: Desde el recordatorio, la persona llega a Horarios con un toque y cambia un día en
  menos de 1 minuto.
- **SC-004**: Los criterios CA-01 a CA-08 se cumplen al recorrerlos a mano en la app, en escritorio
  y en celular.

## Assumptions

- "Todos los días" significa de lunes a domingo, los siete.
- "Se le notificaría al registrarse" se entiende como al registrar el negocio: un aviso en "Agrega
  tu negocio" y un recordatorio en la primera pantalla después de guardarlo. No se envía ningún
  mensaje al teléfono ni al correo.
- "Luego él tendría que modificarlo" significa que cambiar el horario queda a cargo de la persona
  en Horarios. La app no la obliga a revisarlo antes de recibir citas: el negocio queda abierto
  desde que se crea.
- El horario por defecto es fijo (9:00 a 18:00); no se configura en ningún lugar.
- No se pide ningún dato nuevo a la persona (Principio V).
- Fuera de alcance: elegir otro horario al agregar el negocio, copiar el horario de otro negocio,
  y recordar el aviso más de una vez.
