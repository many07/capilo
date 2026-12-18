# Quickstart: validar la spec 007

Recorridos para comprobar la spec usando la app (Principio IV). Endpoints y pantallas:
[contracts/rest-api.md](contracts/rest-api.md).

## Preparación

1. Arrancar la app como en la [spec 004](../004-friendly-signup-username/quickstart.md). La
   migración V6 solo agrega una columna: las facturas existentes se conservan, sin teléfono.
2. Ingresar con `ana.perez` y abrir la gestión de "Salón Ana", que tiene servicios con precio
   (por ejemplo "Corte" y "Tinte").

## 1. Teléfono en la factura (CA-01 a CA-04)

1. Facturación → **Nueva factura**. **Esperado**: junto a "Nombre del cliente" hay un campo
   opcional "Teléfono del cliente" (CA-01).
2. Agregar "Corte", escribir `abc123` en el teléfono y pulsar "Generar factura". **Esperado**: "Ingresa
   un número de teléfono válido (de 7 a 15 dígitos)."; no se descarga nada (CA-03).
3. Cliente "María Pérez", teléfono `809-555-1234`, servicios "Corte" y "Tinte" → "Generar
   factura". **Esperado**: se genera y se descarga como siempre. El PDF no muestra el teléfono
   (CA-02, RF-03).
4. Otra factura: cliente "María", teléfono `8095551234`, servicio "Corte". **Esperado**: se genera.
5. Otra: cliente "Mario Gómez", teléfono `8295550000`, servicio "Corte". **Esperado**: se genera.
6. Otra sin teléfono: cliente "María Pérez", servicio "Tinte". **Esperado**: se genera (CA-04).

## 2. Buscar por teléfono (CA-05 a CA-10)

1. Facturación → **Historial de clientes**. **Esperado**: el menú lateral muestra "Historial de
   clientes" después de "Nueva factura"; hay campos de teléfono y nombre y el botón "Buscar".
2. Pulsar "Buscar" con los dos campos vacíos. **Esperado**: "Escribe el teléfono o el nombre del
   cliente." (CA-13).
3. Teléfono `809 555 1234` → "Buscar". **Esperado** (CA-05, CA-06):
   - tres filas: las dos de la factura del paso 1.3 y la del paso 1.4, la más reciente primero;
   - cada fila con fecha, N.º, servicio, precio, cliente y teléfono;
   - arriba, "3 servicios en 2 facturas" y la suma de los tres precios;
   - no aparecen las de Mario ni la factura sin teléfono.
4. Pulsar el N.º de una fila. **Esperado**: se descarga esa factura (CA-07).
5. Teléfono `8090000000` → "Buscar". **Esperado**: "No hay servicios facturados para esta búsqueda."
   (CA-08).
6. Teléfono `12` → "Buscar". **Esperado**: "Ingresa un número de teléfono válido (de 7 a 15
   dígitos)." (CA-09).
7. En "Salón Prueba 390" (otro negocio de la misma cuenta), generar una factura con teléfono
   `8095551234` y buscarlo en el historial de "Salón Ana". **Esperado**: no aparece (CA-10).

## 3. Filtrar por nombre (CA-11 a CA-14)

1. Borrar el teléfono; nombre `MARIA` → "Buscar". **Esperado**: los servicios de "María Pérez"
   (con y sin teléfono) y de "María"; no los de "Mario Gómez" (CA-11).
2. Nombre `pérez`. **Esperado**: solo los de "María Pérez", incluida la factura sin teléfono.
3. Nombre `mar`. **Esperado**: aparecen también los de "Mario Gómez".
4. Teléfono `8095551234` y nombre `pérez`. **Esperado**: solo las líneas de la factura del paso 1.3
   (CA-12).
5. Repetir el paso 2.3 en el celular (390 px). **Esperado**: tarjetas legibles en lugar de tabla y
   el menú se abre con "☰ Menú" (Principio VI).
6. Ingresar con otra cuenta o con `admin` y abrir `/gestion/{id de Salón Ana}/historial`.
   **Esperado**: no ve nada del historial (CA-14).

## 4. Pruebas automáticas

```bash
cd backend && ./mvnw test
```

**Esperado**: todo en verde, incluidas:
- `billing/InvoiceTest`: teléfono normalizado, inválido y vacío;
- `billing/ClientHistoryTest`: CA-05 a CA-14 por API, incluidos tildes, mayúsculas, AND, otro
  negocio y acceso.
