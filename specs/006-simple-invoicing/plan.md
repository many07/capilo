# Implementation Plan: Facturación simple

**Branch**: `006-simple-invoicing` | **Date**: 2026-12-12 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/006-simple-invoicing/spec.md`

## Summary

**Datos**: la migración `V5__invoices.sql` crea dos tablas:
- `invoice`: número consecutivo por negocio, fecha, cliente opcional, copia de los datos del negocio
  e importes;
- `invoice_line`: nombre del servicio y precio copiados.

No toca las tablas existentes ni borra datos (research §4).

**Backend**: nuevo paquete `billing` con tres endpoints bajo `/businesses/{id}/invoices`:
- listar;
- generar: el servidor valida, numera y calcula los importes (research §2, §3, §5);
- descargar el PDF: lo arma con OpenPDF a partir de lo guardado (research §1).

**Frontend**: la gestión del negocio cambia sus pestañas por un menú lateral a la izquierda con el selector de negocio y los grupos Gestión y Facturación. Facturación (`/gestion/:businessId/facturas`) contiene:
- la lista y su botón "Descargar";
- la pantalla "Nueva factura": agregar servicios, escribir o cambiar precios, ver subtotal, ITBIS y
  total al momento, y "Generar factura", que guarda y descarga (research §6).

## Technical Context

**Language/Version**: Java 21 (backend), TypeScript con Angular 21 (frontend). Sin cambios.

**Primary Dependencies**: Quarkus 3.40 LTS y Angular 21. **Nueva**: OpenPDF 3.0.7
(`com.github.librepdf:openpdf`, paquete `org.openpdf.text`, licencia LGPL/MPL). Es la última versión
para Java 21: la 4.0.0 exige Java 25. Sus dependencias son opcionales y no se agregan
(research §1).

**Storage**: PostgreSQL. La migración V5 crea `invoice` e `invoice_line`. No toca datos existentes.

**Testing**: `@QuarkusTest` y REST Assured, como en las specs anteriores. El texto del PDF se lee
en las pruebas con `PdfTextExtractor`, de la misma librería.

**Target Platform**: Servidor JVM; navegadores de escritorio y celular. El PDF se abre con el visor
de cada dispositivo.

**Project Type**: Aplicación web (backend y frontend en el mismo origen, vía Quinoa).

**Performance Goals**: cada PDF ocupa pocas decenas de KB y se genera en milisegundos. La
numeración bloquea solo al negocio que factura, durante su propia transacción.

**Constraints**:
- Importes en `NUMERIC` y `BigDecimal`. El frontend calcula su vista previa en centavos enteros
  con la misma fórmula (research §3).
- Precios de 0 a 99,999,999.99 con hasta 2 decimales, la misma regla de Servicios
  (`ServiceResource.checkPrice`).
- Fechas en `America/Santo_Domingo` (`PlatformClock`).
- Textos en español. El PDF usa Helvetica, que incluye tildes, ñ y "N.º".

**Scale/Scope**:
- 1 migración y 1 paquete de backend con 4 clases.
- 1 prueba nueva.
- Frontend: el shell de la gestión pasa a menú lateral; 2 pantallas y 1 servicio de API nuevos.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Cómo se cumple | Estado |
|-----------|----------------|--------|
| I. Simplicidad | Dos tablas y tres endpoints. Para numerar se reutiliza el bloqueo del negocio (`AvailabilityService.lockBusiness`); no hay tabla de secuencias. El PDF se arma con una sola librería, sin plantillas ni navegador. Las facturas no se editan, así que no hay estados | ✅ |
| II. Inglés en código, español al usuario | `Invoice`, `InvoiceLine`, `InvoiceResource`, `InvoicePdf`; pantallas, mensajes y PDF en español | ✅ |
| III. Cero alcance fantasma | Solo armar, generar, listar y descargar. No se envía, edita, anula ni borra; no hay NCF, descuentos ni reportes | ✅ |
| IV. Verificable por no técnicos | El [quickstart](quickstart.md) recorre CA-01 a CA-15 en la app y en el PDF descargado | ✅ |
| V. Datos con respeto, sin secretos | Único dato personal nuevo: el nombre del cliente, opcional, con su propósito escrito en la spec. La librería no necesita claves | ✅ |
| VI. Escritorio y móvil | Las líneas de la factura se apilan en 390 px. La descarga usa un enlace normal que funciona en celular. Se comprueba en 390 px y en escritorio | ✅ |

**Post-diseño**: sin violaciones; Complexity Tracking queda vacío.

## Project Structure

### Documentation (this feature)

```text
specs/006-simple-invoicing/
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
backend/pom.xml                                   # + com.github.librepdf:openpdf 3.0.7

backend/src/main/resources/db/migration/
└── V5__invoices.sql                              # nuevo: invoice, invoice_line

backend/src/main/java/com/capilo/billing/         # nuevo paquete
├── Invoice.java                                  # entidad + nextNumber, listado
├── InvoiceLine.java                              # entidad
├── InvoiceResource.java                          # listar, generar, descargar PDF
└── InvoicePdf.java                               # arma el PDF desde lo guardado

backend/src/test/java/com/capilo/billing/
└── InvoiceTest.java                              # CA-01 a CA-15 por API + texto del PDF

frontend/src/app/
├── app.routes.ts                                 # + gestion/:businessId/facturas(/nueva)
├── manager/manager-shell.component.ts            # pestañas → menú lateral (Gestión, Facturación)
└── billing/                                      # pantallas de facturación
    ├── invoice-api.service.ts                    # llamadas y descarga del PDF
    ├── invoices.page.ts                          # lista y "Descargar"
    └── new-invoice.page.ts                       # armar, totales, "Generar factura"
```

**Structure Decision**: Se mantiene la aplicación web actual y la organización por dominio. Se
agrega el paquete `billing`, como `catalog` o `schedule`. En el frontend, las pantallas de
facturación van en `billing/` y se muestran dentro del shell de la gestión del negocio, cuyo menú
lateral las agrupa bajo Facturación.

## Complexity Tracking

Sin violaciones que justificar.
