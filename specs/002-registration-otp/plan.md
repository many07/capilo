# Implementation Plan: Verificación del correo con código al registrarse

**Branch**: `002-registration-otp` | **Date**: 2026-12-06 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/002-registration-otp/spec.md`

## Summary

El registro de gestores deja la cuenta y su negocio **pendientes** y envía por correo un código de
6 dígitos (vence en 15 min, 5 intentos, reenvío cada 60 s). Al confirmarlo, la cuenta y el negocio
se activan y el frontend inicia sesión con las credenciales que aún tiene en memoria. Una cuenta
pendiente no puede ingresar (el mismo `SecurityIdentityAugmentor` que hoy rechaza cuentas
bloqueadas), su negocio no tiene página pública ni aparece al administrador. El código se guarda
legible en la base de datos (aclaración 2026-12-06) y en pruebas el mailer simulado no envía nada:
la prueba lee el código de la tabla y lo confirma por el endpoint normal.

## Technical Context

**Language/Version**: Java 21 (backend), TypeScript con Angular 21 (frontend) — sin cambios

**Primary Dependencies**: Quarkus 3.40 LTS (REST, Hibernate ORM Panache, Flyway, Security JPA,
Mailer), Quinoa, Angular — sin dependencias nuevas

**Storage**: PostgreSQL; migración nueva `V2__email_verification.sql`

**Testing**: `@QuarkusTest` + REST Assured con Dev Services PostgreSQL; mailer en modo mock en
`%test` (ya configurado)

**Target Platform**: Servidor JVM; navegadores de escritorio y celular

**Project Type**: Aplicación web (backend + frontend servidos en el mismo origen)

**Performance Goals**: Correo enviado en < 1 min (SC-001); el resto, igual que V0

**Constraints**: Zona `America/Santo_Domingo` vía `PlatformClock`; textos en español; sin
secretos en el código; teclado numérico en celular

**Scale/Scope**: Igual que V0 (decenas de negocios); 1 tabla nueva, 2 columnas, 3 endpoints, 1
pantalla nueva y cambios en 2 pantallas

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Cómo se cumple | Estado |
|-----------|----------------|--------|
| I. Simplicidad | Reutiliza el augmentor, el mailer y el patrón de restablecer contraseña; una tabla y dos banderas; sin librerías nuevas ni colas | ✅ |
| II. Inglés en código, español al usuario | Nombres `EmailVerification*`; mensajes y correo en español (RF-09) | ✅ |
| III. Cero alcance fantasma | Solo lo que pide la spec 002; sin SMS, enlaces ni borrado automático | ✅ |
| IV. Verificable por no técnicos | CA-01 a CA-09 se recorren en la app (código visible en el log en desarrollo). US3 es verificable solo con pruebas automáticas; aceptado en la spec porque no cambia la experiencia del usuario | ✅ (excepción documentada) |
| V. Datos con respeto, sin secretos | No se pide ningún dato nuevo; el código es temporal; credenciales SMTP siguen en variables de entorno; la contraseña solo vive en memoria del navegador, nunca en almacenamiento | ✅ |
| VI. Escritorio y móvil | Pantalla del código con `inputmode="numeric"` y `autocomplete="one-time-code"`, mismo CSS mobile-first | ✅ |

**Post-diseño**: sin violaciones nuevas; la tabla de Complexity Tracking queda vacía.

## Project Structure

### Documentation (this feature)

```text
specs/002-registration-otp/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── rest-api.md
└── tasks.md             # /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/resources/db/migration/
└── V2__email_verification.sql            # nuevo

backend/src/main/java/com/capilo/
├── auth/
│   ├── AppUser.java                      # + emailVerified
│   ├── EmailVerificationCode.java        # nuevo (entidad)
│   ├── EmailVerificationService.java     # nuevo: generar, enviar, confirmar
│   ├── EmailVerificationResource.java    # nuevo: /auth/verification/*
│   ├── RegistrationResource.java         # pendiente + re-registro
│   ├── UserLookup.java                   # exige emailVerified
│   ├── PasswordResetResource.java        # no envía a cuentas pendientes
│   └── AdminBootstrap.java               # admin nace verificado
├── business/Business.java                # + pendingVerification
├── publicsite/PublicResource.java        # 404 si el negocio está pendiente
└── admin/AdminResource.java              # oculta pendientes

backend/src/test/java/com/capilo/auth/
└── RegistrationVerificationTest.java     # nuevo (US3, CA-10, CA-11 y reglas)

frontend/src/app/
├── auth/
│   ├── register.page.ts                  # navega a /confirmar-correo
│   ├── verify-email.page.ts              # nuevo
│   ├── pending-credentials.service.ts    # nuevo: credenciales solo en memoria
│   └── login.page.ts                     # aviso de cuenta pendiente (CA-04)
└── app.routes.ts                         # + /confirmar-correo
```

**Structure Decision**: Se mantiene la estructura web de V0 (`backend/` + `frontend/`); todo lo
nuevo vive en el paquete `auth` y en `frontend/src/app/auth`, junto al registro y al
restablecimiento de contraseña.

## Complexity Tracking

Sin violaciones que justificar.
