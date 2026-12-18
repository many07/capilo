# Implementation Plan: Historial de servicios del cliente

**Branch**: `007-client-service-history` | **Date**: 2026-12-15 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/007-client-service-history/spec.md`

## Summary

**Datos**: la migración `V6__invoice_client_phone.sql` agrega a `invoice` la columna opcional
`client_phone` y un índice por negocio y teléfono. Las facturas existentes quedan sin teléfono
(research §1).

**Backend**, en el paquete `billing`:
- `POST /businesses/{id}/invoices` acepta `clientPhone` opcional. Lo valida y normaliza con
  `PhoneNumbers.normalize`, la misma regla de las reservas (research §2).
- Nuevo `GET /businesses/{id}/client-history?phone=&name=`: devuelve las líneas de las facturas
  que coinciden, con los conteos y la suma calculados en el servidor (research §3, §4).

**Frontend**:
- "Nueva factura" agrega el campo "Teléfono del cliente".
- Nueva pantalla **Historial de clientes** (`/gestion/:businessId/historial`) en el grupo
  Facturación del menú lateral. Tiene los campos teléfono y nombre, el botón "Buscar", un resumen y
  las filas; el número de factura descarga el PDF con el `download` que ya existe (research §5).

## Technical Context

**Language/Version**: Java 21 (backend), TypeScript con Angular 21 (frontend). Sin cambios.

**Primary Dependencies**: Quarkus 3.40 LTS, Angular 21, OpenPDF 3.0.7. **Ninguna nueva.**

**Storage**: PostgreSQL. La migración V6 agrega una columna que acepta nulos y un índice; no cambia
datos existentes. No se usa la extensión `unaccent`: los nombres se comparan sin tildes con la
función `translate`, que viene con PostgreSQL (research §3).

**Testing**: `@QuarkusTest` y REST Assured. Prueba nueva `ClientHistoryTest`; `InvoiceTest` se
amplía con el teléfono.

**Target Platform**: Servidor JVM; navegadores de escritorio y celular.

**Project Type**: Aplicación web (backend y frontend en el mismo origen, vía Quinoa).

**Performance Goals**: con el volumen de esta etapa (decenas o cientos de facturas por negocio),
la consulta responde en milisegundos. La búsqueda por teléfono usa el índice; la búsqueda por nombre
recorre las facturas del negocio, que el índice por `business_id` ya acota.

**Constraints**:
- Teléfono: misma regla y mismo mensaje que en las reservas (7 a 15 dígitos y "+" opcional;
  separadores fuera). Se guarda en `VARCHAR(16)`, como `booking.client_phone`.
- Nombre: coincidencia parcial sin importar mayúsculas ni tildes (á é í ó ú ü). La ñ sigue
  distinguiéndose de la n (research §3).
- Importes en `BigDecimal`; la suma la hace el servidor.
- Sin paginación: se devuelven todas las filas (suposición de la spec).

**Scale/Scope**:
- 1 migración.
- Backend: 1 recurso nuevo y cambios pequeños en `Invoice` e `InvoiceResource`.
- 1 prueba nueva y 1 ampliada.
- Frontend: 1 pantalla nueva, 1 campo nuevo, 1 enlace en el menú y 1 ruta.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Cómo se cumple | Estado |
|-----------|----------------|--------|
| I. Simplicidad | Una columna y un endpoint de consulta. El historial no se guarda: se consulta sobre las facturas. No hay tabla de clientes. La búsqueda sin tildes usa una función de PostgreSQL que ya existe, sin extensiones ni columnas extra | ✅ |
| II. Inglés en código, español al usuario | `clientPhone`, `ClientHistoryResource`, `client-history`; pantalla y mensajes en español | ✅ |
| III. Cero alcance fantasma | Solo el teléfono en la factura y la búsqueda por teléfono o nombre. No hay fichas de clientes, filtros por fecha o servicio, exportación ni reservas | ✅ |
| IV. Verificable por no técnicos | El [quickstart](quickstart.md) recorre CA-01 a CA-14 en la app | ✅ |
| V. Datos con respeto, sin secretos | Único dato nuevo: el teléfono del cliente, opcional, con su propósito escrito en la spec. No se imprime en el PDF | ✅ |
| VI. Escritorio y móvil | Tabla en escritorio y tarjetas en 390 px, como Facturas. Se comprueba en los dos tamaños | ✅ |

**Post-diseño**: sin violaciones; Complexity Tracking queda vacío.

## Project Structure

### Documentation (this feature)

```text
specs/007-client-service-history/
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
backend/src/main/resources/db/migration/
└── V6__invoice_client_phone.sql                  # nuevo: invoice.client_phone + índice

backend/src/main/java/com/capilo/billing/
├── Invoice.java                                  # + clientPhone
├── InvoiceResource.java                          # POST acepta y valida clientPhone
└── ClientHistoryResource.java                    # nuevo: GET client-history

backend/src/test/java/com/capilo/billing/
├── InvoiceTest.java                              # + CA-02 a CA-04 (teléfono)
└── ClientHistoryTest.java                        # nuevo: CA-05 a CA-14 por API

frontend/src/app/
├── app.routes.ts                                 # + gestion/:businessId/historial
├── manager/manager-shell.component.ts            # + "Historial de clientes" en Facturación
└── billing/
    ├── invoice-api.service.ts                    # + clientPhone, history()
    ├── new-invoice.page.ts                       # + campo "Teléfono del cliente"
    └── client-history.page.ts                    # nuevo: buscador y resultados
```

**Structure Decision**: Todo vive en el paquete `billing`, porque el historial sale solo de las
facturas. En el frontend, la pantalla nueva va en `billing/` y se muestra dentro del shell de la
gestión, como Facturas.

## Complexity Tracking

Sin violaciones que justificar.
