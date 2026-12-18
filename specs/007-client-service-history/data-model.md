# Data Model: Historial de servicios del cliente

Migración nueva: `backend/src/main/resources/db/migration/V6__invoice_client_phone.sql`. Agrega una
columna que acepta nulos y un índice; no modifica ni borra datos existentes.

## Invoice (`invoice`) — cambia

Se agrega un campo. Los demás siguen como en la
[spec 006](../006-simple-invoicing/data-model.md).

| Campo (`Invoice.*`) | Columna | Tipo | Reglas |
|---|---|---|---|
| `clientPhone` | `client_phone` | `VARCHAR(16) NULL` | Opcional. Vacío o solo espacios → `NULL`. Si viene, `PhoneNumbers.normalize`: "+" opcional y 7 a 15 dígitos, sin separadores. Se fija al generar y no cambia (RF-03). Mismo formato y largo que `booking.client_phone` |
| `clientName` | `client_name` | `VARCHAR(120) NULL` | Sin cambios (spec 006). Ahora también se usa para buscar (RF-07) |

Índice nuevo: `invoice_business_phone_idx ON invoice (business_id, client_phone)`, para la
búsqueda por teléfono (RF-06).

Las facturas existentes quedan con `client_phone = NULL`.

## InvoiceLine (`invoice_line`) — sin cambios

Cada línea es una fila del historial: `serviceName`, `price` y `position`, más los datos de su
factura (`number`, `issuedAt`, `clientName`, `clientPhone`).

## Historial (no se guarda)

Es el resultado de la consulta `GET client-history` ([contrato](contracts/rest-api.md)):

| Campo | Origen |
|---|---|
| `lineCount` | Número de filas |
| `invoiceCount` | Número de facturas distintas entre las filas |
| `total` | Suma de `InvoiceLine.price` de las filas |
| `items[]` | `invoiceId`, `invoiceNumber`, `issuedAt`, `clientName`, `clientPhone`, `serviceName`, `price` |

Filtros:
- **Teléfono**: `Invoice.clientPhone` igual al teléfono buscado, ya normalizado.
- **Nombre**: `Invoice.clientName` contiene el texto buscado, sin importar mayúsculas ni tildes
  (research §3).

Los dos se combinan con AND y siempre se limitan al negocio.

## Transiciones de estado

Ninguna. El teléfono se fija al generar la factura, como el resto de sus datos.
