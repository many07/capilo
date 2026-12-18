# Feature Specification: Historial de servicios del cliente

**Feature Branch**: `007-client-service-history`

**Created**: 2026-12-15

**Status**: Draft

**Input**: User description: "Vamos a agregar que el gestor de negocios pueda consultar todos los servicios que se ha realizado su cliente según el histórico de facturación, el histórico podría tomarse por su número de teléfono, también se podría hacer un filtro por su nombre"

Agrega al grupo **Facturación** del menú lateral del negocio una pantalla **Historial de clientes**.
Ahí el gestor consulta qué servicios se le han facturado a un cliente, buscándolo por teléfono o
por nombre. Se basa solo en las facturas de la [spec 006](../006-simple-invoicing/spec.md).

Hoy la factura guarda solo el nombre del cliente (opcional), no su teléfono. Por eso esta spec
agrega a la factura nueva un campo **Teléfono del cliente**, también opcional. Así cambia lo que la
spec 006 decía sobre ese dato: "No se pide el teléfono ni otro dato del cliente".

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Anotar el teléfono del cliente en la factura (Priority: P1)

Al armar una factura nueva, además del nombre, la persona puede escribir el teléfono del cliente.
Es opcional, como el nombre.

**Why this priority**: Sin el teléfono guardado en las facturas, no hay historial que buscar por
teléfono.

**Independent Test**: Generar una factura con teléfono y otra sin él; las dos se generan y se
descargan igual que antes.

**Acceptance Scenarios**:

1. **CA-01** — **Given** la pantalla Nueva factura, **When** la persona la abra, **Then** verá un
   campo opcional "Teléfono del cliente" junto al nombre del cliente.
2. **CA-02** — **Given** un teléfono escrito con espacios, guiones, puntos o paréntesis (por
   ejemplo "809-555-1234"), **When** se genere la factura, **Then** se guardará sin esos separadores
   ("8095551234").
3. **CA-03** — **Given** un teléfono inválido (con menos de 7 o más de 15 dígitos, o con letras),
   **When** la persona intente generar la factura, **Then** verá "Ingresa un número de teléfono
   válido (de 7 a 15 dígitos)." y la factura no se guardará.
4. **CA-04** — **Given** el campo de teléfono vacío, **When** se genere la factura, **Then** se
   guardará sin teléfono, como hasta ahora.

---

### User Story 2 - Buscar el historial de un cliente por teléfono (Priority: P1)

En **Historial de clientes**, la persona escribe el teléfono de un cliente y ve todos los servicios
que se le han facturado en ese negocio, del más reciente al más antiguo.

**Why this priority**: Es lo que pidió el negocio: saber qué servicios se ha hecho un cliente. El
teléfono identifica al cliente mejor que el nombre, porque dos clientes pueden llamarse igual.

**Independent Test**: Generar dos facturas con el mismo teléfono (escrito una vez con guiones y
otra sin ellos) y una con otro teléfono; buscar el primero y ver solo los servicios de las dos
primeras.

**Acceptance Scenarios**:

1. **CA-05** — **Given** facturas del negocio con el teléfono 8095551234, **When** la persona
   busque "809-555-1234" o "8095551234", **Then** verá cada servicio de esas facturas en una fila,
   con la fecha y hora, el número de factura, el servicio, el precio facturado, el nombre y el teléfono del
   cliente. Lo más reciente va primero.
2. **CA-06** — **Given** los resultados de una búsqueda, **When** se muestren, **Then** arriba
   dirán cuántos servicios y cuántas facturas se encontraron, y la suma de sus precios en RD$.
3. **CA-07** — **Given** una fila del resultado, **When** la persona pulse el número de la
   factura, **Then** descargará esa factura, igual que desde Facturas.
4. **CA-08** — **Given** un teléfono sin facturas en el negocio, **When** se busque, **Then** se
   verá "No hay servicios facturados para esta búsqueda.".
5. **CA-09** — **Given** un teléfono inválido en el buscador, **When** la persona busque, **Then**
   verá "Ingresa un número de teléfono válido (de 7 a 15 dígitos)." y no se hará la búsqueda.
6. **CA-10** — **Given** el mismo cliente con facturas en los negocios A y B de la misma persona,
   **When** busque en el historial de A, **Then** verá solo los servicios facturados en A.

---

### User Story 3 - Filtrar el historial por nombre (Priority: P2)

La persona también puede escribir el nombre del cliente, o parte de él, para encontrar sus
servicios. Sirve para las facturas sin teléfono, como las generadas antes de esta versión.

**Why this priority**: Completa la búsqueda cuando no se tiene el teléfono, pero no siempre
identifica a una sola persona.

**Independent Test**: Generar facturas a "María Pérez" y "Mario Gómez"; buscar "MARIA" y ver
solo las de María Pérez; buscar "mar" y ver las de los dos.

**Acceptance Scenarios**:

1. **CA-11** — **Given** facturas a nombre de "María Pérez", **When** la persona busque "maria",
   "MARÍA" o "pérez", **Then** verá sus servicios: el nombre coincide aunque sea solo una parte y
   sin importar mayúsculas ni tildes.
2. **CA-12** — **Given** el teléfono y el nombre escritos a la vez, **When** la persona busque,
   **Then** verá solo los servicios de las facturas que cumplen los dos.
3. **CA-13** — **Given** los dos campos vacíos, **When** la persona intente buscar, **Then** verá
   "Escribe el teléfono o el nombre del cliente." y no se hará la búsqueda.
4. **CA-14** — **Given** una persona sin acceso al negocio, **When** intente consultar su
   historial, **Then** no podrá.

---

### Edge Cases

- **Facturas anteriores a esta versión**: no tienen teléfono; solo aparecen al buscar por nombre.
- **Facturas sin nombre ni teléfono**: no aparecen en ninguna búsqueda; siguen en Facturas.
- **Mismo teléfono con nombres distintos** (por ejemplo "María" y "María Pérez"): al buscar por
  teléfono aparecen todas; cada fila muestra el nombre que se escribió en esa factura.
- **Servicio renombrado o desactivado después de facturarlo**: el historial muestra el nombre y el
  precio con que se facturó, como la factura (spec 006, CA-13).
- **Un mismo servicio dos veces en una factura**: aparece en dos filas, como en la factura.
- **La ñ es una letra propia**: buscar "pena" no encuentra "Peña"; buscar "peña" o "PEÑA" sí.
- **Búsqueda con espacios de más**: se ignoran los espacios al principio y al final del nombre.
- **Un nombre de una sola letra**: se acepta y puede devolver muchos resultados.

## Requirements *(mandatory)*

### Functional Requirements

**Teléfono en la factura**

- **RF-01**: Nueva factura MUST tener un campo opcional "Teléfono del cliente". Sigue las reglas de
  teléfono de las reservas: de 7 a 15 dígitos, con un "+" opcional al principio. Los espacios,
  guiones, puntos y paréntesis se aceptan y se quitan al guardar.
- **RF-02**: Un teléfono inválido MUST impedir generar la factura y mostrar qué corregir.
- **RF-03**: El teléfono MUST guardarse con la factura y no cambiarse después, como el resto de la
  factura (spec 006, RF-08). No se imprime en el archivo descargado.

**Historial**

- **RF-04**: El grupo Facturación del menú lateral MUST incluir "Historial de clientes" después de
  "Nueva factura".
- **RF-05**: Historial de clientes MUST tener un campo de teléfono y uno de nombre; para buscar
  hace falta al menos uno.
- **RF-06**: Por teléfono, MUST mostrar los servicios de las facturas del negocio con ese mismo
  teléfono, comparando los números ya sin separadores.
- **RF-07**: Por nombre, MUST mostrar los servicios de las facturas del negocio cuyo nombre de
  cliente contenga el texto buscado, sin importar mayúsculas ni tildes.
- **RF-08**: Con los dos campos, MUST mostrar solo lo que cumple ambos.
- **RF-09**: Cada fila MUST mostrar fecha y hora de la factura, número de factura, servicio,
  precio facturado, nombre del cliente y teléfono (si los tiene). El orden es del más reciente al
  más antiguo y, dentro de una factura, en el orden de sus líneas.
- **RF-10**: Arriba de los resultados MUST mostrarse cuántos servicios y cuántas facturas se
  encontraron y la suma de sus precios.
- **RF-11**: El número de factura de cada fila MUST permitir descargar esa factura.
- **RF-12**: El historial MUST salir solo de las facturas del negocio. No incluye reservas,
  solicitudes ni facturas de otros negocios.
- **RF-13**: Solo las personas con acceso al negocio MUST poder consultar su historial, como sus
  facturas.

**Textos y pantallas**

- **RF-14**: Los textos MUST estar en español y la pantalla MUST usarse cómodamente en celular y
  escritorio (Principios II y VI).

### Key Entities *(include if feature involves data)*

- **Factura** (existe, spec 006): se le agrega el teléfono del cliente (opcional).
- **Línea de factura** (existe): cada línea es una fila del historial.
- **Historial de un cliente**: no se guarda; es la consulta de las líneas de las facturas que
  coinciden con el teléfono o el nombre buscados.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Con el teléfono de un cliente, la persona ve todos sus servicios facturados en el
  negocio en menos de 30 segundos desde que abre Historial de clientes.
- **SC-002**: El 100 % de los servicios de las facturas con ese teléfono aparecen, y ninguno de
  otro teléfono ni de otro negocio.
- **SC-003**: La suma que se muestra es exactamente la suma de los precios de las filas.
- **SC-004**: Una búsqueda por nombre encuentra al cliente aunque se escriba sin tildes, en
  mayúsculas o con solo una parte del nombre.
- **SC-005**: Los criterios CA-01 a CA-14 se cumplen al recorrerlos a mano en la app, en escritorio
  y en celular.

## Assumptions

**Para qué sirve cada dato** (Principio V):

- **Teléfono del cliente** (opcional, nuevo): encontrar todas las facturas de un mismo cliente en
  el historial. Es opcional para que se pueda facturar a quien no quiera darlo. No se imprime en la
  factura porque no hace falta para ese propósito.
- **Nombre del cliente** (opcional, ya existe): identificar en la factura a quién se le facturó; ahora
  también sirve para buscar en el historial.

**Historial**

- "Servicios que se ha realizado el cliente" son los servicios que se le **facturaron**. Una cita en
  la agenda no cuenta si no se facturó.
- El cliente es solo un dato escrito en la factura, no una ficha aparte: no hay lista de clientes ni
  se juntan nombres distintos con el mismo teléfono.
- El teléfono se compara completo (sin separadores), no por partes. Un mismo número escrito con
  "+1" y sin él cuenta como dos teléfonos distintos.
- El historial lo consultan las personas con acceso al negocio (gestores). El administrador de la
  plataforma no lo consulta, como no factura.
- Un negocio tiene pocas facturas en esta etapa; se muestran todos los resultados en una sola
  página.

**Fuera de alcance**: fichas o lista de clientes; editar el teléfono o el nombre de una factura ya
generada; buscar por servicio o por fechas; exportar el historial; incluir reservas de la agenda;
contactar al cliente desde la app.
