# Research: Reservar sin elegir un servicio

## §1 Cómo guardar una cita sin servicio

- **Decision**: la migración `V7__booking_optional_service.sql` quita el `NOT NULL` de
  `booking.service_id`. Una cita sin servicio tiene `service_id = NULL`. En la entidad, `Booking.service`
  pasa a `optional = true` y `@JoinColumn(nullable = true)`. `ends_at` se sigue guardando al crear la
  cita: inicio + 60 minutos.
- **Rationale**: `NULL` es exactamente "sin servicio indicado". Las citas existentes conservan su
  servicio y no se tocan (spec, casos límite). Como `ends_at` ya se guarda y nunca se recalcula
  (spec 001), la agenda y el seguimiento no necesitan saber de dónde salió la duración.
- **Alternatives considered**: un servicio oculto "Sin servicio" de 60 minutos en cada negocio.
  Evita el `NULL`, pero aparecería en la lista de Servicios, en Facturación y en el historial de
  clientes, y habría que crearlo para los negocios existentes. Descartado (Principio I).

## §2 Dónde vive la duración de 60 minutos

- **Decision**: una constante `AvailabilityService.NO_SERVICE_MINUTES = 60` y un método estático
  `AvailabilityService.durationMinutes(ServiceOffering service)` que devuelve 60 si `service` es
  `null` y la duración del servicio si no. `availableStarts` y `checkSlot` mantienen su firma
  y aceptan `service == null`; por dentro usan `durationMinutes(service)`. Al crear una cita,
  `endsAt = startsAt + durationMinutes(service)`.
- **Rationale**: `AvailabilityService` ya es "el único lugar donde viven las reglas de los horarios"
  (spec 001, research §5). Las tres llamadas que crean o aprueban citas (solicitud pública, reserva
  manual y aprobación) pasan por ahí sin cambiar de forma. Las pruebas existentes siguen igual.
- **Alternatives considered**: cambiar las firmas para recibir los minutos (`int durationMinutes`)
  en lugar del servicio. Es más "puro", pero obliga a tocar todas las llamadas y pruebas sin ganar
  nada. Descartada. Hacer la duración configurable por negocio: la spec la fija en 60 (Q1 → A).

## §3 Aprobar una solicitud sin servicio

- **Decision**: `BookingService.approve` no cambia de lógica: llama
  `checkSlot(business, booking.service, booking.startsAt)` y, sin servicio, se valida con 60 minutos
  (RF-07).
- **Rationale**: es la misma regla que se usó al ofrecer la hora, así que una solicitud que se pudo
  pedir se puede aprobar mientras el horario siga libre.
- **Alternatives considered**: validar con `endsAt - startsAt` guardado en la cita. Cambiaría
  también el comportamiento de las citas con servicio (hoy usan la duración actual del servicio).
  Fuera de alcance (Principio III).

## §4 Consultas que leen el servicio de la cita

- **Decision**: las dos consultas con `join fetch b.service` (lista de la agenda en
  `BookingResource.list` y `BookingService.find`) pasan a `left join fetch b.service`. Las vistas
  devuelven `serviceName = null` cuando no hay servicio: `BookingView.of` y
  `PublicResource.status` dejan de leer `b.service.name` sin comprobar que haya servicio.
- **Rationale**: con `join fetch` (inner join), una cita sin servicio desaparecería de la agenda y
  no se podría aprobar. Es el único cambio necesario en las consultas.
- **Alternatives considered**: devolver el texto "Sin servicio indicado" desde el servidor. Mezcla un
  texto de pantalla con un dato; el frontend ya decide los textos. Se devuelve `null` y el frontend
  muestra el texto (RF-06).

## §5 API: `serviceId` opcional

- **Decision**: en los cuatro puntos que hoy exigen `serviceId`:
  - `GET /public/businesses/{slug}/availability`
  - `POST /public/businesses/{slug}/requests`
  - `GET /businesses/{id}/availability`
  - `POST /businesses/{id}/bookings`

  `serviceId` ausente o `null` significa "sin servicio". Si viene, se valida como hoy (activo y del
  mismo negocio) y se responde el mismo error si no lo es. Se elimina el mensaje "Elige un
  servicio." del `POST` público y "Selecciona un servicio del negocio que estás gestionando." deja
  de salir cuando el servicio falta (sigue saliendo cuando es inválido).
- **Rationale**: es el cambio mínimo y compatible: los clientes que ya mandan `serviceId` reciben
  exactamente lo mismo (CA-06, CA-08).
- **Alternatives considered**: un valor especial (`serviceId=0` o `"none"`). Sin ventaja sobre
  omitirlo. Descartado.

## §6 Página pública

- **Decision**: en `public/business.page.ts`:
  - El paso 1 se titula "1. Elige un servicio (opcional)", con la nota "Si no eliges uno,
    reservamos 1 hora." La lista de servicios sigue igual.
  - Tocar el servicio ya elegido lo quita, y aparece un botón "Quitar servicio" mientras haya uno
    elegido (RF-02, CA-07).
  - El paso 2, "Elige fecha y hora", se muestra siempre, sin esperar a que haya servicio. Las horas
    se cargan al abrir la página con la fecha de hoy, y se recargan al cambiar la fecha o el
    servicio. Al recargar se borra la hora elegida, como hoy.
  - `api.availability` y `api.request` mandan `serviceId` solo si hay servicio.
  - El mensaje de confirmación muestra "Sin servicio indicado" si no se eligió servicio.
  - Si el negocio no tiene servicios, la nota "Este negocio todavía no tiene servicios disponibles."
    se mantiene, pero las horas se ofrecen igual (caso límite de la spec).
- **Rationale**: el cambio más pequeño de la pantalla actual: mismo orden, misma lista, el
  servicio deja de bloquear el resto.
- **Alternatives considered**: mover el servicio después de elegir la hora. Cambia todo el orden de
  la página y obliga a validar que el servicio quepa en la hora ya elegida. Descartado.

## §7 Reserva manual, agenda y seguimiento

- **Decision**:
  - En `manager/manual-booking.page.ts`, la primera opción del selector pasa a "Sin servicio
    (1 hora)" con valor `null`. Las horas disponibles se muestran en cuanto hay fecha, con o sin
    servicio. Desaparece la validación local "Selecciona un servicio…".
  - En `manager/agenda.page.ts` (tres lugares) y en `public/request-status.page.ts`, se muestra
    `serviceName ?? 'Sin servicio indicado'`.
  - Los tipos `serviceName` de `core/models.ts` y `public/public-api.service.ts` pasan a
    `string | null`.
- **Rationale**: RF-06 y RF-10 con los componentes que ya existen; nada nuevo en la interfaz salvo
  la opción y los textos.
- **Alternatives considered**: un componente o pipe compartido para el texto. Son cuatro usos de una
  expresión de una línea; no vale la pena (Principio I).

## §8 Pruebas

- **Decision**: una prueba nueva `backend/src/test/java/com/capilo/booking/OptionalServiceTest.java`
  (`@QuarkusTest` + REST Assured) que cubre:
  - horas sin servicio con un bloqueo (CA-04);
  - solicitud sin servicio y su seguimiento con `serviceName` nulo (CA-02, CA-03);
  - horario tomado (CA-05);
  - aprobación sin servicio y su efecto en el cupo (CA-10, CA-11);
  - reserva manual sin servicio, válida y fuera de horario (CA-12, CA-13);
  - un `serviceId` inválido, que sigue dando el error de siempre.

  `AvailabilityServiceTest` suma un caso con `service = null` para la regla de los 60 minutos.
- **Rationale**: sigue el estilo de las pruebas existentes. Lo visual (CA-01, CA-06 a CA-09) se
  comprueba a mano con el [quickstart](quickstart.md) (Principio IV).
