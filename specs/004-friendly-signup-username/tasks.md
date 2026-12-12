---

description: "Task list for 004-friendly-signup-username"
---

# Tasks: Registro por pasos y nombre de usuario

**Input**: Design documents from `specs/004-friendly-signup-username/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/rest-api.md, quickstart.md

**Tests**: Incluidas.
- La spec no las pide de forma explícita, pero la suite de la spec 003 cambia en cualquier caso:
  `username` es obligatorio, el formulario de ingreso cambia de parámetro y `POST /businesses`
  ya no recibe servicios.
- Las pruebas nuevas cubren las reglas de seguridad: ingreso por usuario o teléfono, cuentas
  pendientes o bloqueadas, y unicidad del usuario.
- Se usa `@QuarkusTest` con el envío simulado en `%test`, como en la spec 003.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1–US4)
- Rutas de la app web: `backend/src/`, `frontend/src/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Dependencia y configuración del ingreso (research §1).

- [X] T001 In backend/pom.xml, replace `quarkus-security-jpa` with `quarkus-elytron-security-common` (research §1). Run `./mvnw -q compile` from `backend/`. If classes from `io.quarkus.security` are missing, also add `quarkus-security`. Both are already in the dependency tree, so no new library enters the project.
- [X] T002 [P] In backend/src/main/resources/application.properties, set `quarkus.http.auth.form.username-parameter=login` (contracts/rest-api.md → `POST /auth/login`).

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Esquema, entidad e ingreso propio. Todas las historias dependen de esta fase.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

### Esquema y entidad

- [X] T003 Create backend/src/main/resources/db/migration/V4__username.sql (research §5):
  - Empty all data first, as V3 did: `TRUNCATE … RESTART IDENTITY CASCADE`.
  - Add the column for data-model.md → `AppUser.username`, with its `CHECK` constraint.
  - Add the **full** unique index on `username`, without `WHERE` (data-model.md → `AppUser.username`).
- [X] T004 Update backend/src/main/java/com/capilo/auth/AppUser.java:
  - Add the field data-model.md → `AppUser.username`.
  - Add `findByUsername(String)` and `findByLogin(String)`. Both look at every account, active or pending, and return at most one, because phone and username are each unique (research §3). `findByLogin` normalizes the text with `DominicanPhone.normalize`: if it is a phone, it looks up by phone; otherwise it looks up by username in lowercase.
  - Remove the Security JPA annotations (`@UserDefinition`, `@Username`, `@Password`, `@Roles`); the password hash and the role stay as plain columns.
- [X] T005 [P] In backend/src/main/java/com/capilo/auth/Credentials.java, add `requireUsername(String)` (RF-04):
  - Trim the value and convert it to lowercase.
  - Validate it with the pattern from data-model.md → `AppUser.username`.
  - On failure, throw `InvalidInput` with field `username` and the format message from contracts/rest-api.md.
- [X] T006 [P] In backend/src/main/java/com/capilo/common/ApiExceptions.java, give `BusinessRule` an optional `field`, with a constructor `(message, field)`. Check that backend/src/main/java/com/capilo/common/ApiExceptionMappers.java writes `{ message, field }` for 409 responses (research §2).

### Ingreso con usuario o teléfono

- [X] T007 Create backend/src/main/java/com/capilo/auth/AccountIdentityProvider.java (research §1).
  - `IdentityProvider<UsernamePasswordAuthenticationRequest>`:
    - Find the account with `AppUser.findByLogin`. A pending or blocked account is still found, so that `BlockedAccountAugmentor` rejects it with the same `401`.
    - Check the password with `BcryptUtil.matches`.
    - Build a `QuarkusSecurityIdentity` whose principal is the **phone** and whose role comes from the account.
    - If the account is not found or the password is wrong, throw `AuthenticationFailedException`.
  - `IdentityProvider<TrustedAuthenticationRequest>`: rebuild the identity from the phone stored in the session cookie.
  - Do the database work with `@ActivateRequestContext` and blocking calls (`context.runBlocking`).
- [X] T008 Check that backend/src/main/java/com/capilo/auth/BlockedAccountAugmentor.java and backend/src/main/java/com/capilo/auth/UserLookup.java still work with a phone principal. Change nothing unless compilation fails.
- [X] T009 In backend/src/main/java/com/capilo/auth/AdminBootstrap.java, create the administrator with the fixed username `admin` (research §5).
- [X] T010 In backend/src/main/java/com/capilo/auth/RegistrationResource.java:
  - Accept and validate `username` with `Credentials.requireUsername`.
  - If any other account, active or pending, already has that username, respond `409` with field `username`.
  - When re-registering with the phone of a pending account, replace that account's username too; the account itself does not count as "other" (data-model.md → `AppUser.username`, rules).
- [X] T011 In backend/src/main/java/com/capilo/auth/PhoneVerificationResource.java:
  - `confirm`: no username check is needed, because no other account can have it (research §3).
  - `status`: receives `{ login, password }`, finds the account with `AppUser.findByLogin` and responds `{ pending: true, phone }` (research §6).

### Pruebas y cliente compartidos

- [X] T012 Update backend/src/test/java/com/capilo/TestData.java and backend/src/test/java/com/capilo/auth/PhoneAccounts.java:
  - Every account they create gets a unique username (`uniqueUsername()`).
  - The registration helpers send `username`.
  - The login helpers send the form parameter `login`.
- [X] T013 [P] In backend/src/test/java/com/capilo/admin/AccessControlTest.java and any other test that posts to `/auth/login`, change the form parameter from `phone` to `login`.
- [X] T014 [P] In frontend/src/app/core/auth.service.ts, `login(login, password)` sends the form parameter `login`. If the value looks like a phone, it is normalized with `normalizePhone`; otherwise it is sent as typed.
- [X] T015 [P] In frontend/src/app/core/models.ts, add `username` to `Me` and to the admin manager models.
- [X] T016 Run `./mvnw test` from `backend/`. The whole suite must pass, except backend/src/test/java/com/capilo/business/BusinessCreationTest.java if it already fails; it is updated in US3.

**Checkpoint**: Ingreso por teléfono con el proveedor propio; base vacía y con `username`.

---

## Phase 3: User Story 1 - Crear la cuenta en tres pasos cortos (Priority: P1) 🎯 MVP

**Goal**: Registro en tres pasos. Cada paso comprueba sus datos antes de avanzar, y la cuenta se crea solo al final.

**Independent Test**: quickstart.md → recorrido 1 (CA-01 a CA-10).

### Tests for User Story 1 ⚠️

- [X] T017 [P] [US1] Create backend/src/test/java/com/capilo/auth/RegistrationAvailabilityTest.java, covering `check-identity` and `check-username`:
  - `204` when the values are free (CA-01, CA-04).
  - `409` with field `email` or `documentNumber` when an active account uses the value (CA-02).
  - `409` with field `username` when any account, **active or pending**, uses it (CA-05).
  - `400` for invalid formats: an invalid email or document (CA-03), and the usernames `1ana`, `an`, `ana perez`, and one of 31 characters (CA-06).
  - An email or document used only by a pending account counts as free.
  - The username check ignores case: `Ana.Perez` collides with `ana.perez`.
- [X] T018 [P] [US1] Update backend/src/test/java/com/capilo/auth/PhoneRegistrationTest.java:
  - Registering with `username` stores it in lowercase.
  - Registering with a username that another pending account has responds `409` with field `username` (CA-09).
  - Re-registering with the phone of a pending account can keep its own username or change it to a free one.
  - A taken phone responds with a `409` on `phone` (CA-10).

### Implementation for User Story 1

- [X] T019 [US1] Create backend/src/main/java/com/capilo/auth/AvailabilityResource.java with `POST /auth/register/check-identity` and `POST /auth/register/check-username`, as in contracts/rest-api.md. Both are public (`@PermitAll`) and validate with `Credentials`. `check-identity` looks only at active accounts; `check-username` looks at every account.
- [X] T020 [US1] In backend/src/main/java/com/capilo/auth/RegistrationResource.java, every `409` carries `field`: `phone`, `email`, `documentNumber` or `username` (research §2).
- [X] T021 [US1] Rewrite frontend/src/app/auth/register.page.ts as three steps in the same `.auth-card`, whose content changes with the `step` signal (research §2, contracts/rest-api.md → `/registro`):
  - **Step 1**: email, document type and document number; "Continuar" calls `check-identity`.
  - **Step 2**: username, full name and password; "Continuar" calls `check-username`; "Volver".
  - **Step 3**: phone; "Enviar código" calls `POST /auth/register`; "Volver".
  - Show "Paso N de 3" on each step.
  - Server errors appear next to their field.
  - "Volver" keeps everything except the password (CA-08; data-model.md → estado del registro).
  - A `409` from step 3 returns to the step that contains `field` (CA-09).
  - On success, go to `/confirmar-telefono` as before.
- [X] T022 [US1] Check `/registro` at 390 px and on desktop (Principle VI).

**Checkpoint**: US1 completa; recorrido 1 del quickstart.

---

## Phase 4: User Story 2 - Ingresar con usuario o teléfono (Priority: P1)

**Goal**: El ingreso acepta el usuario (sin importar mayúsculas) o el teléfono en cualquier formato.

**Independent Test**: quickstart.md → recorrido 2 (CA-11 a CA-14).

### Tests for User Story 2 ⚠️

- [X] T023 [P] [US2] Create backend/src/test/java/com/capilo/auth/LoginByUsernameOrPhoneTest.java:
  - Login works with the username in any case (CA-11).
  - Login works with the phone as `8095551234`, `809-555-1234` and `(809) 555 1234` (CA-12).
  - A wrong password or an unknown login responds `401` (CA-13).
  - A blocked account responds `401`.
  - A pending account cannot log in, with either its username or its phone, but `/auth/verification/status` with `{ login, password }` returns its phone (CA-14).
  - The session cookie works for `GET /me`.

### Implementation for User Story 2

- [X] T024 [US2] In frontend/src/app/auth/login.page.ts:
  - Show a single field labeled "Teléfono o usuario".
  - On error, show "Usuario, teléfono o contraseña incorrectos, o la cuenta está bloqueada."
  - For a pending account, call `status` with `{ login, password }` and use the returned `phone` to go to `/confirmar-telefono` (CA-14).
- [X] T025 [US2] Update frontend/src/app/auth/pending-credentials.service.ts and frontend/src/app/auth/verify-phone.page.ts so that, after confirming the code, the automatic login uses the phone with the new `login` parameter.

**Checkpoint**: US2 completa; recorrido 2 del quickstart.

---

## Phase 5: User Story 3 - Agregar un negocio sin editar servicios (Priority: P1)

**Goal**: "Agrega tu negocio" pide solo nombre, dirección y RNC; los 11 servicios por defecto se crean siempre.

**Independent Test**: quickstart.md → recorrido 3 (CA-15 a CA-18).

### Tests for User Story 3 ⚠️

- [X] T026 [P] [US3] Update backend/src/test/java/com/capilo/business/BusinessCreationTest.java:
  - `{ name, address }` creates exactly the 11 default services, active and without a price (CA-16, CA-17).
  - A request body that includes `services` gets the same 11 services (research §4).
  - The validation errors for name, address and RNC are unchanged (CA-18).
  - `GET /businesses/default-services` no longer exists.

### Implementation for User Story 3

- [X] T027 [US3] In backend/src/main/java/com/capilo/business/BusinessCreationResource.java, the body is `{ name, address, rnc }` and the endpoint always inserts `DefaultServices` (research §4).
- [X] T028 [US3] Delete backend/src/main/java/com/capilo/business/DefaultServicesResource.java. In the same change, update the business part of backend/src/test/java/com/capilo/auth/AccountJourneyEndToEndTest.java: it no longer calls `GET /businesses/default-services` and creates the business with `{ name, address }` only. That way the suite stays green at the end of US3.
- [X] T029 [P] [US3] In frontend/src/app/business/business-api.service.ts, remove `defaultServices()` and the `services` parameter from `create`.
- [X] T030 [US3] In frontend/src/app/business/add-business.page.ts:
  - Keep only the name, address and "RNC (opcional)" fields.
  - Add the note from contracts/rest-api.md → `/negocios/nuevo`.
  - Go back to the normal `.auth-card` (without `.wide`).
- [X] T031 [P] [US3] In frontend/src/styles.css, remove `.auth-card.wide`, `.service-rows` and `.service-row` if nothing else uses them.

**Checkpoint**: US3 completa; recorrido 3 del quickstart.

---

## Phase 6: User Story 4 - Ver el nombre de usuario en la app (Priority: P3)

**Goal**: El usuario aparece en la barra, en el perfil y en la administración.

**Independent Test**: quickstart.md → recorrido 4 (CA-19 a CA-21).

### Tests for User Story 4 ⚠️

- [X] T032 [P] [US4] Add to backend/src/test/java/com/capilo/auth/LoginByUsernameOrPhoneTest.java, or to a new test in backend/src/test/java/com/capilo/admin/:
  - `GET /me` returns `username`.
  - `GET /admin/managers` includes the `username` of each manager.

### Implementation for User Story 4

- [X] T033 [P] [US4] In backend/src/main/java/com/capilo/auth/MeResource.java, add `username` to `Me`.
- [X] T034 [P] [US4] In backend/src/main/java/com/capilo/admin/AdminResource.java, add `username` to `ManagerRef` and `ManagerWithBusinesses`.
- [X] T035 [US4] In frontend/src/app/app.ts, the top bar shows the username instead of the phone (CA-19).
- [X] T036 [P] [US4] In frontend/src/app/account/profile.page.ts, show "Usuario" next to the other account data (CA-20).
- [X] T037 [P] [US4] In frontend/src/app/admin/admin.page.ts, show the username of each manager (CA-21).

**Checkpoint**: Todas las historias completas.

---

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T038 Update backend/src/test/java/com/capilo/auth/AccountJourneyEndToEndTest.java to follow the rest of the new flow: the two availability checks, registration with a username and login by username. The business part was already updated in T028.
- [X] T039 [P] Update README.md:
  - Login with username or phone.
  - The administrator's username is `admin`.
  - V4 empties the development database.
- [X] T040 Run `./mvnw test` from `backend/`, and `npx tsc -p tsconfig.app.json --noEmit` and `npx ng build` from `frontend/`. Everything must pass.
- [X] T041 Run the quickstart.md walkthroughs 1–4 in the app at 390 px and on desktop, and fix whatever does not match. Include walkthrough 1, step 10: reloading or opening `/registro` in the middle of step 2 starts again at step 1 (spec edge case).

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: no dependencies.
- **Foundational (Phase 2)**: depends on Setup and blocks every story. T004 depends on T003. T007 depends on T001 and T004. T010 and T011 depend on T005 and T006. T012 and T016 come last.
- **US1, US2, US3**: each depends only on Phase 2. They can be done in parallel.
- **US4**: depends on Phase 2. It shows data that US1 creates, but it can be tested with the TestData accounts.
- **Polish (Phase 7)**: depends on all the stories.

### Within Each User Story

- Tests come first and must fail before the code is written.
- The backend comes before the frontend.

### Parallel Opportunities

- T001 ∥ T002; T005 ∥ T006; T013 ∥ T014 ∥ T015.
- After Phase 2: US1, US2, US3 and US4 touch different files, except `LoginByUsernameOrPhoneTest`, which is shared by T023 and T032.
- Within US3: T029 ∥ T031. Within US4: T033 ∥ T034 ∥ T036 ∥ T037.

---

## Parallel Example: User Story 1

```text
Task: "T017 RegistrationAvailabilityTest"
Task: "T018 PhoneRegistrationTest con username"
```

## Parallel Example: User Story 4

```text
Task: "T033 MeResource + username"
Task: "T034 AdminResource + username"
Task: "T036 perfil muestra usuario"
Task: "T037 admin muestra usuario"
```

---

## Implementation Strategy

### MVP First (Phase 2 + US1)

1. Phase 1 and Phase 2: login by phone works again with the new provider.
2. US1: three-step registration.
3. **Stop and validate**: quickstart.md, walkthrough 1.

### Incremental Delivery

1. US2: login by username.
2. US3: business without a services list.
3. US4: show the username.
4. Polish: full suite, README and walkthroughs.

### Notes

- Do not commit unless the user asks.
- V4 empties the development database. Before applying it, warn the user that the test accounts will be deleted.
