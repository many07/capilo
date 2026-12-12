---

description: "Task list for 005-default-opening-hours"
---

# Tasks: Horario por defecto al agregar un negocio

**Input**: Design documents from `specs/005-default-opening-hours/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/rest-api.md, quickstart.md

**Tests**: Incluidas para el backend. La spec no las pide de forma explícita, pero
`BusinessCreationTest` ya comprueba qué crea un negocio nuevo y debe cubrir también el horario.
Se usa `@QuarkusTest`, como en las specs anteriores.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1–US2)
- Rutas de la app web: `backend/src/`, `frontend/src/`

---

## Phase 1: Setup (Shared Infrastructure)

Sin tareas: no hay dependencias, configuración ni migración nuevas (plan.md → Technical Context).

---

## Phase 2: Foundational (Blocking Prerequisites)

Sin tareas: las dos historias se apoyan en código que ya existe (`OpeningHours`, Horarios y la
agenda).

---

## Phase 3: User Story 1 - El negocio nuevo empieza con un horario de atención (Priority: P1) 🎯 MVP

**Goal**: Al crear un negocio se guardan siete rangos de atención, de lunes a domingo, de 9:00 a 18:00.

**Independent Test**: quickstart.md → recorrido 1 (CA-01 a CA-04).

### Tests for User Story 1 ⚠️

- [X] T001 [US1] Add to backend/src/test/java/com/capilo/business/BusinessCreationTest.java:
  - A new business has exactly 7 ranges in `GET /api/businesses/{id}/opening-hours`, one for each `dayOfWeek` from 1 to 7, each with `opensAt` 09:00 and `closesAt` 18:00 (CA-01, CA-02; data-model.md → horario por defecto).
  - `GET /api/public/businesses/{slug}/availability` for a 60-minute default service and a future Sunday offers 09:00 as the first slot and 17:00 as the last one (CA-03).
  - The existing invalid-data test also asserts that no `OpeningHours` row was created (CA-04).
  - A range of the default schedule can be deleted, and another one edited, through the existing opening-hours endpoints (CA-07, RF-03).

### Implementation for User Story 1

- [X] T002 [P] [US1] Create backend/src/main/java/com/capilo/business/DefaultOpeningHours.java next to `DefaultServices`. It holds the 7 ISO days, `OPENS = 09:00` and `CLOSES = 18:00` (research §1; data-model.md → `OpeningHours.dayOfWeek`, `OpeningHours.opensAt`, `OpeningHours.closesAt`).
- [X] T003 [US1] In backend/src/main/java/com/capilo/business/BusinessCreationResource.java, after inserting the default services, insert one `OpeningHours` row per day from `DefaultOpeningHours`, inside the same transaction (RF-01, RF-02). Update the class comment to mention the default schedule.
- [X] T004 [US1] Run `./mvnw test` from `backend/`: the whole suite passes.

**Checkpoint**: US1 completa; recorrido 1 del quickstart.

---

## Phase 4: User Story 2 - La persona sabe que debe revisar el horario (Priority: P1)

**Goal**: Aviso del horario en "Agrega tu negocio" y un recordatorio único en la agenda, con enlace a Horarios.

**Independent Test**: quickstart.md → recorrido 2 (CA-05 a CA-08).

### Implementation for User Story 2

- [X] T005 [P] [US2] Create frontend/src/app/business/new-business-notice.service.ts (`providedIn: 'root'`) with `mark(businessId: number)` and `take(businessId: number): boolean`. `take` returns `true` only once for that id and then forgets it. Memory only, never in browser storage (research §2; data-model.md → estado del recordatorio).
- [X] T006 [US2] In frontend/src/app/business/add-business.page.ts:
  - Replace the intro note with the text from research §3 (CA-05).
  - Call `notice.mark(created.id)` before navigating to `/gestion/{id}/agenda`.
- [X] T007 [US2] In frontend/src/app/manager/agenda.page.ts:
  - On load, call `notice.take(businessId)`.
  - If it returns `true`, show at the top an `app-message` of kind `info` with the text from contracts/rest-api.md → `/gestion/{id}/agenda`, plus a link "Ir a Horarios" to `/gestion/{id}/horarios` (CA-06, CA-07).
  - The notice must not come back when switching tabs or reloading (CA-08).
- [X] T008 [US2] Run `npx tsc -p tsconfig.app.json --noEmit` from `frontend/`.

**Checkpoint**: US2 completa; recorrido 2 del quickstart.

---

## Phase 5: Polish & Cross-Cutting Concerns

- [X] T009 [P] Update README.md: new businesses start with the 11 default services and open every day from 9:00 to 18:00.
- [X] T010 Run `./mvnw test` from `backend/` and `npx ng build` from `frontend/`. Everything must pass.
- [X] T011 Run the quickstart.md walkthroughs 1 and 2 in the app at 390 px and on desktop, and fix whatever does not match. Check that "Salón Ana" keeps its previous schedule.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phases 1 and 2**: empty.
- **US1 (Phase 3)**: T002 before T003. T001 can be written first and fail until T003 is done.
- **US2 (Phase 4)**: independent of US1 in code. T005 before T006 and T007. To check CA-06 honestly ("abre todos los días…"), the walkthrough needs US1 done.
- **Polish**: after both stories.

### Parallel Opportunities

- T002 ∥ T005: different files and layers.
- US1 (backend) and US2 (frontend) can be done in parallel.
- T009 ∥ T010.

---

## Parallel Example

```text
Task: "T002 DefaultOpeningHours"
Task: "T005 NewBusinessNoticeService"
```

---

## Implementation Strategy

### MVP First (US1)

1. US1: every new business can take bookings right away.
2. **Stop and validate**: quickstart.md, walkthrough 1.

### Incremental Delivery

1. US2: the person learns about the schedule and where to change it.
2. Polish: README, full build and walkthroughs.

### Notes

- Do not commit unless the user asks.
- No migration: existing data stays as it is.
