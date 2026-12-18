# Contrato REST: Historial de servicios del cliente

Base: `/api` (mismo origen, sesión por cookie). Los endpoints exigen un gestor con acceso al
negocio (`BusinessAccessGuard.requireAccess`):
- sin sesión → **401**;
- otra cuenta o el administrador → **403** (CA-14).

Errores con el formato existente `ApiError {message, field?}`.

## POST `/businesses/{businessId}/invoices` — cambia

Igual que en la [spec 006](../../006-simple-invoicing/contracts/rest-api.md), con un campo más en
la solicitud:

```json
{
  "clientName": "María Gómez",
  "clientPhone": "809-555-1234",
  "lines": [ { "serviceId": 3, "price": 500 } ]
}
```

- `clientPhone`: opcional. Ausente, vacío o solo espacios → `null`. Si viene, se normaliza con
  `PhoneNumbers.normalize` y se guarda sin separadores ("8095551234").

La respuesta **201** agrega `"clientPhone": "8095551234"` (o `null`).

Error nuevo; como los demás, no guarda nada ni gasta número:

| Código | `field` | Mensaje (es) | Caso |
|---|---|---|---|
| 400 | `clientPhone` | "Ingresa un número de teléfono válido (de 7 a 15 dígitos)." | teléfono inválido (CA-03) |

El PDF no cambia: no muestra el teléfono (RF-03).

## GET `/businesses/{businessId}/client-history?phone={phone}&name={name}` — nuevo

Servicios facturados en el negocio que coinciden con la búsqueda (RF-05 a RF-12).

**Parámetros** (al menos uno; los vacíos o solo con espacios cuentan como ausentes):
- `phone`: se normaliza como al generar la factura y se compara exacto con `Invoice.clientPhone`.
- `name`: se compara de forma parcial con `Invoice.clientName`, sin importar mayúsculas ni tildes
  (research §3).
- Con los dos: AND (CA-12).

**200**

```json
{
  "lineCount": 3,
  "invoiceCount": 2,
  "total": 2300.00,
  "items": [
    { "invoiceId": 15, "invoiceNumber": 4, "issuedAt": "2026-12-15T10:20:00",
      "clientName": "María Pérez", "clientPhone": "8095551234",
      "serviceName": "Tinte", "price": 1300.00 },
    { "invoiceId": 15, "invoiceNumber": 4, "issuedAt": "2026-12-15T10:20:00",
      "clientName": "María Pérez", "clientPhone": "8095551234",
      "serviceName": "Corte", "price": 500.00 },
    { "invoiceId": 9, "invoiceNumber": 1, "issuedAt": "2026-12-12T09:40:00",
      "clientName": "María", "clientPhone": "8095551234",
      "serviceName": "Corte", "price": 500.00 }
  ]
}
```

- Orden: factura más reciente primero (`issuedAt` y `number` descendentes); dentro de una factura,
  sus líneas en orden (`position` ascendente).
- Sin coincidencias: `lineCount` 0, `invoiceCount` 0, `total` 0 e `items` vacío (CA-08).
- Solo facturas de `businessId` (CA-10).

**Errores**

| Código | `field` | Mensaje (es) | Caso |
|---|---|---|---|
| 400 | — | "Escribe el teléfono o el nombre del cliente." | sin `phone` ni `name` (CA-13) |
| 400 | `phone` | "Ingresa un número de teléfono válido (de 7 a 15 dígitos)." | teléfono inválido (CA-09) |

## Rutas del frontend

| Ruta | Pantalla | Notas |
|---|---|---|
| `/gestion/:businessId/facturas/nueva` | Nueva factura (cambia) | Campo opcional "Teléfono del cliente" (`type="tel"`) junto al nombre |
| `/gestion/:businessId/historial` | Historial de clientes (nueva) | Grupo Facturación del menú lateral, después de "Nueva factura". Campos teléfono y nombre, botón "Buscar". Resumen "{n} servicios en {m} facturas · Total RD$ …". Tabla en escritorio y tarjetas en celular con fecha, N.º (descarga el PDF), servicio, precio, cliente y teléfono. Sin resultados: "No hay servicios facturados para esta búsqueda." |

La ruta nueva es hija de `gestion/:businessId`, así que pasa por `managerGuard`.
