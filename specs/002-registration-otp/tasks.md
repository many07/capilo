---

description: "Task list for 002-registration-otp"
---

# Tasks: Verificación del correo con código al registrarse

**Input**: Design documents from `specs/002-registration-otp/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/rest-api.md, quickstart.md

**Tests**: Incluidas. La spec las pide de forma explícita (US3, RF-08, SC-004); además cubren las
reglas de seguridad (intentos, vencimiento, cuentas pendientes) con `@QuarkusTest`.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1, US2, US3)
- Rutas de la app web: `backend/src/`, `frontend/src/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Nada que inicializar: el proyecto, las dependencias y el mailer simulado en `%dev` y
`%test` ya existen desde V0 (plan.md → Technical Context).

- [X] T001 Verify `quarkus.mailer.mock=true` is set for `%dev` and `%test` (and absent for `%prod`) so no email leaves the test run (research §9, RF-08), in backend/src/main/resources/application.properties

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Esquema, entidades y la regla "una cuenta pendiente no puede autenticarse", que todas
las historias necesitan.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T002 Create migration adding `AppUser.email_verified` and `Business.pending_verification` (data-model.md → Cambios en entidades existentes; defaults keep existing rows verified, RF-10) and table `email_verification_code` with `EmailVerificationCode.user_id`, `EmailVerificationCode.code`, `EmailVerificationCode.sent_at`, `EmailVerificationCode.expires_at`, `EmailVerificationCode.failed_attempts`, `EmailVerificationCode.used_at`, `EmailVerificationCode.voided_at` and their CHECKs/index exactly as in data-model.md, in backend/src/main/resources/db/migration/V2__email_verification.sql
- [X] T003 [P] Add `public boolean emailVerified = true;` mapped to `AppUser.email_verified` (data-model.md); the Java default `true` keeps `TestData` and `AdminBootstrap` users verified, in backend/src/main/java/com/capilo/auth/AppUser.java
- [X] T004 [P] Add `public boolean pendingVerification = false;` mapped to `Business.pending_verification` (data-model.md), in backend/src/main/java/com/capilo/business/Business.java
- [X] T005 [P] Create the `EmailVerificationCode` Panache entity (fields per data-model.md → EmailVerificationCode, timestamps via `PlatformClock`) with a finder for the latest non-voided code of a user, in backend/src/main/java/com/capilo/auth/EmailVerificationCode.java
- [X] T006 Make `activeUserId` return null when the account is blocked **or** `AppUser.email_verified` is false, so `BlockedAccountAugmentor` fails login and cookie requests with 401 (research §1, RF-03), in backend/src/main/java/com/capilo/auth/UserLookup.java
- [X] T007 Create `EmailVerificationService` with: `generateCode()` (`SecureRandom`, `%06d`, research §3); `sendNewCode(user)` that voids previous codes, persists a code with `expires_at = sent_at + 15 min`, sends the Spanish email from contracts/rest-api.md → Correo and, when `quarkus.mailer.mock` is true, logs `[correo simulado] Código para <correo>: <código>`; `canResend(user)` (≥ 60 s since last `sent_at`); a mail failure becomes 503 "No pudimos enviar el código. Intenta de nuevo." (research §9), in backend/src/main/java/com/capilo/auth/EmailVerificationService.java

**Checkpoint**: Migración aplicada, `./mvnw test` de V0 sigue en verde (10/10).

---

## Phase 3: User Story 1 - Confirmar el correo con el código (Priority: P1) 🎯 MVP

**Goal**: Registrarse deja la cuenta y el negocio pendientes; escribir el código correcto los
activa y entra a la agenda; una cuenta pendiente no entra ni se ve.

**Independent Test**: Registrar Ana, copiar el código del log, escribirlo → agenda de Salón Luna;
con otra cuenta sin confirmar, el login muestra "Debes confirmar tu correo antes de ingresar." y su
página pública no existe (quickstart 1–5, 10, 11).

### Tests for User Story 1

- [X] T008 [P] [US1] Write `@QuarkusTest` cases for CA-02, CA-03, CA-04, CA-05 and RF-10: register → login 401 and `/verification/status` → `{pending:true}`; wrong password → status 401; wrong code → 400 "El código no es correcto." with one failed attempt; `12 34-56` normalization and `123` → "El código debe tener 6 dígitos." without counting; correct code → 204 then login 200 and `/me` shows the business; pending business → public 404 and absent from `/admin/businesses` and `/admin/managers`, grant access → 404; re-register a verified email → 409; re-register a pending email → 201 with the new business name; users created by `TestData` log in without code, in backend/src/test/java/com/capilo/auth/RegistrationVerificationTest.java

### Implementation for User Story 1

- [X] T009 [US1] Change registration: new account with `AppUser.email_verified` false and business with `Business.pending_verification` true (data-model.md), call `EmailVerificationService.sendNewCode`, respond `201 { email, pending: true }`; if the email belongs to a pending account, update password hash, business name and regenerated slug and send a new code only when `canResend` (research §6); verified account → 409 as today, in backend/src/main/java/com/capilo/auth/RegistrationResource.java
- [X] T010 [US1] Create `POST /auth/verification/confirm` implementing data-model.md → Reglas derivadas → Confirmar: normalize the code, lock the latest non-voided `EmailVerificationCode` row (`PESSIMISTIC_WRITE`, research §4), compare with `MessageDigest.isEqual`, increment `EmailVerificationCode.failed_attempts`, check `EmailVerificationCode.expires_at` and `EmailVerificationCode.used_at`; on success set `used_at`, `AppUser.email_verified` true and `Business.pending_verification` false for the user's businesses; all errors 400 with `field: "code"` and the exact messages of contracts/rest-api.md, in backend/src/main/java/com/capilo/auth/EmailVerificationResource.java
- [X] T011 [US1] Add `POST /auth/verification/status` to the same resource: `200 {pending:true}` only when the account exists, is pending and `BcryptUtil.matches` the password; 401 otherwise (research §2), in backend/src/main/java/com/capilo/auth/EmailVerificationResource.java
- [X] T012 [P] [US1] Return 404 for businesses with `Business.pending_verification` true (data-model.md) in the business lookup used by every public endpoint, in backend/src/main/java/com/capilo/publicsite/PublicResource.java
- [X] T013 [P] [US1] Hide pending businesses and unverified managers from `GET /admin/businesses` and `GET /admin/managers`, and make grant/revoke/block return 404 for them (contracts/rest-api.md → Endpoints que cambian), in backend/src/main/java/com/capilo/admin/AdminResource.java
- [X] T014 [P] [US1] Skip sending the reset link when `AppUser.email_verified` is false, keeping the same generic 202, in backend/src/main/java/com/capilo/auth/PasswordResetResource.java
- [X] T015 [P] [US1] Create `PendingCredentialsService` (root-provided signal holding email and password **in memory only**, never in storage; `set`, `take`, `clear`), in frontend/src/app/auth/pending-credentials.service.ts
- [X] T016 [US1] Create the `/confirmar-correo` page: reads `?correo=`, shows "Te enviamos un código de 6 dígitos a <correo>. Escríbelo para activar tu cuenta.", one input with `inputmode="numeric"`, `autocomplete="one-time-code"`, `maxlength="9"`, "Confirmar" button, field error under the input; on 204 log in with the pending credentials and navigate to the business agenda, or without them go to `/ingresar` showing "Tu cuenta está activa. Ingresa con tu correo y contraseña." (research §8); register the route in frontend/src/app/app.routes.ts, in frontend/src/app/auth/verify-email.page.ts
- [X] T017 [US1] Change the register page: store the credentials in `PendingCredentialsService` and navigate to `/confirmar-correo?correo=<correo>` instead of logging in, in frontend/src/app/auth/register.page.ts
- [X] T018 [US1] Change the login page: on 401 call `/api/auth/verification/status`; if pending, keep the credentials in `PendingCredentialsService` and show "Debes confirmar tu correo antes de ingresar." with a link to `/confirmar-correo?correo=<correo>`; otherwise keep the current generic message; show the `/confirmar-correo` "cuenta activa" notice when arriving with it, in frontend/src/app/auth/login.page.ts

**Checkpoint**: US1 funciona de punta a punta y T008 pasa.

---

## Phase 4: User Story 2 - Pedir un código nuevo (Priority: P2)

**Goal**: Reenviar el código desde la pantalla de confirmación o desde el aviso del login, con
espera de 60 s, vencimiento de 15 min y anulación tras 5 fallos.

**Independent Test**: Quickstart 6–9: pedir otro código (el anterior deja de servir), pedirlo antes
de 60 s (aviso y sin correo), 5 fallos, código vencido.

### Tests for User Story 2

- [X] T019 [P] [US2] Write `@QuarkusTest` cases for CA-06–CA-09: resend after moving the last `EmailVerificationCode.sent_at` 61 s back → new code and the old one fails; resend within 60 s → 202 and no new row; 5 wrong codes → the sixth (correct) fails with "Superaste los intentos permitidos. Pide un código nuevo."; `EmailVerificationCode.expires_at` set in the past → "El código venció. Pide uno nuevo."; resend for an unknown or verified email → same 202 body, in backend/src/test/java/com/capilo/auth/VerificationResendTest.java

### Implementation for User Story 2

- [X] T020 [US2] Add `POST /auth/verification/resend {email}`: always `202` with "Si hay una cuenta pendiente con ese correo, te enviamos un código nuevo."; sends only for a pending account when `canResend` (research §5), in backend/src/main/java/com/capilo/auth/EmailVerificationResource.java
- [X] T021 [US2] Add "Enviar un código nuevo" to the confirmation page: calls resend, shows the 202 message, disables itself for 60 s and, if pressed again before that, shows "Espera un momento antes de pedir otro código." (CA-07); after an expired or exhausted-code error, point the person to this button, in frontend/src/app/auth/verify-email.page.ts
- [X] T022 [US2] Make the login page's pending notice offer "Enviar un código nuevo", which calls resend and then navigates to `/confirmar-correo?correo=<correo>` (RF-07), in frontend/src/app/auth/login.page.ts

**Checkpoint**: US1 + US2 cubren todos los criterios manuales CA-01 a CA-09.

---

## Phase 5: User Story 3 - Validar el registro en pruebas sin enviar correos (Priority: P3)

**Goal**: Una prueba automática completa el registro leyendo el código guardado, sin enviar
correos.

**Independent Test**: `./mvnw test` ejecuta la prueba de punta a punta en verde.

- [X] T023 [US3] Write the end-to-end `@QuarkusTest` for CA-10 and CA-11: register through `/api/auth/register`, assert the injected `MockMailbox` holds exactly one message for that address (nothing goes to a real server) and that its body contains the stored `EmailVerificationCode.code`, read the code from the database, confirm via `/api/auth/verification/confirm`, then log in and get `/api/me` 200, in backend/src/test/java/com/capilo/auth/RegistrationEndToEndTest.java

**Checkpoint**: Las tres historias funcionan de forma independiente.

---

## Phase 6: Polish & Cross-Cutting Concerns

- [X] T024 [P] Review the new and changed screens at 360 px and desktop width (numeric keyboard on mobile, no horizontal scroll, RF-09) and fix any issue, in frontend/src/styles.css and frontend/src/app/auth/
- [X] T025 [P] Update V0 walkthrough 1 (registration now asks for the code) and add a note pointing to the 002 quickstart, in specs/001-capilo-booking-v0/quickstart.md
- [X] T026 [P] Mention the email verification step and where the code appears in development, in README.md
- [X] T027 Run `./mvnw test` in backend/ and the 11 walkthroughs in specs/002-registration-otp/quickstart.md, fixing any failure

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: sin dependencias.
- **Foundational (Phase 2)**: depende de Setup; bloquea todas las historias. T003–T005 en
  paralelo tras T002; T006 tras T003; T007 tras T005.
- **US1 (Phase 3)**: depende de Foundational. Es el MVP.
- **US2 (Phase 4)**: depende de Foundational y de que exista `EmailVerificationResource` (T010) y
  la página de confirmación (T016), que extiende.
- **US3 (Phase 5)**: depende de T009 y T010 (registro y confirmación); no depende de US2.
- **Polish (Phase 6)**: después de las historias que se quieran entregar.

### Within Each User Story

- Las pruebas se escriben primero y deben fallar antes de implementar.
- Backend (T009–T014) antes que el frontend que lo consume (T016–T018).
- T010 → T011 → T020 tocan el mismo archivo: en orden.
- T016 → T021 y T018 → T022 tocan el mismo archivo: en orden.

### Parallel Opportunities

- Foundational: T003, T004 y T005.
- US1: T008 junto a T009; luego T012, T013, T014 y T015 en paralelo (archivos distintos).
- US2: T019 en paralelo con T020.
- Polish: T024, T025 y T026.

---

## Parallel Example: User Story 1

```text
# Tras T009–T011:
Task: "T012 404 para negocios pendientes en PublicResource.java"
Task: "T013 Ocultar pendientes en AdminResource.java"
Task: "T014 Sin enlace de restablecer para cuentas pendientes en PasswordResetResource.java"
Task: "T015 PendingCredentialsService en pending-credentials.service.ts"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1 + Phase 2.
2. Phase 3 (US1).
3. **Detenerse y validar**: quickstart 1–5, 10, 11 y T008.
4. Sin US2, una persona cuyo código venza queda trabada hasta re-registrarse (RF-06): aceptable
   solo como demostración interna, no para producción.

### Incremental Delivery

1. Foundational → US1 (MVP) → US2 (reenvío, necesario para producción) → US3 (prueba de punta a
   punta) → Polish.
2. Cada historia se valida sola antes de seguir.
