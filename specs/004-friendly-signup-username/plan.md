# Implementation Plan: Registro por pasos y nombre de usuario

**Branch**: `004-friendly-signup-username` | **Date**: 2026-12-11 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/004-friendly-signup-username/spec.md`

## Summary

**Registro por pasos**
- `/registro` pasa a ser una sola pantalla con tres pasos internos: correo y documento → usuario,
  nombre y contraseña → teléfono.
- Dos endpoints nuevos comprueban la disponibilidad al pulsar "Continuar": uno para correo y
  documento, otro para el usuario.
- La cuenta se crea solo en el paso 3, con `POST /auth/register` (que ahora incluye `username`),
  y vuelve a comprobar todo. Si un dato se ocupó entretanto, el `409` dice en qué campo
  (`field`), y la pantalla vuelve a ese paso (research §2).

**Usuario e ingreso**
- `AppUser` gana `username`: minúsculas, `^[a-z][a-z0-9._]{2,29}$`, único entre todas las cuentas, activas o pendientes (aclaración del 2026-12-11).
- Se ingresa con usuario **o** teléfono. Security JPA solo admite una columna como usuario, así
  que se reemplaza por un `IdentityProvider` propio de unas 60 líneas (research §1). Resuelve
  también que el teléfono escrito con guiones funcione desde la API.

**Negocios**
- `POST /businesses` deja de recibir `services`: siempre crea los 11 de `DefaultServices`.
- Se elimina `GET /businesses/default-services` y la lista editable de "Agrega tu negocio".

**Datos anteriores**: la migración V4 vacía los datos de desarrollo y agrega `username`
(research §5).

## Technical Context

**Language/Version**: Java 21 (backend), TypeScript con Angular 21 (frontend). Sin cambios.

**Primary Dependencies**: Quarkus 3.40 LTS. Cambia una: `quarkus-security-jpa` se reemplaza por
`quarkus-elytron-security-common`, que ya venía dentro de Security JPA y trae `BcryptUtil`
(research §1). No entra ninguna librería nueva al proyecto.

**Storage**: PostgreSQL. Migración nueva `V4__username.sql`.

**Testing**: `@QuarkusTest` y REST Assured, con el envío al teléfono simulado como en la 003.

**Target Platform**: Servidor JVM; navegadores de escritorio y celular.

**Project Type**: Aplicación web (backend y frontend en el mismo origen, vía Quinoa).

**Performance Goals**: cada comprobación de disponibilidad es una consulta indexada. SC-001
(menos de 3 minutos) y SC-003 (menos de 1 minuto) los marca la persona.

**Constraints**:
- Textos en español y código en inglés.
- Lo escrito en los pasos 1 y 2 vive solo en la memoria de la página (Principio V).
- Estilo `.auth-card` en los tres pasos, con "Paso N de 3".

**Scale/Scope**:
- 1 migración (1 columna y 1 índice).
- 2 endpoints nuevos, 4 que cambian y 1 que se elimina.
- 1 pantalla rehecha (registro), 2 simplificadas (ingreso y "Agrega tu negocio") y 3 que muestran
  el usuario (barra, perfil y administración).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Cómo se cumple | Estado |
|-----------|----------------|--------|
| I. Simplicidad | Los tres pasos son estados de una misma pantalla, sin rutas ni almacenamiento nuevos. El proveedor de identidad propio reemplaza a Security JPA en lugar de sumarle una segunda capa. "Agrega tu negocio" pierde la lista y su endpoint | ✅ |
| II. Inglés en código, español al usuario | `username`, `AccountIdentityProvider`, `AvailabilityResource`; textos en español | ✅ |
| III. Cero alcance fantasma | Solo lo de la spec: sin editar el usuario, sin sugerencias de usuarios libres y sin comprobar mientras se escribe | ✅ |
| IV. Verificable por no técnicos | El [quickstart](quickstart.md) recorre CA-01 a CA-21 en la app | ✅ |
| V. Datos con respeto, sin secretos | La spec declara para qué sirve el usuario (constitución 1.1.0). Los datos de los pasos 1 y 2 no se guardan hasta el paso 3. Sin secretos nuevos | ✅ |
| VI. Escritorio y móvil | El cuadro centrado de siempre, con pocos campos por paso; se comprueba en 390 px y en escritorio | ✅ |

**Post-diseño**: sin violaciones; Complexity Tracking queda vacío.

## Project Structure

### Documentation (this feature)

```text
specs/004-friendly-signup-username/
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
backend/pom.xml                            # quarkus-security-jpa → quarkus-elytron-security-common
backend/src/main/resources/
├── application.properties                 # username-parameter=login
└── db/migration/V4__username.sql          # nuevo: TRUNCATE + username

backend/src/main/java/com/capilo/
├── auth/
│   ├── AppUser.java                       # + username; sin anotaciones de Security JPA
│   ├── AccountIdentityProvider.java       # nuevo: ingreso por usuario o teléfono + sesión
│   ├── AvailabilityResource.java          # nuevo: comprobar correo/documento y usuario
│   ├── Credentials.java                   # + requireUsername
│   ├── RegistrationResource.java          # + username; 409 con field
│   ├── PhoneVerificationResource.java     # confirm con username; status por login
│   ├── AdminBootstrap.java                # username "admin"
│   └── MeResource.java                    # + username
├── common/ApiExceptions.java              # BusinessRule con field opcional
├── business/
│   ├── BusinessCreationResource.java      # sin services: siempre DefaultServices
│   └── DefaultServicesResource.java       # se elimina
└── admin/AdminResource.java               # + username

backend/src/test/java/com/capilo/
├── TestData.java                          # usuarios con username
├── auth/                                  # registro por pasos, disponibilidad, ingreso por usuario
└── business/BusinessCreationTest.java     # sin lista de servicios

frontend/src/app/
├── auth/register.page.ts                  # tres pasos
├── auth/login.page.ts                     # "Teléfono o usuario"
├── core/auth.service.ts                   # envía login
├── business/add-business.page.ts          # solo nombre, dirección y RNC
├── business/business-api.service.ts       # sin defaultServices
├── account/profile.page.ts                # + usuario
├── admin/                                 # + usuario
├── core/models.ts                         # Me.username
└── app.ts                                 # barra: usuario
```

**Structure Decision**: Se mantiene la aplicación web actual y la organización por dominio. No
hay carpetas nuevas.

## Complexity Tracking

Sin violaciones que justificar.
