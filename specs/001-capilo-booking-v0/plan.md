# Implementation Plan: Capilo V0 — Reservas para salones de belleza

**Branch**: `001-capilo-booking-v0` | **Date**: 2026-12-06 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/001-capilo-booking-v0/spec.md`

## Summary

Aplicación web para que los salones de belleza reciban y gestionen reservas. El cliente final
pide una cita sin cuenta desde la página pública del negocio; el gestor configura servicios,
horarios, bloqueos y cupo, aprueba o rechaza solicitudes y crea reservas manuales; el
administrador controla accesos y bloquea cuentas.

Enfoque técnico (decidido por el usuario: Quarkus + Angular + PostgreSQL): un único backend
Quarkus que expone una API REST JSON y sirve el frontend Angular compilado desde el mismo origen
(sin CORS, un solo despliegue). La disponibilidad y el cupo se calculan en el backend; la
confirmación con cupo se serializa bloqueando la fila del negocio en PostgreSQL. Detalle de
decisiones en [research.md](research.md).

## Technical Context

**Language/Version**: Java 21 (LTS) para el backend; TypeScript (la versión que trae Angular) para
el frontend

**Primary Dependencies**:
- Backend: Quarkus 3 (LTS más reciente) con `quarkus-rest` + `quarkus-rest-jackson`,
  `quarkus-hibernate-orm-panache`, `quarkus-jdbc-postgresql`, `quarkus-flyway`,
  `quarkus-hibernate-validator`, `quarkus-security-jpa` (contraseñas con bcrypt),
  `quarkus-mailer`, `quarkus-quinoa` (compila y sirve Angular)
- Frontend: Angular (versión estable más reciente) con componentes standalone, Router,
  HttpClient y Reactive Forms. Sin librería de componentes: CSS propio, mobile-first

**Storage**: PostgreSQL 16 o superior; esquema versionado con Flyway

**Testing**: JUnit 5 + `@QuarkusTest` + REST Assured con Dev Services (PostgreSQL efímero, requiere
Docker); pruebas unitarias del frontend con el runner por defecto del Angular CLI; validación
funcional manual con [quickstart.md](quickstart.md) (Principio IV)

**Target Platform**: Servidor Linux con JVM 21 y PostgreSQL; navegadores modernos de escritorio y
móvil

**Project Type**: Aplicación web (backend + frontend)

**Performance Goals**: Páginas públicas y agenda cargan en menos de 2 s en un celular con 4G;
la lista de horarios disponibles responde en menos de 1 s

**Constraints**: Zona horaria fija `America/Santo_Domingo` (UTC−4, sin horario de verano); toda
la UI en español; código en inglés; sin secretos en el repositorio (todo por
variables de entorno); usable a 360 px de ancho sin scroll horizontal

**Scale/Scope**: V0: decenas de negocios, unos pocos gestores por negocio, miles de reservas al
año. ~15 pantallas, ~30 endpoints

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Cómo lo cumple el plan | Estado |
|-----------|------------------------|--------|
| I. Simplicidad ante todo | Un solo backend que también sirve el frontend; sin microservicios, colas, caché ni librería de UI. Patrón Panache (entidad activa) en vez de capas de repositorios. Concurrencia del cupo con un bloqueo de fila, no con colas ni reintentos | ✅ |
| II. Idioma y mercado | Clases, tablas, endpoints y variables en inglés; textos de pantalla y mensajes de error de la API en español | ✅ |
| III. Cero alcance fantasma | Cada endpoint del [contrato](contracts/rest-api.md) cita el RF que lo exige; no hay endpoints sin RF | ✅ |
| IV. Verificable por no técnicos | [quickstart.md](quickstart.md) recorre los CA usando solo la app | ✅ |
| V. Datos con respeto | Del cliente final solo se guardan nombre y teléfono. Contraseñas con bcrypt, tokens de restablecimiento guardados como hash. Credenciales de BD, SMTP y admin inicial por variables de entorno | ✅ |
| VI. Escritorio y móvil | CSS mobile-first con un punto de quiebre para escritorio; cada pantalla se revisa a 360 px y en escritorio | ✅ |

**Re-check post-diseño (Phase 1)**: ✅ Sin violaciones. Las dos piezas adicionales (Flyway y
Quinoa) simplifican en vez de complicar; ver Complexity Tracking.

## Project Structure

### Documentation (this feature)

```text
specs/001-capilo-booking-v0/
├── plan.md              # Este archivo
├── research.md          # Phase 0
├── data-model.md        # Phase 1
├── quickstart.md        # Phase 1
├── contracts/
│   └── rest-api.md      # Phase 1
└── tasks.md             # Phase 2 (/speckit-tasks, aún no creado)
```

### Source Code (repository root)

```text
backend/                                  # Proyecto Quarkus (Maven)
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/capilo/
    │   │   ├── auth/          # registro, login, /me, restablecer contraseña, rechazo de cuentas bloqueadas
    │   │   ├── admin/         # accesos y bloqueo de gestores (HU9)
    │   │   ├── business/      # negocio, cupo, control de acceso por negocio
    │   │   ├── catalog/       # servicios (HU7)
    │   │   ├── schedule/      # horarios de atención, bloqueos, cálculo de disponibilidad (HU2, HU3)
    │   │   ├── booking/       # solicitudes, reservas manuales, aprobación, agenda (HU1, HU4-HU6, HU8)
    │   │   ├── publicsite/    # endpoints públicos sin sesión (HU4, RF-34)
    │   │   └── common/        # errores en español, utilidades de fecha y hora
    │   └── resources/
    │       ├── application.properties
    │       └── db/migration/  # migraciones Flyway
    └── test/java/com/capilo/  # @QuarkusTest por historia

frontend/                                 # Proyecto Angular (servido por Quinoa)
└── src/app/
    ├── core/            # servicios HTTP, guards de sesión y rol, interceptor de errores
    ├── public/          # página del negocio, solicitud, estado de solicitud
    ├── auth/            # login, registro, olvidé mi contraseña, nueva contraseña
    ├── manager/         # agenda, solicitudes, reserva manual, servicios, horarios, bloqueos, cupo
    ├── admin/           # negocios y gestores, accesos, bloqueo de cuentas
    └── shared/          # componentes pequeños reutilizables (mensajes, selector de fecha y hora)
```

**Structure Decision**: Aplicación web con dos carpetas, `backend/` y `frontend/`. Quinoa compila
`frontend/` dentro del build de Quarkus y lo sirve desde el mismo origen; en desarrollo,
`quarkus dev` levanta también el servidor de Angular. Los paquetes del backend se organizan por
área funcional (no por capa técnica) para que cada historia quede en un solo lugar.

## Complexity Tracking

No hay violaciones de la constitución. Se registran dos dependencias para dejar constancia de por
qué son la opción más simple:

| Pieza | Por qué se necesita | Alternativa más simple descartada porque |
|-------|---------------------|------------------------------------------|
| Flyway | Crear y evolucionar el esquema de forma repetible en cualquier entorno | `database.generation=update` de Hibernate no crea restricciones CHECK ni índices únicos de forma fiable y puede perder datos al cambiar el modelo |
| Quinoa | Un solo despliegue y mismo origen: la cookie de sesión funciona sin CORS | Dos despliegues separados obligan a configurar CORS y cookies entre dominios |
| Servicio SMTP | RF-36 exige enviar el enlace de restablecimiento por correo | No hay alternativa sin correo; en desarrollo se usa el mailer simulado de Quarkus (no envía nada) |
