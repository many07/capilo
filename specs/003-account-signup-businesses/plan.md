# Implementation Plan: Cuenta con teléfono validado y negocios agregados después del registro

**Branch**: `003-account-signup-businesses` | **Date**: 2026-12-11 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/003-account-signup-businesses/spec.md`, más la
indicación del usuario para el plan: *"Para el envío de mensajes al teléfono se usaría una cuenta
de Twilio, pendiente de asignar; los mensajes se enviarían al WhatsApp y, en caso de que falle, se
enviaría un SMS."*

## Summary

**Registro y cuenta**
- El registro crea solo la **cuenta**: nombre completo, teléfono dominicano, correo, cédula o
  pasaporte y contraseña.
- La cuenta queda pendiente hasta confirmar un código de 6 dígitos enviado por **WhatsApp**, con
  **SMS** de respaldo, mediante la API REST de Twilio sin SDK.
- Los reenvíos van directo por SMS. Así no hacen falta webhooks para detectar los WhatsApp que
  fallan después (research §1).

**Ingreso**
- Se ingresa con **teléfono y contraseña**: el teléfono pasa a ser el usuario de Security JPA.
- El correo se valida opcionalmente desde "Mi perfil" con un código por correo.
- La contraseña se recupera con un código al teléfono.
- Los tres usos comparten una tabla de códigos con propósito, que generaliza la de la spec 002
  (research §3).

**Negocios y servicios**
- Ya con sesión, la persona agrega negocios (nombre, dirección y RNC opcional) en un solo paso,
  junto con la lista editable de 11 servicios por defecto.
- El precio de los servicios pasa a ser opcional.

**Datos anteriores**: la migración V3 vacía los datos de desarrollo antes de cambiar el esquema
(aclaración del 2026-12-11).

## Technical Context

**Language/Version**: Java 21 (backend), TypeScript con Angular 21 (frontend). Sin cambios.

**Primary Dependencies**: Quarkus 3.40 LTS (REST, Hibernate ORM Panache, Flyway, Security JPA,
Mailer), Quinoa, Angular. **Sin dependencias nuevas**: Twilio se llama con
`java.net.http.HttpClient` (research §1).

**Storage**: PostgreSQL (permanente en desarrollo en el puerto 5434; Dev Services en pruebas).
Migración nueva `V3__account_phone_businesses.sql`.

**Testing**: `@QuarkusTest` y REST Assured. El envío al teléfono y el correo están simulados en
`%test`; las pruebas leen los códigos de `verification_code`. Pruebas de unidad para los
validadores de formato.

**Target Platform**: Servidor JVM; navegadores de escritorio y celular.

**Project Type**: Aplicación web (backend y frontend en el mismo origen, vía Quinoa).

**Performance Goals**:
- El código llega en menos de 1 minuto. Depende de Twilio.
- Crear un negocio con 11 servicios es una sola petición.
- SC-001 (menos de 4 minutos de punta a punta) lo marca la persona, no el sistema.

**Constraints**:
- Textos en español y código en inglés.
- Sin secretos en el código: Twilio y el administrador van por variables de entorno.
- Teclado numérico en los campos de código y teléfono.
- Estilo de cuadro centrado `.auth-card` en las pantallas de cuenta.

**Scale/Scope**: igual que V0 (decenas de negocios).
- 1 migración: 1 tabla renombrada y ampliada, 1 tabla eliminada, 7 columnas nuevas, 1 columna
  eliminada.
- Unos 8 endpoints nuevos o cambiados.
- 3 pantallas nuevas y 4 que cambian.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Cómo se cumple | Estado |
|-----------|----------------|--------|
| I. Simplicidad | Sin SDK de Twilio ni webhooks: dos llamadas HTTP y la regla "el reenvío va por SMS". Una sola tabla de códigos para los tres usos. Se vacía la base en lugar de migrar datos de prueba. Se elimina código: negocio pendiente, `password_reset_token`, `/nueva-contrasena` | ✅ |
| II. Inglés en código, español al usuario | `VerificationCode`, `PhoneMessenger`, `DefaultServices`; todos los textos y mensajes en español | ✅ |
| III. Cero alcance fantasma | Solo lo de la spec y sus aclaraciones. El canal WhatsApp y SMS viene de la indicación del usuario y está en la spec (aclaración del 2026-12-11, RF-04). No se agregan edición del perfil, borrar negocios ni mostrar la dirección en la página pública | ✅ |
| IV. Verificable por no técnicos | El [quickstart](quickstart.md) recorre CA-01 a CA-23 en la app; los códigos se ven en el log en desarrollo. US5 (pruebas automáticas) se verifica corriendo las pruebas, excepción aceptada en la spec como en la 002 | ✅ (excepción documentada) |
| V. Datos con respeto, sin secretos | Constitución 1.1.0: a los gestores se les piden solo datos con un propósito escrito. La spec (Assumptions, "Para qué sirve cada dato") declara el de nombre completo, teléfono, correo, documento, dirección y RNC; no se piden otros datos. Las credenciales de Twilio y el administrador solo van en variables de entorno. Los mensajes de reenvío y recuperación no revelan si un teléfono está registrado | ✅ |
| VI. Escritorio y móvil | Pantallas nuevas con el cuadro centrado o el layout actual. Lista de servicios apilada en celular (research §10). Se comprueban en 390 px y en escritorio | ✅ |

**Post-diseño**: sin violaciones; Complexity Tracking queda vacío.

## Project Structure

### Documentation (this feature)

```text
specs/003-account-signup-businesses/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── rest-api.md
├── checklists/
│   └── requirements.md
└── tasks.md             # /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/resources/
├── application.properties                 # username-parameter=phone, capilo.admin.phone,
│                                          # capilo.phone-messages.mock (dev/test), capilo.twilio.*
└── db/migration/V3__account_phone_businesses.sql   # nuevo: TRUNCATE + cambios de esquema

backend/src/main/java/com/capilo/
├── auth/
│   ├── AppUser.java                       # + phone (@Username), documentType, documentNumber,
│   │                                      #   phoneVerified; email deja de ser @Username
│   ├── AdminBootstrap.java                # + CAPILO_ADMIN_PHONE
│   ├── UserLookup.java                    # busca por teléfono normalizado; exige phoneVerified
│   ├── RegistrationResource.java          # sin negocio; teléfono + documento
│   ├── VerificationCode.java              # renombrado desde EmailVerificationCode, + purpose, channel
│   ├── VerificationCodeService.java       # generaliza EmailVerificationService (por propósito)
│   ├── PhoneVerificationResource.java     # confirm / resend / status (reemplaza EmailVerificationResource)
│   ├── EmailVerificationResource.java     # ahora /me/email-verification (con sesión)
│   ├── PasswordResetResource.java         # por código al teléfono
│   ├── MeResource.java                    # + phone, emailVerified, documento
│   ├── PasswordResetToken.java            # se elimina
│   └── Credentials.java                   # + validadores de documento
├── common/
│   ├── DominicanPhone.java                # nuevo: normaliza y valida 809/829/849
│   └── PhoneMessenger.java                # nuevo: Twilio WhatsApp → SMS, o simulado
├── business/
│   ├── Business.java                      # + address, rnc; − pendingVerification
│   ├── BusinessCreationResource.java      # nuevo: POST /businesses, GET /businesses/default-services
│   └── DefaultServices.java               # nuevo: la lista de CA-09
├── catalog/ServiceResource.java           # precio opcional
├── publicsite/PublicResource.java         # sin filtro de negocio pendiente
└── admin/AdminResource.java               # phone en las vistas; filtra por phoneVerified

backend/src/test/java/com/capilo/
├── TestData.java                          # usuarios con teléfono y documento
├── auth/                                  # pruebas de registro, teléfono, correo y recuperación
│                                          # (reemplazan las de la spec 002)
├── business/BusinessCreationTest.java     # nuevo: CA-09..CA-13, transacción única
└── common/DominicanPhoneTest.java         # nuevo: formatos

frontend/src/app/
├── app.routes.ts                          # + /confirmar-telefono, /negocios, /negocios/nuevo,
│                                          #   /perfil; − /confirmar-correo, /nueva-contrasena
├── app.ts                                 # barra: "Mis negocios", "Mi perfil"
├── core/models.ts                         # Me ampliado; price opcional
├── auth/
│   ├── register.page.ts                   # campos nuevos
│   ├── verify-phone.page.ts               # nuevo (reemplaza verify-email.page.ts)
│   ├── login.page.ts                      # teléfono; destino según negocios
│   ├── forgot-password.page.ts            # dos pasos con código
│   └── new-password.page.ts               # se elimina
├── business/
│   ├── add-business.page.ts               # nuevo
│   └── my-businesses.page.ts              # nuevo
├── account/profile.page.ts                # nuevo
├── manager/services.page.ts               # precio opcional, "Precio a consultar"
└── public/business.page.ts                # "Precio a consultar"
```

**Structure Decision**: Se mantiene la aplicación web actual: backend Quarkus en `backend/` y
Angular en `frontend/`, servidos juntos por Quinoa. Los paquetes nuevos siguen la organización
por dominio existente (`auth`, `business`, `catalog`, `common`). El frontend agrega las carpetas
`business/` y `account/` para las pantallas nuevas.

## Complexity Tracking

Sin violaciones de la constitución; nada que justificar.
