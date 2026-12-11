---

description: "Task list for Capilo V0 implementation"
---

# Tasks: Capilo V0 — Reservas para salones de belleza

**Input**: Design documents from `specs/001-capilo-booking-v0/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md),
[data-model.md](data-model.md), [contracts/rest-api.md](contracts/rest-api.md),
[quickstart.md](quickstart.md)

**Tests**: The spec does not request TDD. Only the automated tests the plan relies on are
included: slot rules (CA-05, CA-09, CA-16), access control (CA-30–CA-33, CA-37) and concurrent
confirmation (CA-18, CA-27), which a person cannot reliably check by hand. Everything else is
validated with [quickstart.md](quickstart.md).

**Organization**: One phase per user story, in spec priority order. Story labels keep the spec's
numbering: `[US9]` = HU9, `[US7]` = HU7, and so on.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: User story the task belongs to (HU number from spec.md)
- Backend root: `backend/src/main/java/com/capilo/`; frontend root: `frontend/src/app/`
- Code identifiers in English; every user-visible text in Spanish (constitution, Principle II)
- Every task that creates a page also registers its lazy route in frontend/src/app/app.routes.ts
  (one line; when [P] page tasks run together, merge the route lines at the end)

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Create both projects and wire them into one deployable app

- [X] T001 Create the Quarkus Maven project (groupId `com.capilo`, artifactId `capilo`, Java 21, Maven wrapper) with the extensions listed in plan.md → Primary Dependencies, in backend/pom.xml
- [X] T002 [P] Create the Angular project (standalone components, routing, plain CSS, no SSR) in frontend/ (frontend/angular.json, frontend/package.json)
- [X] T003 Configure backend/src/main/resources/application.properties: PostgreSQL datasource with Dev Services in dev/test; Flyway migrate-at-start; Quinoa `ui-dir=../frontend` with SPA routing (research §1); form auth with `post-location=/api/auth/login`, `username-parameter=email`, `password-parameter=password`, empty landing/login/error pages, cookie encryption key from `${CAPILO_SESSION_KEY}` (research §2); `quarkus.mailer.mock=true` for `%dev`/`%test` (research §8); `capilo.timezone=America/Santo_Domingo` (research §6). The `%test` profile may use a non-secret placeholder session key; no real secret in the file (Principle V)
- [X] T004 [P] Create .gitignore at the repository root ignoring backend/target/, frontend/node_modules/, frontend/dist/, frontend/.angular/ and .env files
- [X] T005 [P] Configure frontend/src/app/app.config.ts: `provideRouter`, `provideHttpClient(withInterceptors([...]))`, `LOCALE_ID` `es-DO` with `registerLocaleData` (research §12)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Schema, entities, security, slot rules and the frontend shell used by every story

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

### Schema and entities

- [X] T006 Create the full schema in backend/src/main/resources/db/migration/V1__initial_schema.sql for all tables in data-model.md, including: unique `AppUser.email`, `Business.slug`, `Booking.status_token`, `PasswordResetToken.token_hash`; CHECK constraints for `Business.hourly_quota` (default 1), `ServiceOffering.duration_minutes`, `ServiceOffering.price`, `OpeningHours.day_of_week`, `OpeningHours.closes_at`, `AvailabilityBlock.ends_at`, `AppUser.role`, `Booking.status`, `Booking.origin`; composite PK of `BusinessAccess`; index `(business_id, status, starts_at)` on booking — all per data-model.md
- [X] T007 [P] Create `AppUser` Panache entity annotated for `quarkus-security-jpa` (`@UserDefinition`, `@Username` on `AppUser.email`, `@Password` bcrypt on `AppUser.password_hash`, `@Roles` on `AppUser.role`) plus `AppUser.blocked`, per data-model.md, in backend/src/main/java/com/capilo/auth/AppUser.java
- [X] T008 [P] Create `Business` entity (`Business.name`, `Business.slug`, `Business.hourly_quota` per data-model.md) in backend/src/main/java/com/capilo/business/Business.java
- [X] T009 [P] Create `BusinessAccess` entity with composite key (`BusinessAccess.business_id`, `BusinessAccess.user_id`, per data-model.md) in backend/src/main/java/com/capilo/business/BusinessAccess.java
- [X] T010 [P] Create `ServiceOffering` entity (`ServiceOffering.name`, `ServiceOffering.duration_minutes`, `ServiceOffering.price`, `ServiceOffering.active` per data-model.md) in backend/src/main/java/com/capilo/catalog/ServiceOffering.java
- [X] T011 [P] Create `OpeningHours` entity (`OpeningHours.day_of_week`, `OpeningHours.opens_at`, `OpeningHours.closes_at` per data-model.md) in backend/src/main/java/com/capilo/schedule/OpeningHours.java
- [X] T012 [P] Create `AvailabilityBlock` entity (`AvailabilityBlock.starts_at`, `AvailabilityBlock.ends_at`, `AvailabilityBlock.reason` per data-model.md) in backend/src/main/java/com/capilo/schedule/AvailabilityBlock.java
- [X] T013 [P] Create `Booking` entity with `BookingStatus` and `BookingOrigin` enums (`Booking.business_id`, `Booking.service_id`, `Booking.client_name`, `Booking.client_phone`, `Booking.starts_at`, `Booking.ends_at`, `Booking.status`, `Booking.origin`, `Booking.status_token`, `Booking.decided_at` per data-model.md) in backend/src/main/java/com/capilo/booking/Booking.java
- [X] T014 [P] Create `PasswordResetToken` entity (`PasswordResetToken.user_id`, `PasswordResetToken.token_hash`, `PasswordResetToken.expires_at`, `PasswordResetToken.used_at` per data-model.md) in backend/src/main/java/com/capilo/auth/PasswordResetToken.java

### Shared backend infrastructure

- [X] T015 [P] Create `ApiError` record `{message, field}`, `BusinessRuleException` (→ 409) and exception mappers for bean validation (→ 400 with the Spanish message and field), not found (→ 404), forbidden (→ 403) per research §11, in backend/src/main/java/com/capilo/common/ApiError.java and backend/src/main/java/com/capilo/common/ApiExceptionMappers.java
- [X] T016 [P] Create `PlatformClock` (current `LocalDateTime` in `capilo.timezone`) and a quarter-hour check (minutes 00/15/30/45) in backend/src/main/java/com/capilo/common/PlatformClock.java
- [X] T017 [P] Create `PhoneNumbers.normalize/isValid` implementing research §10 for `Booking.client_phone` (data-model.md) in backend/src/main/java/com/capilo/common/PhoneNumbers.java
- [X] T018 Create a `SecurityIdentityAugmentor` that reloads `AppUser.blocked` (data-model.md) on every authentication (login and each cookie request, via `AuthenticationRequestContext.runBlocking`) and fails it when blocked, so both answer 401 (research §3); verify both cases, and if the augmentor cannot fail authentication fall back to a request filter and report it, in backend/src/main/java/com/capilo/auth/BlockedAccountAugmentor.java
- [X] T019 Create `BusinessAccessGuard.requireAccess(businessId)` that checks the identity is a non-blocked MANAGER with a `BusinessAccess` row for that business, else 403 (RF-27, research §3), in backend/src/main/java/com/capilo/business/BusinessAccessGuard.java
- [X] T020 [P] Create startup bootstrap that creates the ADMIN from `CAPILO_ADMIN_EMAIL`/`CAPILO_ADMIN_PASSWORD` when no admin exists, logging a warning if they are missing (research §9), in backend/src/main/java/com/capilo/auth/AdminBootstrap.java
- [X] T021 Create `GET /api/me` and `POST /api/auth/logout` per contracts/rest-api.md → Autenticación, in backend/src/main/java/com/capilo/auth/MeResource.java
- [X] T022 Create `AvailabilityService` with `lockBusiness(id)` (PESSIMISTIC_WRITE, research §4), `availableStarts(business, service, date)` and `checkSlot(business, service, start)` returning the Spanish 409 reason from contracts/rest-api.md (outside opening hours, overlaps a block, hourly quota full, in the past, not on the 15-minute grid), implementing research §5 with `Business.hourly_quota`, `OpeningHours.*`, `AvailabilityBlock.*` and `Booking.status`/`Booking.starts_at` (data-model.md), in backend/src/main/java/com/capilo/schedule/AvailabilityService.java
- [X] T023 Write `@QuarkusTest` for `AvailabilityService` covering CA-05 (11:15 valid, 11:30 excluded), CA-09 (touching block edges valid, overlap excluded), CA-16 (10:45 booking fills 10:00–11:00 only) and past/grid rejection, in backend/src/test/java/com/capilo/schedule/AvailabilityServiceTest.java

### Shared frontend infrastructure

- [X] T024 [P] Create `AuthService` (login as `application/x-www-form-urlencoded` to `/api/auth/login`, `me()`, `logout()`, current-user signal) in frontend/src/app/core/auth.service.ts
- [X] T025 [P] Create an HTTP interceptor that maps 401 to `/ingresar` and exposes the API `message` for display, in frontend/src/app/core/error.interceptor.ts
- [X] T026 [P] Create `authGuard` and `adminGuard` in frontend/src/app/core/guards.ts
- [X] T027 [P] Create mobile-first global styles (single breakpoint `min-width: 768px`, forms and tables that never overflow at 360 px, research §12) in frontend/src/styles.css
- [X] T028 [P] Create a reusable message component for success/error text in frontend/src/app/shared/message.component.ts
- [X] T029 Create the app shell (header, `<router-outlet>`) in frontend/src/app/app.component.ts and frontend/src/app/app.routes.ts with only the `/ingresar` route and a fallback to it; later page tasks add their own routes
- [X] T030 Create the login page at `/ingresar`: after login call `/api/me`; ADMIN → `/admin`, MANAGER → `/gestion/{firstBusinessId}`; on 401 show "Correo o contraseña incorrectos, o la cuenta está bloqueada." (CA-37), in frontend/src/app/auth/login.page.ts

**Checkpoint**: App starts with `./mvnw quarkus:dev`, the admin can log in, slot rules test passes

---

## Phase 3: HU9 - Gestionar el acceso a los negocios (Priority: P1) 🎯 MVP

**Goal**: Managers register (creating their business), admins grant/revoke access and block accounts, managers can reset their password

**Independent Test**: quickstart.md → recorridos 1, 8 y 9

- [X] T031 [P] [US9] Create `SlugGenerator` (lowercase, no accents, hyphens, numeric suffix if taken) for `Business.slug` (data-model.md, research §7) in backend/src/main/java/com/capilo/business/SlugGenerator.java
- [X] T032 [US9] Create `POST /api/auth/register` creating `AppUser` (role MANAGER, `AppUser.email` stored lowercase), `Business` and `BusinessAccess` in one transaction; validate `AppUser.email` and `Business.name` per data-model.md and a password of at least 8 characters, answering 400 with the Spanish message and field ("Ingresa un correo válido.", "Ingresa el nombre de tu negocio.", "La contraseña debe tener al menos 8 caracteres."); 409 "Ya existe una cuenta con ese correo." (RF-32, CA-35, CA-36) in backend/src/main/java/com/capilo/auth/RegistrationResource.java
- [X] T033 [US9] Create `GET /api/businesses/{id}` guarded by `BusinessAccessGuard` per contracts/rest-api.md in backend/src/main/java/com/capilo/business/BusinessResource.java
- [X] T034 [US9] Create `@RolesAllowed("ADMIN")` endpoints from contracts/rest-api.md → Administrador (list businesses with managers, list managers, grant/revoke `BusinessAccess`, block/unblock via `AppUser.blocked` per data-model.md) in backend/src/main/java/com/capilo/admin/AdminResource.java
- [X] T035 [US9] Create `POST /api/auth/password-reset` and `/confirm`: 256-bit token, store only SHA-256 in `PasswordResetToken.token_hash`, `PasswordResetToken.expires_at` = now + 1 h, single use via `PasswordResetToken.used_at` (data-model.md); always 202 with the same Spanish message; email with link `/nueva-contrasena?token=` sent with Quarkus Mailer (RF-36, research §8), in backend/src/main/java/com/capilo/auth/PasswordResetResource.java
- [X] T036 [US9] Write `@QuarkusTest` for CA-30, CA-31, CA-32, CA-33 and CA-37 (other business denied, revocation and block effective on the next request with an open session, non-admin denied on `/api/admin`, anonymous gets 401) in backend/src/test/java/com/capilo/admin/AccessControlTest.java
- [X] T037 [P] [US9] Create the registration page at `/registro` (email, password, business name) in frontend/src/app/auth/register.page.ts
- [X] T038 [P] [US9] Create forgot-password (`/olvide-contrasena`) and new-password (`/nueva-contrasena?token=`) pages in frontend/src/app/auth/forgot-password.page.ts and frontend/src/app/auth/new-password.page.ts
- [X] T039 [P] [US9] Create the admin page at `/admin` (businesses with managers, grant/revoke access, block/unblock) and its API client in frontend/src/app/admin/admin.page.ts and frontend/src/app/admin/admin-api.service.ts
- [X] T040 [US9] Create the manager shell at `/gestion/:businessId` with navigation (Agenda, Reserva manual, Servicios, Horarios, Bloqueos, Cupo) and a business selector when the manager has several; its default child route is `servicios` until T051 adds the agenda, in frontend/src/app/manager/manager-shell.component.ts, plus the shared manager API client in frontend/src/app/manager/manager-api.service.ts

**Checkpoint**: Register, log in, admin grants/revokes/blocks, password reset works (quickstart 1, 8, 9)

---

## Phase 4: HU7 - Registrar tipos de servicio (Priority: P1)

**Goal**: Managers register, edit and deactivate services

**Independent Test**: quickstart.md → recorrido 2, paso 1; CA-40, CA-41

- [X] T041 [US7] Create `GET/POST /api/businesses/{id}/services` and `PUT …/services/{serviceId}` guarded by `BusinessAccessGuard`, validating `ServiceOffering.name`, `ServiceOffering.duration_minutes`, `ServiceOffering.price` with Spanish messages and allowing `ServiceOffering.active` toggling, never deleting (data-model.md; RF-19, RF-20, RF-35), in backend/src/main/java/com/capilo/catalog/ServiceResource.java
- [X] T042 [US7] Create the services page at `/gestion/:businessId/servicios` (list, create, edit, activate/deactivate; price shown as RD$) in frontend/src/app/manager/services.page.ts

**Checkpoint**: Services can be created, edited and deactivated

---

## Phase 5: HU2 - Configurar horarios de atención (Priority: P1)

**Goal**: Managers configure one or more opening ranges per weekday

**Independent Test**: quickstart.md → recorrido 2, paso 2

- [X] T043 [US2] Create `GET/POST/PUT/DELETE /api/businesses/{id}/opening-hours` guarded by `BusinessAccessGuard`; under `AvailabilityService.lockBusiness`, reject overlaps within the same `OpeningHours.day_of_week` and `OpeningHours.closes_at` not after `OpeningHours.opens_at` (data-model.md; touching ranges allowed) with "Los rangos se solapan." / "La hora de cierre debe ser posterior a la de apertura." (RF-04–RF-06, CA-04), in backend/src/main/java/com/capilo/schedule/OpeningHoursResource.java
- [X] T044 [US2] Create the opening-hours page at `/gestion/:businessId/horarios` (ranges grouped by weekday Lunes–Domingo, add/edit/delete) in frontend/src/app/manager/opening-hours.page.ts

**Checkpoint**: Weekly hours saved and validated

---

## Phase 6: HU4 - Solicitar una reserva sin cuenta (Priority: P1)

**Goal**: An anonymous client picks a service and slot, leaves name and phone, gets a status link

**Independent Test**: quickstart.md → recorrido 3

- [X] T045 [US4] Create the public endpoints from contracts/rest-api.md → Público: business by slug with active services only; availability via `AvailabilityService.availableStarts`; request creation that validates `Booking.client_name` and `Booking.client_phone` (via `PhoneNumbers`), re-checks the slot with `AvailabilityService.checkSlot` (409 "Ese horario ya no está disponible. Elige otro." — CA-14), sets `Booking.ends_at` from the service duration, `Booking.status` PENDING, `Booking.origin` REQUEST and a 128-bit `Booking.status_token` (data-model.md, research §7); status lookup by token without phone (RF-34), in backend/src/main/java/com/capilo/publicsite/PublicResource.java
- [X] T046 [P] [US4] Create the public business page at `/n/:slug`: services with duration and RD$ price → date picker → slot buttons → name and phone form with inline validation → confirmation "Recibimos tu solicitud. Está a la espera de aprobación." with the status link and a copy button, in frontend/src/app/public/business.page.ts
- [X] T047 [P] [US4] Create the request status page at `/solicitud/:token` (business, service, date, time, status Pendiente/Confirmada/Rechazada) in frontend/src/app/public/request-status.page.ts

**Checkpoint**: A client can request a booking and check its status

---

## Phase 7: HU8 - Aprobar solicitudes de reserva (Priority: P1)

**Goal**: Managers see pending requests and approve or reject them, never exceeding the quota

**Independent Test**: quickstart.md → recorrido 4; concurrency via `./mvnw test`

- [X] T048 [US8] Create `BookingService.approve` and `reject` implementing research §4: lock the business row, re-read `Booking.status`; approve only PENDING (CONFIRMED → return as is, REJECTED → 409 "La solicitud ya fue rechazada."), re-check with `AvailabilityService.checkSlot` and keep PENDING with the 409 reason if it fails; set `Booking.decided_at` (data-model.md → Estados; RF-23, RF-24, RF-31), in backend/src/main/java/com/capilo/booking/BookingService.java
- [X] T049 [US8] Create `GET /api/businesses/{id}/bookings?status=` and `POST …/bookings/{bookingId}/approve|reject` guarded by `BusinessAccessGuard`, per contracts/rest-api.md, in backend/src/main/java/com/capilo/booking/BookingResource.java
- [X] T050 [US8] Write `@QuarkusTest` firing two concurrent approvals for the last slot of an hour (one CONFIRMED, the other 409 "El cupo de esa hora está agotado."), another business unaffected (CA-18), and a repeated approval counting once (CA-27), in backend/src/test/java/com/capilo/booking/ConfirmationConcurrencyTest.java
- [X] T051 [US8] Create the agenda page at `/gestion/:businessId/agenda` with a "Solicitudes pendientes" section (client name, phone, service, date and time; Aprobar/Rechazar buttons; 409 reason shown next to the request) in frontend/src/app/manager/agenda.page.ts; make `agenda` the default child route of the manager shell

**Checkpoint**: Full P1 flow works end to end — register → services → hours → request → approve

---

## Phase 8: HU1 - Consultar reservas por rango de tiempo (Priority: P2)

**Goal**: Managers filter their agenda by date-time range, including overlapping bookings

**Independent Test**: quickstart.md → recorrido 7

- [X] T052 [US1] Add optional `from`/`to` filters to `GET /api/businesses/{id}/bookings` using the overlap rule in data-model.md → Reglas derivadas → Agenda (`Booking.starts_at < to` and `Booking.ends_at > from`), ordered by `Booking.starts_at`, in backend/src/main/java/com/capilo/booking/BookingResource.java
- [X] T053 [US1] Add the range filter (start and end date-time, default today) and the full list with name, phone, service, start, end and status to frontend/src/app/manager/agenda.page.ts (cards on mobile, table on desktop)

**Checkpoint**: CA-01 and CA-02 pass by hand

---

## Phase 9: HU5 - Configurar el cupo por hora (Priority: P2)

**Goal**: Managers set the maximum confirmed bookings starting per clock hour

**Independent Test**: quickstart.md → recorrido 2, paso 3 and recorrido 5

- [X] T054 [US5] Add `PUT /api/businesses/{id}/quota` validating `Business.hourly_quota` (data-model.md); decimals and non-numbers also rejected with "El cupo debe ser un número entero mayor que cero." (RF-14, CA-15), in backend/src/main/java/com/capilo/business/BusinessResource.java
- [X] T055 [US5] Create the quota page at `/gestion/:businessId/cupo` in frontend/src/app/manager/quota.page.ts

**Checkpoint**: Quota changes are reflected in offered slots and approvals

---

## Phase 10: HU3 - Bloquear horarios específicos (Priority: P3)

**Goal**: Managers block partial, full-day or multi-day intervals

**Independent Test**: quickstart.md → recorrido 6

- [X] T056 [US3] Create `GET/POST/PUT/DELETE /api/businesses/{id}/blocks` guarded by `BusinessAccessGuard`, validating `AvailabilityBlock.ends_at` after `AvailabilityBlock.starts_at` and optional `AvailabilityBlock.reason` (data-model.md) with "La fecha y hora de fin debe ser posterior a la de inicio." (RF-07, RF-09, CA-08), in backend/src/main/java/com/capilo/schedule/AvailabilityBlockResource.java
- [X] T057 [US3] Create the blocks page at `/gestion/:businessId/bloqueos` (list upcoming, create/edit/delete, "Todo el día" shortcut) in frontend/src/app/manager/blocks.page.ts

**Checkpoint**: Blocks remove slots and removing a block restores them

---

## Phase 11: HU6 - Crear una reserva manual (Priority: P3)

**Goal**: Managers register confirmed bookings received by other channels

**Independent Test**: quickstart.md → recorrido 5

- [X] T058 [US6] Add `BookingService.createManual`: under the business lock, require an active `ServiceOffering` of the same business (otherwise 400 "Selecciona un servicio del negocio que estás gestionando." — CA-20), validate `Booking.client_name`/`Booking.client_phone`, run `AvailabilityService.checkSlot`, then save with `Booking.status` CONFIRMED, `Booking.origin` MANUAL and `Booking.ends_at` from the duration (data-model.md; RF-17, RF-18) in backend/src/main/java/com/capilo/booking/BookingService.java
- [X] T059 [US6] Add `POST /api/businesses/{id}/bookings` and `GET /api/businesses/{id}/availability` per contracts/rest-api.md in backend/src/main/java/com/capilo/booking/BookingResource.java
- [X] T060 [US6] Create the manual booking page at `/gestion/:businessId/reserva-manual` (client name, phone, service, date, available start times); on 409 show the reason and keep all entered data (CA-21), in frontend/src/app/manager/manual-booking.page.ts

**Checkpoint**: All stories functional

---

## Phase 12: Polish & Cross-Cutting Concerns

- [X] T061 [P] Review every page at 360 px and desktop width, fixing any horizontal scroll or cramped control (SC-007, RF-30), in frontend/src/styles.css and the affected page files
- [X] T062 [P] Review every user-visible string (templates and backend messages) for Spanish and consistent terms — Pendiente, Confirmada, Rechazada, gestor, negocio (RF-29) — across frontend/src/app/ and backend/src/main/java/com/capilo/
- [X] T063 [P] Write README.md at the repository root: what Capilo is, requirements, environment variables and how to run, linking to specs/001-capilo-booking-v0/quickstart.md
- [X] T064 Run all ten walkthroughs in specs/001-capilo-booking-v0/quickstart.md and `./mvnw test` in backend/, fixing any failure before closing V0

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)** → **Foundational (Phase 2)** → user stories → **Polish (Phase 12)**
- Foundational blocks every story

### User Story Dependencies

The stories share one booking flow, so they are not fully independent:

- **HU9** (P1): after Foundational. Everything else needs a registered manager.
- **HU7** (P1) and **HU2** (P1): after HU9; independent of each other.
- **HU4** (P1): needs HU7 (services) and HU2 (hours) to offer any slot.
- **HU8** (P1): needs HU4 (pending requests to approve).
- **HU1** (P2): extends the agenda from HU8 (same files).
- **HU5** (P2): after HU9; quota already applies with its default of 1, this adds editing.
- **HU3** (P3): after HU2; slot rules already honour blocks.
- **HU6** (P3): after HU7 and HU2; shares `BookingService` with HU8.

### Within Each Story

- Backend endpoint before its page
- Tasks touching the same file (`BookingResource.java`, `BookingService.java`, `BusinessResource.java`, `agenda.page.ts`) run in task order

### Parallel Opportunities

- Setup: T002, T004, T005 alongside T001/T003
- Foundational: entities T007–T014 together; T015–T017, T020 together; frontend T024–T028 together with the backend work
- After HU9: HU7 and HU2 in parallel; later HU5 and HU3 in parallel with HU1
- Inside HU9: T037, T038, T039 in parallel; inside HU4: T046 and T047 in parallel

---

## Parallel Example: Foundational entities

```text
Task: "Create AppUser entity in backend/src/main/java/com/capilo/auth/AppUser.java"
Task: "Create Business entity in backend/src/main/java/com/capilo/business/Business.java"
Task: "Create ServiceOffering entity in backend/src/main/java/com/capilo/catalog/ServiceOffering.java"
Task: "Create Booking entity in backend/src/main/java/com/capilo/booking/Booking.java"
```

## Parallel Example: HU4

```text
Task: "Create the public business page in frontend/src/app/public/business.page.ts"
Task: "Create the request status page in frontend/src/app/public/request-status.page.ts"
```

---

## Implementation Strategy

### MVP First (all P1 stories)

1. Phase 1 Setup + Phase 2 Foundational
2. HU9 → HU7 + HU2 → HU4 → HU8
3. **STOP and VALIDATE**: quickstart recorridos 1–4, 8, 9 on desktop and mobile
4. That is the smallest useful Capilo: a salon receives and approves online requests

### Incremental Delivery

1. MVP (P1) → demo
2. HU1 (agenda filter) + HU5 (quota editing) → demo
3. HU3 (blocks) + HU6 (manual bookings) → demo
4. Polish → full quickstart → V0 done

---

## Notes

- No feature outside spec.md (Principle III): if an idea comes up while implementing, write it
  down as a proposal instead of building it
- Commit after each task or logical group
- Stop at any checkpoint to validate with quickstart.md
