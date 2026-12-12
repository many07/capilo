---

description: "Task list for 003-account-signup-businesses"
---

# Tasks: Cuenta con teléfono validado y negocios agregados después del registro

**Input**: Design documents from `specs/003-account-signup-businesses/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/rest-api.md, quickstart.md

**Tests**: Incluidas. La spec las pide de forma explícita (US5, RF-18, SC-006). Además cubren las
reglas de seguridad: códigos, unicidad, cuentas pendientes y recuperación sin revelar cuentas.
Se usa `@QuarkusTest` con el envío simulado en `%test`.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1–US5)
- Rutas de la app web: `backend/src/`, `frontend/src/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Configuración. El proyecto y sus dependencias ya existen; no se agrega ninguna
librería (plan.md → Technical Context).

- [X] T001 Update backend/src/main/resources/application.properties:
  - `quarkus.http.auth.form.username-parameter=phone` (research §2).
  - `capilo.admin.phone=${CAPILO_ADMIN_PHONE:}` next to the existing admin settings.
  - `capilo.phone-messages.mock=false`, overridden to `true` in `%dev` and `%test` (research §1, RF-18).
  - `capilo.twilio.account-sid`, `capilo.twilio.auth-token`, `capilo.twilio.whatsapp-from`, `capilo.twilio.whatsapp-template-sid` and `capilo.twilio.sms-from`, each read from its `CAPILO_TWILIO_*` environment variable with an empty default (no secrets in code, Principle V).
- [X] T002 [P] Add the new variables to backend/.env.example as commented, empty entries: `CAPILO_ADMIN_PHONE` and the five `CAPILO_TWILIO_*` variables (research §1).

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Esquema, entidades, envío de códigos y la regla "solo las cuentas con el teléfono
confirmado se autentican", que todas las historias necesitan.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

### Esquema y entidades

- [X] T003 Create backend/src/main/resources/db/migration/V3__account_phone_businesses.sql in this order:
  1. `TRUNCATE` every data table `CASCADE` (research §6).
  2. Alter `app_user`:
     - add data-model.md `AppUser.fullName`, `AppUser.phone`, `AppUser.documentType`, `AppUser.documentNumber` and `AppUser.phoneVerified`;
     - add the check `CHECK (role = 'ADMIN' OR document_type IS NOT NULL)` from data-model.md `AppUser.documentType`;
     - replace the `UNIQUE` on data-model.md `AppUser.email` with the partial unique index `WHERE phone_verified`;
     - add the partial unique index on `(document_type, document_number) WHERE phone_verified`;
     - change the default of data-model.md `AppUser.emailVerified` to `FALSE`.
  3. Rename `email_verification_code` to `verification_code` and add data-model.md `VerificationCode.purpose` and `VerificationCode.channel`, with the index on `(user_id, purpose)`. Keep the existing checks on `VerificationCode.code`, `VerificationCode.failedAttempts` and `VerificationCode.userId`.
  4. Alter `business`: add data-model.md `Business.address` and `Business.rnc`, and drop `Business.pendingVerification`.
  5. Make data-model.md `ServiceOffering.price` nullable, keeping its `>= 0` check.
  6. Drop `password_reset_token` (data-model.md → Se elimina).
- [X] T004 [P] Update backend/src/main/java/com/capilo/auth/AppUser.java:
  - add `fullName` (data-model.md `AppUser.fullName`);
  - add `phone` as `@Username` (data-model.md `AppUser.phone`), plus `documentType` (enum CEDULA/PASSPORT), `documentNumber` and `phoneVerified` (data-model.md `AppUser.documentType`, `AppUser.documentNumber`, `AppUser.phoneVerified`);
  - remove `@Username` from `email` (data-model.md `AppUser.email`) and default `emailVerified` to `false` (data-model.md `AppUser.emailVerified`);
  - add `findByPhone(String)`, which normalizes the phone with `DominicanPhone` (T007).
- [X] T005 [P] Rename backend/src/main/java/com/capilo/auth/EmailVerificationCode.java to VerificationCode.java:
  - add `purpose` (enum PHONE/EMAIL/PASSWORD_RESET) and `channel` (enum WHATSAPP/SMS/EMAIL) (data-model.md `VerificationCode.purpose`, `VerificationCode.channel`);
  - scope `latestNotVoided` and `latestNotVoidedForUpdate` to `(userId, purpose)`.
- [X] T006 [P] Update backend/src/main/java/com/capilo/business/Business.java: add `address` and `rnc` (data-model.md `Business.address`, `Business.rnc`) and remove `pendingVerification`. In backend/src/main/java/com/capilo/catalog/ServiceOffering.java, make `price` nullable (data-model.md `ServiceOffering.price`).

### Validación y envío

- [X] T007 [P] Create backend/src/main/java/com/capilo/common/DominicanPhone.java with `normalize(raw)`, which returns 10 digits or null (research §9). It strips spaces, dashes, dots and parentheses, and a leading `+1` or `1` when 11 digits remain. Keep backend/src/main/java/com/capilo/common/PhoneNumbers.java unchanged for client bookings.
- [X] T008 [P] Extend backend/src/main/java/com/capilo/auth/Credentials.java:
  - `requireFullName` returning the trimmed name (data-model.md `AppUser.fullName`, research §9), `requirePhone`, `requireDocument(type, number)` returning the normalized number, and `normalizeRnc` returning null when empty;
  - Spanish messages and `field` names exactly as in contracts/rest-api.md (research §9).
- [X] T009 [P] Create backend/src/main/java/com/capilo/common/PhoneMessenger.java (research §1):
  - `send(phone, code, boolean resend)` returns the channel used.
  - In mock mode it logs `[mensaje simulado] Código para <phone>: <code>` and returns WHATSAPP, or SMS when `resend`.
  - Otherwise it calls the Twilio Messages API with `java.net.http.HttpClient` and Basic auth: WhatsApp template (`ContentSid`, `ContentVariables`) first, then SMS on any failure. When `resend` is true it goes straight to SMS.
  - Throws `ApiExceptions.Unavailable("No pudimos enviar el código. Intenta de nuevo.")` when the send fails or Twilio is not configured.
- [X] T010 Replace backend/src/main/java/com/capilo/auth/EmailVerificationService.java with backend/src/main/java/com/capilo/auth/VerificationCodeService.java (research §3):
  - `canResend(user, purpose)`: true when 60 s have passed since data-model.md `VerificationCode.sentAt` of the latest code of that purpose.
  - `issue(user, purpose, boolean resend)`, which voids previous codes of that purpose, stores the new one with its data-model.md `VerificationCode.channel` and `VerificationCode.sentAt`, and sends it. PHONE and PASSWORD_RESET go through `PhoneMessenger`; EMAIL goes through `Mailer`, keeping the `[correo simulado]` log line.
  - `check(phone or user, purpose, code)`: the confirm algorithm of spec 002, with the row lock, `failedAttempts` and the same messages, returning the user on success. It applies data-model.md `VerificationCode.expiresAt`, `VerificationCode.failedAttempts`, `VerificationCode.usedAt` and `VerificationCode.voidedAt`.

### Autenticación y limpieza

- [X] T011 Update backend/src/main/java/com/capilo/auth/UserLookup.java: look up by phone and require `!blocked && phoneVerified`. Keep backend/src/main/java/com/capilo/auth/BlockedAccountAugmentor.java as is (research §2).
- [X] T012 Update backend/src/main/java/com/capilo/auth/AdminBootstrap.java: require `capilo.admin.phone` along with email and password, and create the admin with `phoneVerified = true`, full name "Administrador" (data-model.md `AppUser.fullName`) and no document (data-model.md `AppUser.documentType`: `NULL` only for the admin). Update the warning text to name `CAPILO_ADMIN_PHONE`.
- [X] T013 Remove the pending-business logic:
  - the `pendingVerification` filters in backend/src/main/java/com/capilo/publicsite/PublicResource.java;
  - the `emailVerified` filters in backend/src/main/java/com/capilo/admin/AdminResource.java, which now filters managers by `phoneVerified`;
  - in that same file, add `fullName` and `phone` to `ManagerRef` and `ManagerWithBusinesses` (contracts → Endpoints que cambian).
- [X] T014 Delete backend/src/main/java/com/capilo/auth/PasswordResetToken.java and backend/src/main/java/com/capilo/auth/EmailVerificationResource.java (spec 002 version), and remove the references to them. So the backend compiles at the end of this phase:
  - reduce backend/src/main/java/com/capilo/auth/RegistrationResource.java and backend/src/main/java/com/capilo/auth/PasswordResetResource.java to stubs: same paths, each method throws a `501` with "Disponible pronto." (no reference to `EmailVerificationService`, `pendingVerification` or `PasswordResetToken`);
  - T022 and T024 replace those stubs in US1.

### Pruebas y modelos compartidos

- [X] T015 Update backend/src/test/java/com/capilo/TestData.java:
  - `user(email, role)` creates an active account with a full name, a unique random 809 phone, a CEDULA with a random 11-digit number and `phoneVerified = true`;
  - add `phoneOf(email)`;
  - `login(email)` logs in with `phone` and the password;
  - add `code(phone or email, purpose)`, which reads the latest non-voided code from `verification_code`.
- [X] T016 Delete the spec 002 tests that no longer apply: backend/src/test/java/com/capilo/auth/RegistrationVerificationTest.java, VerificationResendTest.java and RegistrationEndToEndTest.java. Their rules are covered again in T018, T019 and T049. Then run `mvnw test` and confirm the rest of the suite (access control, availability, bookings) passes with the new TestData.
- [X] T017 [P] Update frontend/src/app/core/models.ts: `Me` gets `fullName`, `phone`, `email`, `emailVerified`, `documentType` and `documentNumber` (contracts → `GET /me`), and `ServiceItem.price` becomes `number | null`.

**Checkpoint**: El esquema, los códigos y el ingreso por teléfono están listos; el backend compila
(registro y recuperación responden `501` hasta US1) y las pruebas existentes pasan.

---

## Phase 3: User Story 1 - Crear la cuenta y confirmar el teléfono (Priority: P1) 🎯 MVP

**Goal**: Registrarse sin negocio, confirmar el teléfono con un código y entrar con teléfono y
contraseña. Incluye recuperar la contraseña por código (CA-23).

**Independent Test**: Quickstart recorridos 1 y 5: crear la cuenta, confirmar el código del log,
ingresar con el teléfono y recuperar la contraseña.

### Tests for User Story 1 ⚠️

> **NOTE: Write these tests FIRST, ensure they FAIL before implementation**

- [X] T018 [P] [US1] Create backend/src/test/java/com/capilo/auth/PhoneRegistrationTest.java:
  - CA-01: `201 { phone, channel, pending }` with no business created.
  - CA-02: the confirmed code activates the account and allows login.
  - CA-03: one case per invalid field, including `fullName` empty or of 1 character, with the messages from contracts.
  - CA-04: `409` for the phone, email or document of an active account.
  - RF-07: re-registering a pending phone replaces its data.
  - Research §5: confirming deletes other pending accounts with the same email or document, and returns `409` if an active one already has them.
  - CA-05: `status` and `401` on login for pending accounts.
  - CA-06: login with the phone written in several formats.
- [X] T019 [P] [US1] Create backend/src/test/java/com/capilo/auth/PhoneCodeRulesTest.java:
  - CA-07: wrong code; resend before 60 s sends nothing; a resend goes by SMS and voids the previous code; expired code; 5 failures.
  - The `resend` and `password-reset` responses are identical for unknown phones.
- [X] T020 [P] [US1] Create backend/src/test/java/com/capilo/auth/PasswordResetByPhoneTest.java:
  - CA-23: request a code, confirm with a new password, log in with it, and the old password fails.
  - Pending and blocked accounts get no code.
  - A new password shorter than 8 characters gets `400`.
- [X] T021 [P] [US1] Create backend/src/test/java/com/capilo/common/DominicanPhoneTest.java covering the research §9 formats: `809-555-1234`, `+1 809 555 1234`, `18095551234`, `(829) 555-1234`. It rejects `8005551234`, `+34600000000` and 9-digit numbers.

### Implementation for User Story 1

- [X] T022 [US1] Rewrite backend/src/main/java/com/capilo/auth/RegistrationResource.java per contracts → `POST /auth/register`:
  - validate with `Credentials`, including `fullName` (data-model.md `AppUser.fullName`);
  - `409` when the phone, email or document belongs to an active account;
  - reuse a pending account with the same phone, replacing its name, email, document and password (RF-07);
  - otherwise create a pending MANAGER without a business and issue a PHONE code;
  - respond `201 { phone, channel, pending: true }`.
- [X] T023 [US1] Create backend/src/main/java/com/capilo/auth/PhoneVerificationResource.java under `/auth/verification` with `confirm`, `resend` and `status`, exactly as in contracts → Cuenta:
  - `confirm` checks the PHONE code, enforces research §5 (deletes matching pending accounts, or `409`) and sets `phoneVerified`;
  - `resend` always goes by SMS.
- [X] T024 [US1] Rewrite backend/src/main/java/com/capilo/auth/PasswordResetResource.java per contracts → `POST /auth/password-reset` and `/confirm`: PASSWORD_RESET codes via `VerificationCodeService`, the same `202` message whether or not the account exists, and the new password stored with bcrypt (RF-12).
- [X] T025 [P] [US1] Update frontend/src/app/auth/register.page.ts per contracts → `/registro`:
  - fields: Nombre completo (`autocomplete="name"`), Teléfono (`inputmode="tel"`), Correo, Documento (Cédula/Pasaporte selector plus number) and Contraseña with Mostrar;
  - errors shown next to each field;
  - after `201`, store the credentials in `PendingCredentialsService` and navigate to `/confirmar-telefono?telefono=…&canal=…`.
- [X] T026 [US1] Create frontend/src/app/auth/verify-phone.page.ts from verify-email.page.ts and delete verify-email.page.ts:
  - text: "Te enviamos un código de 6 dígitos por WhatsApp/SMS al <teléfono>…";
  - "Enviar un código nuevo por SMS", with the 60 s wait;
  - on success, log in with the pending credentials and go to `/negocios/nuevo`, or to `/ingresar?activada=1` if no credentials are held;
  - `.auth-card` style.
- [X] T027 [US1] Update frontend/src/app/auth/login.page.ts:
  - "Teléfono" field with `inputmode="tel"` and `autocomplete="tel"`, sent as `phone`;
  - pending message "Debes confirmar tu teléfono antes de ingresar." and resend buttons pointing to `/confirmar-telefono`;
  - error "Teléfono o contraseña incorrectos, o la cuenta está bloqueada.";
  - `goHome` sends managers without businesses to `/negocios/nuevo`.
- [X] T028 [US1] Update frontend/src/app/core/auth.service.ts so `login(phone, password)` posts the `phone` form field.
- [X] T029 [US1] Rewrite frontend/src/app/auth/forgot-password.page.ts as two steps in the same `.auth-card`:
  1. the phone, then the generic message;
  2. the code (`inputmode="numeric"`, `autocomplete="one-time-code"`) and the new password (with Mostrar), then success, which links to `/ingresar`.

  Delete frontend/src/app/auth/new-password.page.ts.
- [X] T030 [US1] Update frontend/src/app/app.routes.ts: add `confirmar-telefono`; remove `confirmar-correo` and `nueva-contrasena`.

**Checkpoint**: Se puede crear una cuenta, confirmarla, ingresar con el teléfono y recuperar la
contraseña; T018 a T021 pasan.

---

## Phase 4: User Story 2 - Agregar un negocio con servicios por defecto (Priority: P1)

**Goal**: Con la cuenta activa, crear un negocio (nombre, dirección y RNC opcional) con la lista
editable de 11 servicios; precio opcional en todos los servicios.

**Independent Test**: Quickstart recorrido 2: guardar sin tocar la lista y ver los 11 servicios en
Servicios y en la página pública con "Precio a consultar".

### Tests for User Story 2 ⚠️

- [X] T031 [P] [US2] Create backend/src/test/java/com/capilo/business/BusinessCreationTest.java:
  - CA-09: `GET /businesses/default-services` returns the 11 items in order.
  - CA-10: the business is saved with exactly the sent list, including edits, removals and additions.
  - CA-11: `400` for a missing name or address, an invalid RNC, or an invalid service, and nothing is created.
  - CA-12: the RNC is optional.
  - CA-13: the creator gets access and the public page lists the services.
  - CA-20: works with an unvalidated email.
  - RF-15: a failing service rolls back the whole business.
  - Unauthenticated users get `401`.
- [X] T032 [P] [US2] Create backend/src/test/java/com/capilo/catalog/OptionalPriceTest.java (RF-17): create and update a service with `price: null`; a negative price gets `400`; `GET /public/businesses/{slug}` returns `price: null`.

### Implementation for User Story 2

- [X] T033 [P] [US2] Create backend/src/main/java/com/capilo/business/DefaultServices.java with the ordered list from data-model.md → DefaultServices (CA-09).
- [X] T034 [US2] Create backend/src/main/java/com/capilo/business/BusinessCreationResource.java (`@Authenticated`, managers only):
  - `GET /businesses/default-services`;
  - `POST /businesses`, validating data-model.md `Business.address` and `Business.rnc` (via `Credentials.normalizeRnc`), the name, and each service (name, `durationMinutes > 0`, optional price, as in ServiceResource);
  - in one transaction, create the business with `SlugGenerator.uniqueSlug`, its active services and the creator's `BusinessAccess`;
  - `field` values as in contracts → Negocios.
- [X] T035 [US2] Update backend/src/main/java/com/capilo/catalog/ServiceResource.java so `price` is optional (data-model.md `ServiceOffering.price`), keeping the `>= 0` and 2-decimals rule when present.
- [X] T036 [P] [US2] Add `createBusiness(...)` and `defaultServices()` to frontend/src/app/manager/manager-api.service.ts (or a new frontend/src/app/business/business-api.service.ts), with `price` as `number | null`.
- [X] T037 [US2] Create frontend/src/app/business/add-business.page.ts at route `/negocios/nuevo` (contracts → Frontend):
  - title "Agrega tu negocio" in `.auth-card.wide`: add `.auth-card.wide { max-width: 640px; }` to frontend/src/styles.css; Nombre, Dirección and "RNC (opcional)";
  - the service list loaded from `default-services`, with editable name, duration (minutes) and optional "Precio (RD$)", "Quitar" per row and "Agregar servicio", stacked on mobile (research §10);
  - errors per field; on success, navigate to `/gestion/<id>/agenda` and refresh `AuthService.me`.
- [X] T038 [US2] Update frontend/src/app/manager/services.page.ts: the price field is optional (no `required`), sends `null` when empty, and shows "Precio a consultar" when null (0 stays "Gratis").
- [X] T039 [P] [US2] Update frontend/src/app/public/business.page.ts to show "Precio a consultar" when `price` is null.
- [X] T040 [US2] Register `negocios/nuevo` in frontend/src/app/app.routes.ts behind the existing logged-in guard in frontend/src/app/core/guards.ts.

**Checkpoint**: US1 + US2 forman el MVP: cuenta nueva → primer negocio con servicios → agenda.

---

## Phase 5: User Story 3 - Tener y cambiar entre varios negocios (Priority: P2)

**Goal**: "Mis negocios" con la lista y "Agregar negocio"; acceso desde la barra superior.

**Independent Test**: Quickstart recorrido 3: dos negocios, entrar a cada uno sin mezclar datos.

### Tests for User Story 3 ⚠️

- [X] T041 [P] [US3] Add a CA-15 test to backend/src/test/java/com/capilo/business/BusinessCreationTest.java: a manager creates businesses A and B; `GET /me` lists both; `GET /businesses/{A}/services` never returns B's services, and vice versa.

### Implementation for User Story 3

- [X] T042 [P] [US3] Create frontend/src/app/business/my-businesses.page.ts at route `/negocios`: "Mis negocios", the list from `AuthService.me().businesses` with a link to `/gestion/<id>/agenda` each, and the "Agregar negocio" button to `/negocios/nuevo`. Usable on mobile.
- [X] T043 [US3] Update frontend/src/app/app.ts header: for MANAGER sessions show the "Mis negocios" (`/negocios`) and "Mi perfil" (`/perfil`) links next to the phone and "Cerrar sesión" (CA-16). Register `negocios` in frontend/src/app/app.routes.ts behind the logged-in guard.

**Checkpoint**: Una persona con varios negocios entra a cada uno desde "Mis negocios".

---

## Phase 6: User Story 4 - Validar el correo desde el perfil (Priority: P3)

**Goal**: "Mi perfil" muestra los datos de la cuenta y permite validar el correo con un código,
sin bloquear nada.

**Independent Test**: Quickstart recorrido 4: el correo "Pendiente de validar" pasa a "Validado".

### Tests for User Story 4 ⚠️

- [X] T044 [P] [US4] Create backend/src/test/java/com/capilo/auth/EmailValidationTest.java:
  - CA-17: `GET /me` includes phone, document and `emailVerified: false`.
  - CA-18: `POST /me/email-verification` sends an EMAIL code to the mock mailbox; confirming it sets `emailVerified: true`.
  - CA-19: wrong or expired code, `429` within 60 s, and `409` when already validated.
  - Unauthenticated users get `401`.

### Implementation for User Story 4

- [X] T045 [US4] Update backend/src/main/java/com/capilo/auth/MeResource.java so `GET /me` returns `{ fullName, phone, email, emailVerified, documentType, documentNumber, role, businesses }` (contracts → Perfil).
- [X] T046 [US4] Create backend/src/main/java/com/capilo/auth/EmailVerificationResource.java under `/me/email-verification` (`@Authenticated`) with `POST` (issue an EMAIL code; `409` if already validated, `429` if within 60 s) and `POST confirm { code }` (check the code and set data-model.md `AppUser.emailVerified`). For the `429`, add `ApiExceptions.TooSoon` in backend/src/main/java/com/capilo/common/ApiExceptions.java and its mapper to `429` in backend/src/main/java/com/capilo/common/ApiExceptionMappers.java.
- [X] T047 [P] [US4] Create frontend/src/app/account/profile.page.ts at route `/perfil` and register it in frontend/src/app/app.routes.ts behind the guard:
  - "Mi perfil" with Nombre completo, Teléfono, Documento (Cédula/Pasaporte and number) and Correo with a "Validado" or "Pendiente de validar" badge;
  - when pending, "Validar correo" sends the code and shows the code input (`inputmode="numeric"`, `autocomplete="one-time-code"`) with "Confirmar" and "Enviar un código nuevo";
  - Spanish messages from contracts.

**Checkpoint**: El correo se valida desde el perfil; agregar negocios nunca lo exige.

---

## Phase 7: User Story 5 - Validar el registro en pruebas sin enviar mensajes (Priority: P3)

**Goal**: Recorrido completo automatizado sin WhatsApp, SMS ni correos reales.

**Independent Test**: `mvnw test` pasa y ningún mensaje sale del entorno de pruebas.

- [X] T048 [P] [US5] Add the `@QuarkusTest` backend/src/test/java/com/capilo/common/PhoneMessengerTest.java, which runs with the `%test` profile (`capilo.phone-messages.mock=true`, no Twilio credentials):
  - `send(phone, code, false)` returns WHATSAPP and `send(phone, code, true)` returns SMS;
  - neither call throws, which proves no HTTP request was attempted (without credentials a real send throws `Unavailable`);
  - plain assertions only, no mocking library.
- [X] T049 [US5] Create backend/src/test/java/com/capilo/auth/AccountJourneyEndToEndTest.java (CA-21, CA-22, SC-006): register → read the PHONE code from the database → confirm → log in with the phone → `POST /businesses` with the default list → request and confirm the EMAIL code read from the database → `GET /me` shows `emailVerified: true` and one business. Assert the mock mailbox holds exactly that one email and nothing was sent by phone.

**Checkpoint**: SC-006 cumplido.

---

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T050 [P] Update README.md:
  - the actors and flow (account with phone → businesses);
  - the variables table: `CAPILO_ADMIN_PHONE`, `CAPILO_TWILIO_*`;
  - logging in with phone;
  - a note that the V3 migration empties the development database.
- [X] T051 [P] Update the admin screen frontend/src/app/admin/admin.page.ts and frontend/src/app/admin/admin-api.service.ts to show each manager's full name, phone and email per contracts → Endpoints que cambian.
- [X] T052 Remove the leftovers of spec 002 in frontend/src/app/auth/ (unused `PendingCredentialsService` paths, `/confirmar-correo` links) and backend imports. Search for `emailVerified` filters, `pendingVerification`, `PasswordResetToken` and `confirmar-correo`, and fix any remaining reference.
- [X] T053 Run `mvnw test` in backend/ (all green) and `npx tsc -p tsconfig.app.json --noEmit` plus `npx ng build` in frontend/ (no errors).
- [X] T054 Walk through specs/003-account-signup-businesses/quickstart.md recorridos 1–6 against the running dev app (port 8080), on desktop and at 390 px wide. Capture screenshots of `/registro`, `/confirmar-telefono`, `/negocios/nuevo`, `/negocios` and `/perfil` to check the layout (Principle VI). Fix anything that fails.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: none.
- **Foundational (Phase 2)**: depends on Setup and blocks every story.
  - T003 runs first.
  - T004–T009 run in parallel.
  - T010 needs T005 and T009.
  - T011–T014 need T004.
  - T015 and T016 need T004–T014.
- **US1 (Phase 3)**: needs Phase 2. T022 and T024 replace the `501` stubs left by T014.
- **US2 (Phase 4)**: needs Phase 2. Its backend can be built in parallel with US1; its frontend flow starts from the US1 login (T027 `goHome`).
- **US3 (Phase 5)**: needs US2 (businesses must exist).
- **US4 (Phase 6)**: needs Phase 2. It is independent of US2 and US3 except for the header link added in T043.
- **US5 (Phase 7)**: needs US1, US2 and US4 (it walks all three).
- **Polish (Phase 8)**: after the stories to be delivered.

### Within Each User Story

- Tests first, failing.
- Backend endpoints, then frontend pages, then routes.

### Parallel Opportunities

- **Phase 2**: T004, T005, T006, T007, T008, T009 and T017 touch different files.
- **US1**: tests T018–T021 run together; T025 runs in parallel with the backend tasks T022–T024.
- **US2**: T031, T032, T033 and T036 run together; T039 runs in parallel with T037 and T038.
- **Across stories**: with Phase 2 done, US1 (backend) and US4 (backend) can proceed in parallel.

---

## Parallel Example: User Story 1

```text
Task: "T018 PhoneRegistrationTest in backend/src/test/java/com/capilo/auth/PhoneRegistrationTest.java"
Task: "T019 PhoneCodeRulesTest in backend/src/test/java/com/capilo/auth/PhoneCodeRulesTest.java"
Task: "T020 PasswordResetByPhoneTest in backend/src/test/java/com/capilo/auth/PasswordResetByPhoneTest.java"
Task: "T021 DominicanPhoneTest in backend/src/test/java/com/capilo/common/DominicanPhoneTest.java"
```

## Parallel Example: User Story 2

```text
Task: "T031 BusinessCreationTest in backend/src/test/java/com/capilo/business/BusinessCreationTest.java"
Task: "T032 OptionalPriceTest in backend/src/test/java/com/capilo/catalog/OptionalPriceTest.java"
Task: "T033 DefaultServices in backend/src/main/java/com/capilo/business/DefaultServices.java"
```

---

## Implementation Strategy

### MVP First (User Stories 1 + 2)

1. Phase 1 + Phase 2. Checkpoint: the existing suite passes with phone login.
2. US1: an account is created and confirmed with the phone.
3. US2: the first business with the default services.
4. **STOP and VALIDATE**: quickstart recorridos 1, 2 and 5. Without US2, a new account has nowhere to go, so both P1 stories make the minimum useful delivery.

### Incremental Delivery

1. MVP (US1 + US2).
2. US3: several businesses and the header navigation.
3. US4: profile and email validation.
4. US5: end-to-end automated journey.
5. Polish: README, admin screen, cleanup, full walkthrough.

### Notes

- [P] tasks touch different files with no pending dependency.
- Twilio is never called in dev or test. Production needs the `CAPILO_TWILIO_*` variables and an approved WhatsApp template (research §1).
- The V3 migration **empties** the dev database (clarification 2026-12-11). Recreate accounts after the first start.
