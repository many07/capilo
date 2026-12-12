# Quickstart: validar la spec 006

Recorridos para comprobar la spec usando la app y el PDF descargado (Principio IV). Endpoints y
pantallas: [contracts/rest-api.md](contracts/rest-api.md).

## Preparación

1. Arrancar la app como en la [spec 004](../004-friendly-signup-username/quickstart.md). La
   migración V5 solo crea tablas: los datos existentes se conservan.
2. Ingresar con `ana.perez`.
3. En **Servicios** de "Salón Ana", dejar al menos:
   - "Corte" con precio RD$ 500;
   - "Tinte" sin precio ("Precio a consultar");
   - un servicio inactivo.

## 1. Armar la factura (CA-01 a CA-07)

1. Gestión de "Salón Ana". **Esperado**: no hay pestañas arriba; a la izquierda hay un menú con el
   selector de negocio y los grupos Gestión y Facturación (en celular se abre con "☰ Menú"). Pulsar
   **Facturas**: "Aún no has generado facturas." y el botón "Nueva factura".
2. "Nueva factura". **Esperado**: el selector ofrece solo los servicios activos; el inactivo no
   aparece (CA-01).
3. Agregar "Corte". **Esperado**: una línea con precio 500, editable (CA-02).
4. Agregar "Tinte". **Esperado**: una línea con precio vacío. "Generar factura" muestra "Escribe
   el precio de este servicio." y no descarga nada (CA-03, CA-10).
5. Escribir 1000 en "Tinte". **Esperado**: total RD$ 1,500.00, subtotal sin ITBIS RD$ 1,271.19,
   ITBIS (18 %) RD$ 228.81 (CA-05).
6. Agregar "Corte" otra vez. **Esperado**: segunda línea de "Corte" y total RD$ 2,000.00 (CA-06).
   Quitarla. **Esperado**: el total vuelve a RD$ 1,500.00.
7. Escribir en una línea, uno por uno, `-5`, `10.555` y `100000000`. **Esperado**: cada uno
   muestra qué corregir y no deja generar (CA-07). Volver a 1000.
8. Cambiar "Corte" a 450. **Esperado**: los totales se actualizan.
9. Abrir Servicios en otra pestaña. **Esperado**: "Corte" sigue en RD$ 500 y "Tinte" sigue sin
   precio. Revisar también la página pública (CA-04).
10. En un negocio sin servicios activos, abrir "Nueva factura". **Esperado**: aviso con enlace a
    Servicios.

## 2. Generar y descargar (CA-08 a CA-11)

1. Volver a "Corte" en 500. Cliente "María Gómez" → "Generar factura". **Esperado**: se descarga
   `factura-salon-ana-1.pdf` y la lista muestra "Factura N.º 1 generada" (CA-08).
2. Abrir el PDF. **Esperado** (CA-09):
   - "Factura N.º 1" con la fecha y hora de hoy;
   - "Salón Ana", su dirección y su RNC si lo tiene;
   - "Cliente: María Gómez";
   - Corte RD$ 500.00 y Tinte RD$ 1,000.00;
   - subtotal RD$ 1,271.19, ITBIS (18 %) RD$ 228.81 y total RD$ 1,500.00;
   - "Los precios incluyen ITBIS." y "Documento sin valor fiscal".
3. Repetir el paso 1 en el celular (390 px) y abrir el PDF allí. **Esperado**: se ve e imprime
   bien (CA-08, Principio VI).
4. Intentar "Generar factura" sin líneas. **Esperado**: "Agrega al menos un servicio."; no se
   guarda ni se descarga (CA-10).
5. Numeración simultánea (CA-11): la cubre la prueba automática, que envía varias facturas a la vez
   al mismo negocio y comprueba que los números son 1..N sin repetir ni saltar.

## 3. Lista y nueva descarga (CA-12 a CA-15)

1. Generar una segunda factura sin cliente. **Esperado**: la lista muestra N.º 2 arriba y N.º 1
   debajo, con fecha, cliente ("—" si no tiene) y total (CA-12).
2. Cambiar en Servicios el nombre de "Corte" a "Corte dama" y su precio a 700. Descargar la
   N.º 1 desde la lista. **Esperado**: el PDF es igual al del paso 2.2: "Corte" y RD$ 500.00
   (CA-13). Que los datos del negocio también se conservan lo comprueba `InvoiceTest`, porque la
   app no tiene pantalla para cambiarlos.
3. En "Salón Prueba 390", generar una factura. **Esperado**: es la N.º 1 de ese negocio, y su
   lista no muestra las de "Salón Ana" (CA-14).
4. Ingresar con otra cuenta o con `admin` y abrir `/gestion/{id de Salón Ana}/facturas`.
   **Esperado**: no ve ni descarga nada (CA-15).

## 4. Pruebas automáticas

```bash
cd backend && ./mvnw test
```

**Esperado**: todo en verde, incluida `billing/InvoiceTest`, que comprueba por API:
- CA-01 a CA-15;
- el texto del PDF (número, negocio, cliente, líneas, importes, "Documento sin valor fiscal");
- que una nueva descarga da el mismo texto después de cambiar Servicios.
