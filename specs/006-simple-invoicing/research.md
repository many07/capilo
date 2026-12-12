# Research: Facturación simple

Decisiones técnicas del plan [plan.md](plan.md). Cada una indica qué se eligió, por qué y qué se
descartó.

## §1 El archivo descargado es un PDF hecho con OpenPDF 3.0.7

**Decisión**:
- El archivo es un **PDF** de tamaño carta. Lo abren e imprimen los visores de cualquier celular o
  computadora (RF-09, CA-08).
- Se arma en `InvoicePdf` con **OpenPDF 3.0.7** (`com.github.librepdf:openpdf`, paquete
  `org.openpdf.text`): `Document`, `Paragraph` y una `PdfPTable` para las líneas y los importes.
- Se usa la fuente estándar Helvetica, que no se incrusta y admite tildes, ñ, "N.º" y "RD$".
- Las dependencias opcionales de la librería (firma digital, FOP, brotli) no se agregan.
- Contenido, en este orden (CA-09):
  1. "Factura N.º {número}", fecha y hora (`dd/MM/yyyy h:mm a` con locale `es-DO`, por ejemplo "12/12/2026 10:15 a. m."; la lista usa el mismo formato con el `LOCALE_ID` `es-DO` de la app);
  2. nombre y dirección del negocio, y "RNC {rnc}" si lo tiene;
  3. "Cliente: {nombre}" si se escribió;
  4. tabla Servicio | Precio;
  5. subtotal sin ITBIS, ITBIS (18 %) y total, en formato `RD$ 1,500.00`;
  6. "Los precios incluyen ITBIS." y "Documento sin valor fiscal".

**Por qué 3.0.7 y no la 4.0.0**: la 4.0.0 exige Java 25 y el proyecto usa Java 21. La 3.0.7 es la
última para Java 21 y ya usa el paquete `org.openpdf`.

**Alternativas descartadas**:
- **HTML a PDF (Qute + openhtmltopdf)**: hace falta un motor de plantillas, una librería de
  conversión más pesada y CSS de impresión. Para una tabla de pocas filas es más de lo necesario.
- **Generar el PDF en el navegador (jsPDF)**: el archivo cambiaría según el navegador y habría que
  repetir la lógica para volver a descargarlo. CA-13 pide que sea siempre el mismo.
- **Página HTML para imprimir**: no es una descarga. La spec pide un archivo.

## §2 Numeración con el bloqueo del negocio

**Decisión**:
- `POST /invoices` corre en una transacción que primero llama a
  `AvailabilityService.lockBusiness(businessId)` (`PESSIMISTIC_WRITE` sobre la fila del negocio, el
  mismo bloqueo que usan las reservas).
- Luego toma `coalesce(max(number), 0) + 1` de las facturas de ese negocio e inserta.
- Una segunda solicitud del mismo negocio espera a que termine la primera. Así no se repite ni se
  salta ningún número (RF-07, CA-11, SC-003).
- Respaldo: la restricción `UNIQUE (business_id, number)`.
- Si la transacción falla, no se guarda nada y el número no se gasta.

**Alternativas descartadas**:
- **Secuencia de PostgreSQL**: es global, no reinicia por negocio y deja huecos si una transacción
  falla.
- **Contador en `business`**: es otra columna que mantener. El bloqueo de la fila ya da el mismo
  orden.
- **Reintentar ante choque de la UNIQUE**: es más código para el mismo resultado.

## §3 Cálculo del ITBIS (precios con ITBIS incluido)

**Decisión**:
- `total` = suma de los precios de las líneas.
- `subtotal` = `total ÷ 1.18`, redondeado a 2 decimales con `HALF_UP`.
- `itbis` = `total − subtotal`.
- Así `subtotal + itbis = total` siempre, al centavo (SC-002). Ejemplo de CA-05: 1,500.00 →
  1,271.19 + 228.81.
- **El servidor calcula y guarda** los tres importes. Lo que envíe el cliente no cuenta.
- **El frontend** muestra una vista previa con la misma fórmula, en centavos enteros para no
  depender del redondeo de punto flotante:
  - `totalCents` = suma de centavos;
  - `subtotalCents` = `floor((totalCents × 100 + 59) / 118)`, que es `HALF_UP` exacto porque
    118 / 2 = 59;
  - `itbisCents` = `totalCents − subtotalCents`.
- Columnas `NUMERIC(12,2)` para los importes de la factura: 100 líneas por el precio máximo caben.

**Alternativas descartadas**:
- **ITBIS por línea y luego sumar**: la suma de redondeos puede diferir del redondeo del total y
  confundir.
- **Recalcular al descargar**: un cambio futuro en la fórmula alteraría facturas viejas
  (CA-13).

## §4 La factura guarda copias, no referencias

**Decisión**:
- `invoice` copia `business_name`, `business_address` y `business_rnc` del negocio al generarla.
- `invoice_line` copia `service_name` y `price`. No hay clave foránea al servicio.
- El PDF se arma **solo** con lo guardado. Volver a descargar da el mismo contenido aunque luego
  cambien Servicios o el negocio (RF-08, CA-13, SC-004).
- No hay endpoints para editar ni borrar. `invoice` solo tiene `business_id` como clave foránea
  hacia datos existentes.

**Alternativas descartadas**:
- **Guardar el PDF en la base o en disco**: ocupa más y obliga a manejar archivos. Volver a
  generarlo desde copias inmutables da el mismo contenido.
- **Referenciar el servicio**: un servicio renombrado cambiaría facturas viejas.

## §5 El servidor toma los nombres de los servicios activos

**Decisión**:
- Cada línea se envía como `{serviceId, price}`. El servidor busca el servicio entre los **activos
  de ese negocio** y copia su nombre (RF-02).
- Si no existe, es de otro negocio o está inactivo: 409, "Uno de los servicios ya no está
  disponible. Vuelve a cargar la página."
- El precio se valida con `ServiceResource.checkPrice` (de 0 a 99,999,999.99, hasta 2 decimales).
  Aquí además es obligatorio (RF-03, RF-10). El error de una línea lleva `field` = `lines[i].price`.
- Otras validaciones: entre 1 y 100 líneas; nombre del cliente recortado, vacío pasa a `null`,
  hasta 120 caracteres (RF-05).

**Alternativas descartadas**:
- **Que el cliente envíe el nombre del servicio**: permitiría facturar cualquier texto, y RF-02
  dice "servicios del negocio".

## §6 Generar y descargar desde el frontend

**Decisión**:
- "Generar factura" llama a `POST /invoices`, que responde 201 con el resumen y el id. Luego pide
  `GET /invoices/{id}/pdf`.
- La descarga es la misma en "Nueva factura" y en la lista:
  1. `HttpClient` con `responseType: 'blob'`;
  2. `URL.createObjectURL`;
  3. un `<a download>` temporal, con el nombre leído de `Content-Disposition`, al que se le hace clic;
  4. `revokeObjectURL`.
- La sesión va en la cookie, así que no hay que pasar tokens en la URL.
- Tras generar, la pantalla vuelve a la lista con el mensaje "Factura N.º {n} generada".
- Lo que se arma vive solo en la pantalla. Al recargar se pierde (caso borde de la spec).
- Nombre del archivo: `factura-{slug del negocio}-{número}.pdf`. Así no se confunden facturas de
  dos negocios en la carpeta de descargas. Lo decide solo el servidor, en `Content-Disposition`. El
  frontend lo lee de esa cabecera y no necesita conocer el slug.

**Alternativas descartadas**:
- **Que el POST devuelva el PDF directamente**: la pantalla no recibiría el número para su mensaje,
  y la lista necesita igual un GET del PDF.
- **Abrir el PDF en una pestaña nueva**: en celular se comporta distinto según el navegador. La
  descarga es lo que pide la spec.
