# Contrato REST: Facturación simple

Base: `/api` (mismo origen, sesión por cookie, como el resto de la API). Todos los endpoints exigen
un gestor con acceso al negocio (`BusinessAccessGuard.requireAccess`):
- sin sesión → **401**;
- otra cuenta o el administrador → **403** (CA-15).

Los errores usan el formato existente `ApiError {message, field?}`.

## GET `/businesses/{businessId}/invoices`

Lista las facturas del negocio, de la más reciente a la más antigua: `number` descendente (RF-12,
CA-12, CA-14).

**200**

```json
[
  { "id": 12, "number": 2, "issuedAt": "2026-12-12T10:15:00", "clientName": "María", "total": 1500.00 },
  { "id": 9,  "number": 1, "issuedAt": "2026-12-12T09:40:00", "clientName": null,    "total": 800.00 }
]
```

`issuedAt` es hora local de República Dominicana, sin zona, como las demás fechas de la API.

## POST `/businesses/{businessId}/invoices`

Genera y guarda una factura (RF-07, RF-08, RF-10).

**Solicitud**

```json
{
  "clientName": "María Gómez",
  "lines": [
    { "serviceId": 3, "price": 500 },
    { "serviceId": 7, "price": 1000.00 }
  ]
}
```

- `clientName`: opcional. Se recorta; vacío → `null`; hasta 120 caracteres.
- `lines`: de 1 a 100, en el orden en que se muestran. Un `serviceId` puede repetirse (CA-06).
- `price`: obligatorio en cada línea; de 0 a 99,999,999.99, hasta 2 decimales. No cambia el
  servicio (RF-04).

**201** (`Location: /api/businesses/{businessId}/invoices/{id}`)

```json
{ "id": 12, "number": 2, "issuedAt": "2026-12-12T10:15:00", "clientName": "María Gómez",
  "subtotal": 1271.19, "itbis": 228.81, "total": 1500.00 }
```

Los tres importes los calcula el servidor (research §3).

**Errores** (no se guarda nada ni se gasta número):

| Código | `field` | Mensaje (es) | Caso |
|---|---|---|---|
| 400 | `lines` | "Agrega al menos un servicio." | `lines` vacío o ausente (CA-10) |
| 400 | `lines` | "Una factura puede tener hasta 100 servicios." | más de 100 líneas |
| 400 | `lines[i].price` | "Escribe el precio de este servicio." | precio ausente (CA-03, CA-10) |
| 400 | `lines[i].price` | "El precio debe ser cero o mayor, con máximo dos decimales." | negativo, > máximo o más de 2 decimales (CA-07) |
| 400 | `clientName` | "El nombre del cliente puede tener hasta 120 caracteres." | más de 120 caracteres |
| 409 | `lines` | "Uno de los servicios ya no está disponible. Vuelve a cargar la página." | servicio inexistente, inactivo o de otro negocio (research §5) |

## GET `/businesses/{businessId}/invoices/{invoiceId}/pdf`

Devuelve el PDF de una factura guardada. Se arma solo con lo guardado, así que siempre tiene el
mismo contenido (RF-09, CA-09, CA-13).

**200**:
- `Content-Type: application/pdf`
- `Content-Disposition: attachment; filename="factura-{slug}-{number}.pdf"`

**404** si la factura no existe o es de otro negocio, mensaje "La factura no existe.". Nunca se
muestra la factura de otro negocio (CA-14).

## Rutas del frontend

| Ruta | Pantalla | Notas |
|---|---|---|
| `/gestion/:businessId/facturas` | Facturas | Grupo Facturación del menú lateral. Botón "Nueva factura"; tabla N.º, fecha, cliente, total, "Descargar". Vacía: "Aún no has generado facturas." |
| `/gestion/:businessId/facturas/nueva` | Nueva factura | Cliente (opcional), selector de servicios activos y botón "Agregar". Líneas con precio editable y "Quitar". Subtotal sin ITBIS, ITBIS (18 %) y total. "Generar factura" y "Cancelar". Sin servicios activos: aviso con enlace a Servicios |

Ambas rutas son hijas de `gestion/:businessId`, así que pasan por `managerGuard`. El shell de la
gestión tiene un menú lateral a la izquierda en lugar de pestañas: selector de negocio (si hay más
de uno), grupo **Gestión** (Agenda, Reserva manual, Servicios, Horarios, Bloqueos, Cupo) y grupo
**Facturación** (Facturas, Nueva factura). En menos de 768 px el menú se oculta y se abre con
"☰ Menú", encima de la página.
