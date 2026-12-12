# Implementation Plan: Horario por defecto al agregar un negocio

**Branch**: `005-default-opening-hours` | **Date**: 2026-12-12 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/005-default-opening-hours/spec.md`

## Summary

**Horario**: `POST /businesses` crea, en la misma transacción que el negocio, sus servicios y el
acceso del creador, siete filas de `opening_hours` (lunes a domingo, 9:00 a 18:00). Son filas
normales, iguales a las que crea la pantalla Horarios (research §1).

**Aviso**:
- "Agrega tu negocio" cambia su nota para mencionar el horario.
- Tras guardar, un servicio de frontend guarda en memoria el id del negocio recién creado. La
  agenda lo lee una vez, muestra el recordatorio con enlace a Horarios y lo borra (research §2).

No hay migración, ni endpoints nuevos, ni cambios de datos.

## Technical Context

**Language/Version**: Java 21 (backend), TypeScript con Angular 21 (frontend). Sin cambios.

**Primary Dependencies**: Quarkus 3.40 LTS y Angular 21. Ninguna nueva.

**Storage**: PostgreSQL. Sin cambios de esquema: se usa la tabla `opening_hours` de la spec 001.

**Testing**: `@QuarkusTest` y REST Assured, como en las specs anteriores.

**Target Platform**: Servidor JVM; navegadores de escritorio y celular.

**Project Type**: Aplicación web (backend y frontend en el mismo origen, vía Quinoa).

**Performance Goals**: siete inserciones más al crear un negocio; sin impacto apreciable.

**Constraints**:
- Horas en `America/Santo_Domingo`, como todo el horario (spec 001).
- El recordatorio vive solo en memoria: no se guarda en el navegador ni en la base (Principio I,
  y así cumple CA-08 al recargar).
- Textos en español.

**Scale/Scope**: 1 clase de backend nueva (`DefaultOpeningHours`), 1 recurso que cambia, 1 servicio
de frontend nuevo y 2 pantallas que cambian.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Cómo se cumple | Estado |
|-----------|----------------|--------|
| I. Simplicidad | El horario por defecto son filas normales de `opening_hours`; sin columnas, banderas ni tablas nuevas. El aviso único usa un servicio en memoria, como `PendingCredentialsService` | ✅ |
| II. Inglés en código, español al usuario | `DefaultOpeningHours`, `NewBusinessNoticeService`; textos en español | ✅ |
| III. Cero alcance fantasma | Solo lo de la spec: sin elegir otro horario al crear, sin copiar horarios entre negocios, sin aviso repetido | ✅ |
| IV. Verificable por no técnicos | El [quickstart](quickstart.md) recorre CA-01 a CA-08 en la app | ✅ |
| V. Datos con respeto, sin secretos | No se pide ningún dato nuevo ni hay secretos | ✅ |
| VI. Escritorio y móvil | El recordatorio usa el componente de mensajes existente; se comprueba en 390 px y en escritorio | ✅ |

**Post-diseño**: sin violaciones; Complexity Tracking queda vacío.

## Project Structure

### Documentation (this feature)

```text
specs/005-default-opening-hours/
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
backend/src/main/java/com/capilo/business/
├── DefaultOpeningHours.java          # nuevo: 7 días, 9:00 a 18:00
└── BusinessCreationResource.java     # inserta el horario por defecto

backend/src/test/java/com/capilo/business/
└── BusinessCreationTest.java         # horario por defecto + horas en la página pública

frontend/src/app/
├── business/new-business-notice.service.ts   # nuevo: id del negocio recién creado, en memoria
├── business/add-business.page.ts             # nota con el horario; marca el aviso
└── manager/agenda.page.ts                    # muestra el recordatorio una vez
```

**Structure Decision**: Se mantiene la aplicación web actual y la organización por dominio. No
hay carpetas nuevas.

## Complexity Tracking

Sin violaciones que justificar.
