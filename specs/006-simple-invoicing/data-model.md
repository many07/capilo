# Data Model: Facturación simple

Migración nueva: `backend/src/main/resources/db/migration/V5__invoices.sql`. Solo crea tablas; no
modifica ni borra datos existentes.

## Invoice (`invoice`) — nueva

Factura generada de un negocio. Inmutable: no hay actualización ni borrado (RF-08).

| Campo (`Invoice.*`) | Columna | Tipo | Reglas |
|---|---|---|---|
| `id` | `id` | `BIGSERIAL` PK | |
| `business` | `business_id` | `BIGINT NOT NULL` FK → `business(id)` | Negocio que factura |
| `number` | `number` | `INTEGER NOT NULL` | ≥ 1; consecutivo por negocio (research §2); `UNIQUE (business_id, number)` |
| `issuedAt` | `issued_at` | `TIMESTAMP NOT NULL` | Hora local de `America/Santo_Domingo` al generar |
| `clientName` | `client_name` | `VARCHAR(120) NULL` | Opcional; recortado; vacío → `NULL`; máx. 120 caracteres (RF-05) |
| `businessName` | `business_name` | `VARCHAR(120) NOT NULL` | Copia de `business.name` |
| `businessAddress` | `business_address` | `VARCHAR(200) NOT NULL` | Copia de `business.address` |
| `businessRnc` | `business_rnc` | `VARCHAR(11) NULL` | Copia de `business.rnc` |
| `subtotal` | `subtotal` | `NUMERIC(12,2) NOT NULL` | `total ÷ 1.18`, `HALF_UP` a 2 decimales (research §3) |
| `itbis` | `itbis` | `NUMERIC(12,2) NOT NULL` | `total − subtotal` |
| `total` | `total` | `NUMERIC(12,2) NOT NULL` | Suma de `InvoiceLine.price`; `CHECK (subtotal + itbis = total)` y `CHECK (total >= 0)` |

Los largos son los mismos que en `business` (`name` 120, `address` 200 y `rnc` 11, de V1 y V3) y en
`service.name` (120).

Índice: la restricción `UNIQUE (business_id, number)` sirve también para listar por negocio en
orden descendente.

## InvoiceLine (`invoice_line`) — nueva

| Campo (`InvoiceLine.*`) | Columna | Tipo | Reglas |
|---|---|---|---|
| `id` | `id` | `BIGSERIAL` PK | |
| `invoice` | `invoice_id` | `BIGINT NOT NULL` FK → `invoice(id)` | |
| `position` | `position` | `INTEGER NOT NULL` | 1..100, orden en que se agregó; `UNIQUE (invoice_id, position)` |
| `serviceName` | `service_name` | `VARCHAR(120) NOT NULL` | Copia del nombre del servicio activo elegido (research §5); mismo largo que `service.name` |
| `price` | `price` | `NUMERIC(10,2) NOT NULL` | Obligatorio; `CHECK (price >= 0)`; ≤ 99,999,999.99; hasta 2 decimales (`ServiceResource.checkPrice`) |

Una factura tiene de 1 a 100 líneas (RF-10; el límite superior lo valida el endpoint). Un mismo
servicio puede aparecer en varias líneas (CA-06).

## Entidades existentes (sin cambios)

- **Business** (`business`): de aquí salen las copias de nombre, dirección y RNC. Su fila se
  bloquea para numerar (`AvailabilityService.lockBusiness`).
- **ServiceOffering** (`service`): solo se lee para validar que el servicio esté activo y copiar su
  nombre. Su precio no cambia (RF-04, CA-04).
- **BusinessAccess**: decide quién puede ver y generar facturas (`BusinessAccessGuard`, CA-15).

## Transiciones de estado

Ninguna. Una factura nace al generarla y no cambia después.
