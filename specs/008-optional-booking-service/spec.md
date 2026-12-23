# Feature Specification: Reservar sin elegir un servicio

**Feature Branch**: `008-optional-booking-service`

**Created**: 2026-12-23

**Status**: Draft

**Input**: User description: "Se debe modificar la funcionalidad de solicitar los horarios disponibles, quisiera que no sea necesario que el cliente seleccione el servicio para poder consultar los horarios y hacer la reserva. La seleccion de un servicio para la reserva debe ser opcional"

Cambia "Solicitar una reserva sin cuenta" de la [spec 001](../001-capilo-booking-v0/spec.md) (HU4,
RF-10 a RF-13 y RF-34). Hoy el cliente final tiene que elegir un servicio antes de ver los horarios,
porque la duración del servicio decide qué horas caben. Con esta spec, el cliente puede ver los
horarios y pedir la cita sin elegir servicio. Si elige uno, todo funciona como hoy. También cambia
"Crear una reserva manual" (spec 001, HU6, RF-17 y RF-18): el gestor puede crearla sin servicio.

## Clarifications

### Session 2026-12-23

- Q: ¿Cuántos minutos ocupa una cita sin servicio? → A: 60 minutos fijos, para todos los negocios
  (RF-03).
- Q: ¿La reserva manual del gestor también puede hacerse sin servicio? → A: Sí, elegir el servicio
  también es opcional en "Reserva manual" (US4, RF-10).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - El cliente pide una cita sin elegir servicio (Priority: P1)

El cliente abre la página pública del negocio, elige una fecha y ve de inmediato las horas
disponibles, sin haber elegido ningún servicio. Elige una hora, deja su nombre y su teléfono, y
envía la solicitud. Recibe el mismo mensaje y el mismo enlace de seguimiento que hoy.

**Why this priority**: Muchos clientes no saben qué servicio necesitan, o lo deciden en el salón.
Obligarlos a elegir uno antes de ver las horas los frena o los hace elegir cualquiera.

**Independent Test**: Abrir la página pública de un negocio, elegir una fecha sin tocar los
servicios, elegir una hora y enviar la solicitud con nombre y teléfono. La solicitud queda
Pendiente y su enlace de seguimiento funciona.

**Acceptance Scenarios**:

1. **CA-01** — **Given** la página pública de un negocio con horario de atención, **When** el
   cliente elija una fecha sin haber elegido un servicio, **Then** verá las horas disponibles de
   ese día, cada 15 minutos (:00, :15, :30, :45).
2. **CA-02** — **Given** el cliente no eligió servicio y eligió una hora disponible, **When** envíe
   la solicitud con nombre y teléfono válidos, **Then** quedará registrada como Pendiente y verá el
   mismo mensaje y el mismo enlace de seguimiento que hoy (spec 001, RF-13 y RF-34).
3. **CA-03** — **Given** una solicitud sin servicio, **When** el cliente abra su enlace de
   seguimiento, **Then** verá el negocio, "Sin servicio indicado", la fecha, la hora y el estado.
4. **CA-04** — **Given** un negocio abierto de 9:00 a 18:00, con un bloqueo de 13:00 a 14:00 y
   sin citas confirmadas, **When** el cliente consulte sin servicio las horas de un día futuro,
   **Then** verá horas de 9:00 a 12:00 y de 14:00 a 17:00, cada 15 minutos: una cita sin servicio
   ocupa 60 minutos, debe caber completa en el horario y no puede tocar el bloqueo (spec 001,
   RF-06, RF-08 y RF-11).
5. **CA-05** — **Given** el cliente no eligió servicio y otra persona tomó esa hora antes,
   **When** envíe la solicitud, **Then** verá "Ese horario ya no está disponible. Elige otro." y
   sus datos se conservarán, como hoy.

---

### User Story 2 - El cliente que sí elige un servicio sigue igual (Priority: P1)

El cliente que ya sabe qué quiere elige el servicio, como hoy. Las horas se calculan con la
duración de ese servicio y la solicitud lo lleva.

**Why this priority**: Elegir el servicio sigue siendo útil para el negocio y para el cliente. El
cambio no debe empeorar el camino de hoy.

**Independent Test**: Elegir un servicio de 90 minutos y una fecha: las horas ofrecidas son las de
hoy para ese servicio. Quitar el servicio elegido: las horas cambian a las de una cita sin
servicio.

**Acceptance Scenarios**:

1. **CA-06** — **Given** el cliente eligió un servicio, **When** consulte las horas de una fecha,
   **Then** verá las mismas horas que hoy para ese servicio (spec 001, RF-11).
2. **CA-07** — **Given** el cliente eligió un servicio, **When** lo quite y deje la página sin
   servicio, **Then** las horas se recalcularán como las de una cita sin servicio, y si la hora que
   había elegido ya no aparece, tendrá que elegir otra.
3. **CA-08** — **Given** el cliente eligió un servicio y una hora, **When** envíe la solicitud,
   **Then** la solicitud llevará ese servicio, como hoy.

---

### User Story 3 - El gestor ve y decide las solicitudes sin servicio (Priority: P2)

En la agenda, el gestor ve las solicitudes sin servicio con el texto "Sin servicio indicado" en el
lugar del servicio. Las aprueba o las rechaza como cualquier otra.

**Why this priority**: Sin esto, el gestor no sabe que la solicitud no trae servicio ni cuánto
tiempo ocupa. Es necesario, pero solo después de que existan esas solicitudes.

**Independent Test**: Enviar una solicitud sin servicio desde la página pública, abrir la agenda
del negocio y aprobarla. Se ve "Sin servicio indicado" y ocupa el cupo de esa hora.

**Acceptance Scenarios**:

1. **CA-09** — **Given** una solicitud sin servicio, **When** el gestor abra la agenda, **Then**
   la verá con "Sin servicio indicado", el nombre y teléfono del cliente, la fecha, la hora de
   inicio y la de fin.
2. **CA-10** — **Given** una solicitud Pendiente sin servicio, **When** el gestor la apruebe,
   **Then** se validarán el horario de atención, los bloqueos y el cupo con la duración de una cita
   sin servicio, como con cualquier otra (spec 001, RF-15 y RF-16).
3. **CA-11** — **Given** una cita confirmada sin servicio a las 10:00 y un negocio con cupo 1,
   **When** un cliente consulte las horas de ese día, **Then** no se ofrecerán horas que empiecen
   entre las 10:00 y las 10:45.

---

### User Story 4 - El gestor crea una reserva manual sin servicio (Priority: P3)

En "Reserva manual", el gestor puede dejar el servicio sin elegir, por ejemplo cuando un cliente
llama sin saber qué se va a hacer. La reserva se guarda Confirmada, como hoy, y ocupa 60 minutos.

**Why this priority**: El pedido habla sobre todo del cliente. Extenderlo al gestor mantiene la app
coherente, pero va después de la página pública.

**Independent Test**: En "Reserva manual", dejar el servicio vacío, elegir fecha y hora, guardar.
La reserva queda Confirmada con "Sin servicio indicado".

**Acceptance Scenarios**:

1. **CA-12** — **Given** el gestor no eligió servicio en "Reserva manual", **When** guarde una
   reserva con nombre, teléfono y una hora válida, **Then** quedará Confirmada con "Sin servicio
   indicado", de 60 minutos.
2. **CA-13** — **Given** un negocio que cierra a las 18:00, **When** el gestor guarde sin servicio
   una reserva manual a las 17:15, **Then** verá "El horario está fuera del horario de atención." y
   sus datos se conservarán, como hoy (spec 001, RF-18).

---

### Edge Cases

- **El negocio no tiene servicios activos**: la página pública ya no se queda sin horas; el cliente
  puede pedir una cita sin servicio.
- **El servicio elegido se desactiva mientras el cliente llena la solicitud**: se rechaza como hoy
  ("Elige un servicio de este negocio."). El cliente puede quitar el servicio y enviarla sin él.
- **Una hora que cabe para una cita sin servicio pero no para el servicio elegido** (o al revés):
  las horas ofrecidas siempre dependen de lo que el cliente tenga elegido en ese momento.
- **Solicitudes y reservas creadas antes de esta spec**: no cambian; todas tienen servicio.
- **Facturación**: una cita sin servicio no cambia la factura. El gestor sigue agregando los
  servicios a mano al facturar (spec 006).
- **Cambiar la duración de una cita sin servicio después**: no afecta las citas ya guardadas; su
  hora de fin no se recalcula, igual que con los servicios (spec 001).

## Requirements *(mandatory)*

### Functional Requirements

- **RF-01**: La página pública MUST mostrar las horas disponibles de una fecha aunque el cliente no
  haya elegido un servicio.
- **RF-02**: Elegir un servicio en la página pública MUST ser opcional, y el cliente MUST poder
  quitar el que eligió.
- **RF-03**: Una cita sin servicio MUST ocupar 60 minutos, en todos los negocios; no se configura.
  Esa duración MUST usarse para calcular las horas disponibles y la hora de
  fin, con las mismas reglas que un servicio: horario de atención, bloqueos, cupo por hora, horas
  pasadas y cuadrícula de 15 minutos (spec 001, RF-06, RF-08, RF-11 y RF-15).
- **RF-04**: Si el cliente eligió un servicio, las horas disponibles y la hora de fin MUST
  calcularse con la duración de ese servicio, como hoy.
- **RF-05**: El sistema MUST permitir registrar una solicitud sin servicio, con nombre y teléfono
  válidos y una hora disponible. Antes de guardarla MUST volver a validar que la hora siga
  disponible (spec 001, RF-12).
- **RF-06**: Donde hoy se muestra el servicio de una cita (página de seguimiento, agenda y
  solicitudes del gestor), una cita sin servicio MUST mostrar "Sin servicio indicado".
- **RF-07**: Aprobar o rechazar una solicitud sin servicio MUST seguir las reglas de siempre,
  usando la duración de RF-03 (spec 001, RF-15 y RF-16).
- **RF-08**: Las citas confirmadas sin servicio MUST contar en el cupo de la hora en que empiezan,
  como cualquier otra.
- **RF-09**: Los textos nuevos MUST estar en español y leerse bien en celular y escritorio
  (Principios II y VI).
- **RF-10**: En "Reserva manual", elegir un servicio MUST ser opcional para el gestor. Sin servicio,
  la reserva MUST guardarse con 60 minutos y validar horario de atención, bloqueos y cupo como hoy
  (spec 001, RF-17 y RF-18).

### Key Entities *(include if feature involves data)*

- **Solicitud o reserva**: el servicio pasa a ser opcional. Sin servicio, su hora de fin es la
  hora de inicio más la duración de RF-03. Las que ya existen no cambian.
- **Servicio** (sin cambios): sigue con nombre, duración y precio.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Un cliente puede ver horas disponibles con dos toques (abrir la página y elegir la
  fecha), sin elegir un servicio.
- **SC-002**: Un cliente puede enviar una solicitud sin servicio en menos de 1 minuto desde que
  abre la página pública.
- **SC-003**: Un negocio sin servicios activos recibe solicitudes en su página pública.
- **SC-004**: El 100 % de las citas sin servicio se ven como "Sin servicio indicado" en el
  seguimiento y en la agenda, nunca como un espacio vacío.
- **SC-005**: Los criterios CA-01 a CA-13 se cumplen al recorrerlos a mano en la app, en escritorio
  y en celular.

## Assumptions

- "Hacer la reserva" se refiere a la solicitud que el cliente envía en la página pública, que sigue
  quedando Pendiente hasta que el gestor la apruebe, y a la reserva manual del gestor, que sigue
  quedando Confirmada, como hoy.
- La duración de 60 minutos es fija y la misma para todos los negocios; no hay pantalla para
  cambiarla.
- El gestor no asigna un servicio al aprobar una solicitud sin servicio. Si quiere registrar qué
  se hizo, lo hace al facturar (spec 006).
- No se pide ningún dato nuevo al cliente (Principio V).
- La lista de servicios sigue visible en la página pública, con duración y precio, para quien
  quiera elegir uno.
- Fuera de alcance: elegir varios servicios en una misma cita, cambiar el servicio de una cita ya
  guardada y que el cliente escriba lo que quiere en texto libre.
