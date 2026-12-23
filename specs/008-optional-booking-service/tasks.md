---

description: "Task list for 008-optional-booking-service"
---

# Tasks: Reservar sin elegir un servicio

**Input**: Design documents from `specs/008-optional-booking-service/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/rest-api.md, quickstart.md

**Tests**: Se incluyen para el backend, como en las specs 006 y 007 (research §8). La regla de los 60
minutos, el cupo y los errores se comprueban mejor por API. Herramientas: `@QuarkusTest` y REST
Assured. Lo visual se comprueba con el [quickstart](quickstart.md).

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1–US4)
- Rutas de la app web: `backend/src/`, `frontend/src/`

---

## Phase 1: Setup (Shared Infrastructure)

Sin tareas: no hay dependencias nuevas ni configuración (plan → Primary Dependencies).

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: que una cita pueda existir sin servicio y que la regla de 60 minutos viva en un solo
lugar. Lo usan las cuatro historias.

- [X] T001 Create backend/src/main/resources/db/migration/V7__booking_optional_service.sql with `ALTER TABLE booking ALTER COLUMN service_id DROP NOT NULL;`, as in data-model.md → `Booking.service`. It does not change existing rows.
- [X] T002 Make the service optional in backend/src/main/java/com/capilo/booking/Booking.java, per data-model.md → `Booking.service` (`@ManyToOne(fetch = LAZY, optional = true)`, `@JoinColumn(name = "service_id")` without `nullable = false`). Update the `endsAt` comment to data-model.md → `Booking.endsAt` (service duration, or 60 min without a service).
- [X] T003 [P] In backend/src/main/java/com/capilo/schedule/AvailabilityService.java add `public static final int NO_SERVICE_MINUTES = 60` and `public static int durationMinutes(ServiceOffering service)` (60 when `service == null`, else `service.durationMinutes`). Use it in `availableStarts` and `checkSlot` instead of `service.durationMinutes`, so both accept `service == null` without changing their signatures (research §2). Update their Javadoc.
- [X] T004 [P] Switch `join fetch b.service` to `left join fetch b.service` in `BookingResource.list` (backend/src/main/java/com/capilo/booking/BookingResource.java) and in `BookingService.find` (backend/src/main/java/com/capilo/booking/BookingService.java). Make `BookingView.of` return `serviceName = null` when `b.service == null` (research §4).
- [X] T005 [P] Make `TestData.booking(...)` in backend/src/test/java/com/capilo/TestData.java accept `service == null`, computing `endsAt` with `AvailabilityService.durationMinutes(service)`, so tests can create bookings without a service.

**Checkpoint**: la app arranca y Flyway aplica V7; `./mvnw test` sigue en verde sin cambios de comportamiento.

---

## Phase 3: User Story 1 - El cliente pide una cita sin elegir servicio (Priority: P1) 🎯 MVP

**Goal**: en la página pública, ver horas y enviar una solicitud sin elegir servicio, y ver "Sin
servicio indicado" en la confirmación y el seguimiento.

**Independent Test**: quickstart §1: elegir una fecha sin tocar los servicios, elegir una hora,
enviar y abrir el enlace de seguimiento.

### Tests for User Story 1

- [X] T006 [P] [US1] Add `noServiceUsesSixtyMinutes` to backend/src/test/java/com/capilo/schedule/AvailabilityServiceTest.java: a Monday open 09:00–18:00 with a block 13:00–14:00. `availableStarts(business, null, monday)` gives 09:00–12:00 and 14:00–17:00 every 15 minutes. `checkSlot(business, null, 17:15)` returns `OUTSIDE_HOURS` (CA-04).
- [X] T007 [US1] Create backend/src/test/java/com/capilo/booking/OptionalServiceTest.java (`@QuarkusTest`, REST Assured, helpers from `TestData`) with the public cases from contracts/rest-api.md:
  - `GET /api/public/businesses/{slug}/availability?date=` without `serviceId` returns the 60-minute slots (CA-01, CA-04).
  - `POST /api/public/businesses/{slug}/requests` without `serviceId` → `201`, `PENDING`. The stored booking has `service == null` and `endsAt = startsAt + 60 min` (data-model.md → `Booking.service`, `Booking.endsAt`) (CA-02).
  - `GET /api/public/requests/{token}` → `serviceName` is `null` (CA-03).
  - The same request when the hour's quota is taken by a confirmed booking → `409` "Ese horario ya no está disponible. Elige otro." (CA-05).
  - An invalid or inactive `serviceId` still gives `400` "Elige un servicio de este negocio." in both endpoints.

### Implementation for User Story 1

- [X] T008 [US1] In backend/src/main/java/com/capilo/publicsite/PublicResource.java (research §5):
  - `activeService` returns `null` when `serviceId == null` and keeps the current error when it comes and is invalid.
  - `request` drops the "Elige un servicio." check, sets `booking.service` to the optional service and `endsAt = startsAt + AvailabilityService.durationMinutes(service)`, per data-model.md → `Booking.endsAt`.
  - `status` returns `serviceName = null` when there is no service.
  - Keep `input == null` failing on `startsAt` ("Elige un horario.").
- [X] T009 [P] [US1] In frontend/src/app/public/public-api.service.ts:
  - make `serviceId` optional (`serviceId?: number | null`) in the request input;
  - type `serviceName` as `string | null` in the request status;
  - make `availability(slug, serviceId: number | null, date)` set the `serviceId` param only when it is not null.
- [X] T010 [US1] In frontend/src/app/public/business.page.ts (research §6):
  - title the first step "1. Elige un servicio (opcional)" and add the note "Si no eliges uno, reservamos 1 hora.";
  - always show "2. Elige fecha y hora" (remove the `@if (service())` around it) and load the slots on init with today's date;
  - make `loadSlots` work with or without a service;
  - send `serviceId: this.service()?.id ?? null` on submit;
  - show `service()?.name ?? 'Sin servicio indicado'` in the confirmation;
  - keep the "no services" note, but still offer times.
- [X] T011 [P] [US1] In frontend/src/app/public/request-status.page.ts show `r.serviceName ?? 'Sin servicio indicado'` (RF-06, CA-03).

**Checkpoint**: quickstart §1 pasa (salvo el paso 1.5, que usa la aprobación de US3); T006 y T007 en verde.

---

## Phase 4: User Story 2 - El cliente que sí elige un servicio sigue igual (Priority: P1)

**Goal**: el camino con servicio da lo mismo que antes, y el cliente puede quitar el servicio
elegido.

**Independent Test**: quickstart §2: elegir un servicio de 90 minutos, comparar las horas, quitarlo y
ver que cambian.

### Tests for User Story 2

- [X] T012 [US2] Add to backend/src/test/java/com/capilo/booking/OptionalServiceTest.java a case with a 90-minute service:
  - `availability` with its `serviceId` gives the same slots as `AvailabilityService.availableStarts(business, service, date)`, with the last start before a 13:00 block at 11:30 (CA-06);
  - a request with that `serviceId` stores the service, and `GET /api/public/requests/{token}` returns its `serviceName` (CA-08).

### Implementation for User Story 2

- [X] T013 [US2] In frontend/src/app/public/business.page.ts:
  - tapping the selected service again clears it (`chooseService` toggles);
  - add a "Quitar servicio" secondary button, shown while a service is selected, that clears it.

  Both reload the slots and clear the chosen time (RF-02, CA-07).

**Checkpoint**: quickstart §2 pasa; T012 en verde.

---

## Phase 5: User Story 3 - El gestor ve y decide las solicitudes sin servicio (Priority: P2)

**Goal**: la agenda muestra "Sin servicio indicado" y aprobar una solicitud sin servicio sigue las
reglas de siempre con 60 minutos.

**Independent Test**: quickstart §3: aprobar en la agenda la solicitud sin servicio y comprobar que
ocupa el cupo.

### Tests for User Story 3

- [X] T014 [US3] Add to backend/src/test/java/com/capilo/booking/OptionalServiceTest.java (manager session via `TestData.login`):
  - `GET /api/businesses/{id}/bookings` includes the request without a service, with `serviceName` `null` and `endsAt` 60 minutes after `startsAt` (CA-09);
  - `POST .../bookings/{id}/approve` → `CONFIRMED` (CA-10);
  - afterwards, with quota 1, public `availability` for that day has no starts from 10:00 to 10:45 (CA-11);
  - approving a request without a service whose hour now overlaps a block → `409` with `AvailabilityService.BLOCKED`.

### Implementation for User Story 3

- [X] T015 [P] [US3] In frontend/src/app/core/models.ts type the booking's `serviceName` as `string | null`.
- [X] T016 [US3] In frontend/src/app/manager/agenda.page.ts show `b.serviceName ?? 'Sin servicio indicado'` in the three places that show `b.serviceName` (RF-06, CA-09).
- [X] T017 [US3] Confirm that `BookingService.approve` in backend/src/main/java/com/capilo/booking/BookingService.java needs no change beyond T003 and T004: it calls `checkSlot(business, booking.service, booking.startsAt)`, which now uses 60 minutes without a service (research §3). Update its comment if it mentions the service duration.

**Checkpoint**: quickstart §3 y el paso 1.5 pasan; T014 en verde.

---

## Phase 6: User Story 4 - El gestor crea una reserva manual sin servicio (Priority: P3)

**Goal**: en "Reserva manual", el servicio es opcional; sin él, la reserva dura 60 minutos.

**Independent Test**: quickstart §4: guardar una reserva manual sin servicio a las 15:00 y otra a las
17:15.

### Tests for User Story 4

- [X] T018 [US4] Add to backend/src/test/java/com/capilo/booking/OptionalServiceTest.java:
  - `GET /api/businesses/{id}/availability?date=` without `serviceId` returns the 60-minute slots;
  - `POST /api/businesses/{id}/bookings` without `serviceId` at 15:00 → `201`, `CONFIRMED`, `serviceName` `null`, `endsAt` 16:00 (data-model.md → `Booking.endsAt`) (CA-12);
  - the same at 17:15 → `409` "El horario está fuera del horario de atención." (CA-13);
  - an invalid `serviceId` still → `400` "Selecciona un servicio del negocio que estás gestionando."

### Implementation for User Story 4

- [X] T019 [P] [US4] In backend/src/main/java/com/capilo/schedule/ManagerAvailabilityResource.java accept a missing `serviceId` (pass `null` to `availableStarts`). Keep the current error when it comes and is invalid.
- [X] T020 [US4] In backend/src/main/java/com/capilo/booking/BookingService.java `createManual`:
  - look up the service only when `serviceId != null`, keeping the current error when it is invalid;
  - set `booking.service` to it or `null` (data-model.md → `Booking.service`);
  - compute `endsAt` with `AvailabilityService.durationMinutes(service)` (data-model.md → `Booking.endsAt`).
- [X] T021 [US4] In backend/src/main/java/com/capilo/booking/BookingResource.java `createManual`, a `null` body fails on `startsAt` ("Elige un horario.") instead of `serviceId` (contracts/rest-api.md).
- [X] T022 [P] [US4] In frontend/src/app/manager/manager-api.service.ts:
  - make `serviceId` optional (`number | null`) in the manual booking input;
  - make `availability(businessId, serviceId: number | null, date)` set the param only when not null.
- [X] T023 [US4] In frontend/src/app/manager/manual-booking.page.ts (research §7):
  - change the first option to "Sin servicio (1 hora)" (`[ngValue]="null"`);
  - load and show the available times as soon as there is a date (drop the `serviceId` conditions in `loadSlots` and in the template);
  - remove the local "Selecciona un servicio…" validation.

**Checkpoint**: quickstart §4 pasa; T018 en verde.

---

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T024 [P] Update README.md:
  - in the client bullet, say the service is optional (a booking without one takes 1 hour);
  - in the manager bullet, say manual bookings can be made without a service;
  - add `specs/008-optional-booking-service/` to the structure table;
  - add a "Spec 008" note: `V7__booking_optional_service.sql` only makes the service optional, and existing bookings keep theirs.
- [X] T025 Run `cd backend && ./mvnw test` (Windows: `mvnw.cmd test`) and fix any failure.
- [ ] T026 Walk through specs/008-optional-booking-service/quickstart.md §1–§5 on desktop and at 390 px (Principios IV y VI).

---

## Dependencies & Execution Order

### Phase Dependencies

- **Foundational (Phase 2)**: T001 → T002. T003, T004 and T005 can run in parallel after T002. Blocks every story.
- **US1 (Phase 3)**: after Phase 2.
- **US2 (Phase 4)**: after US1, because T013 builds on the page from T010 and T012 shares the test file with T007.
- **US3 (Phase 5)**: after Phase 2. Its tests need a request without a service, so they are easiest after T008. The frontend tasks (T015, T016) are independent.
- **US4 (Phase 6)**: after Phase 2; independent of US1–US3, except the shared test file.
- **Polish (Phase 7)**: after the desired stories.

### Within Each User Story

- Tests first; they should fail before the implementation.
- Backend before frontend inside each story.
- T007, T012, T014 and T018 edit the same file (`OptionalServiceTest.java`): do them in order.

### Parallel Opportunities

- Phase 2: T003, T004 and T005.
- US1: T006 with T007; T009 and T011 with T008.
- US3: T015 with T014.
- US4: T019 and T022 with T020 and T021.
- US3 and US4 can be worked on in parallel after Phase 2.

---

## Parallel Example: User Story 1

```text
Task: "T006 Add noServiceUsesSixtyMinutes to AvailabilityServiceTest.java"
Task: "T007 Create OptionalServiceTest.java with the public cases"

Task: "T009 Optional serviceId in frontend/src/app/public/public-api.service.ts"
Task: "T011 'Sin servicio indicado' in frontend/src/app/public/request-status.page.ts"
```

---

## Implementation Strategy

### MVP First

1. Phase 2 (T001–T005).
2. US1 (T006–T011). **STOP and VALIDATE** with quickstart §1. The client can already book without
   a service.

### Incremental Delivery

1. Foundation → US1 (MVP).
2. US2: quitar el servicio y confirmar que el camino con servicio no cambió.
3. US3: el gestor ve y aprueba las solicitudes sin servicio.
4. US4: reserva manual sin servicio.
5. Polish: README, pruebas y quickstart completo.

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- Commit after each task or logical group
- Avoid: vague tasks, same file conflicts, cross-story dependencies that break independence
