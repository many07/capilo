# Feature Specification: Facturación simple

**Feature Branch**: `006-simple-invoicing`

**Created**: 2026-12-12

**Status**: Draft

**Input**: User description: "Vamos a incluir un módulo de facturación. Consistiría en algo simple, el el usuario podrá agregar los servicios con su precio, en caso de que no tenga precio el usuario podrá agregar el precio, también podrá modificar el precio en caso de que tenga. Para esta primera versión solo se podrá descargar la factura generada."

Agrega a la gestión de cada negocio una sección **Facturación**. La navegación de la gestión pasa de pestañas arriba a un menú lateral (navigation sidebar) a la izquierda. La [spec 001](../001-capilo-booking-v0/spec.md)
dejaba la facturación fuera de alcance ("Capilo solo muestra los precios, no genera facturas");
esta spec la incorpora en su forma más simple.

## Clarifications

### Session 2026-12-12

- Q: ¿La factura es un comprobante fiscal de la DGII (con NCF e ITBIS) o un documento simple? → A: Documento simple **con ITBIS de 18 %**: separa subtotal, ITBIS y total. No lleva NCF, así que no tiene valor fiscal.
- Q: Si la persona agrega o cambia el precio de un servicio en la factura, ¿se guarda también en Servicios? → A: No. El precio vale **solo para esa factura**; Servicios no cambia.
- Q: ¿De dónde sale la factura y qué se guarda? → A: Es **suelta** (no depende de una cita) y **se guarda**: cada factura recibe un número consecutivo del negocio y queda en una lista para volver a descargarla.
- Q: ¿Los precios de los servicios ya incluyen el ITBIS, o el 18 % se suma encima? → A: **Ya lo incluyen.** El total es la suma de los precios; la factura separa dentro de ese total el subtotal sin ITBIS y el ITBIS.
- Q: ¿Dónde se ve la facturación? → A: **Dentro del negocio.** La gestión del negocio cambia sus pestañas de arriba por un **menú lateral a la izquierda** con el selector de negocio y dos grupos: Gestión (Agenda, Reserva manual, Servicios, Horarios, Bloqueos, Cupo) y Facturación (Facturas, Nueva factura). En celular, el menú se abre con un botón. (Reemplaza una primera versión con un módulo aparte.)

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Armar una factura con los servicios del negocio (Priority: P1)

En la gestión de su negocio, la persona pulsa **Nueva factura** en el grupo Facturación del menú lateral. Escribe, si
quiere, el nombre del cliente y agrega uno o varios servicios de su lista. Cada servicio entra con
su precio. Si no tiene precio, la persona lo escribe; si ya lo tiene, puede cambiarlo. Ese precio
vale solo para la factura. Los precios ya incluyen el ITBIS: la pantalla muestra el total (la suma
de los precios) y, dentro de él, el subtotal sin ITBIS y el ITBIS (18 %). Se actualiza con cada
cambio.

**Why this priority**: Es el corazón del módulo: sin armar la factura no hay nada que guardar ni
descargar.

**Independent Test**: Crear una factura con dos servicios (uno con precio y otro sin precio),
escribir el precio que falta, cambiar el otro y comprobar subtotal, ITBIS y total.

**Acceptance Scenarios**:

1. **CA-01** — **Given** un negocio con servicios activos, **When** la persona abra "Nueva
   factura", **Then** podrá elegir cualquiera de sus servicios activos para agregarlo.
2. **CA-02** — **Given** un servicio con precio, **When** se agregue, **Then** aparecerá con ese
   precio, que la persona podrá cambiar.
3. **CA-03** — **Given** un servicio sin precio ("Precio a consultar"), **When** se agregue,
   **Then** aparecerá con el precio vacío y la persona deberá escribirlo antes de generar la
   factura.
4. **CA-04** — **Given** un precio cambiado o escrito en la factura, **When** la persona abra
   Servicios o la página pública, **Then** el precio del servicio seguirá siendo el de antes.
5. **CA-05** — **Given** una factura con líneas de RD$ 500 y RD$ 1,000, **When** se muestre,
   **Then** dirá total RD$ 1,500.00, subtotal sin ITBIS RD$ 1,271.19 e ITBIS (18 %) RD$ 228.81,
   y se actualizará al agregar, quitar o cambiar una línea.
6. **CA-06** — **Given** un mismo servicio, **When** se agregue dos veces, **Then** aparecerá en
   dos líneas y el subtotal lo contará dos veces.
7. **CA-07** — **Given** un precio negativo, con más de 2 decimales o mayor que el máximo
   permitido en Servicios, **When** la persona lo escriba, **Then** verá qué corregir y no podrá
   generar la factura.

---

### User Story 2 - Generar y descargar la factura (Priority: P1)

Con los servicios listos, la persona pulsa **Generar factura**. La app la guarda con el siguiente
número del negocio y descarga el archivo, que la persona puede imprimir o enviar por su cuenta.

**Why this priority**: Es lo único que la versión 1 hace con la factura: generarla y descargarla.

**Independent Test**: Generar una factura y abrir el archivo descargado; comprobar el número, los
datos del negocio, el cliente, las líneas, el ITBIS y el total.

**Acceptance Scenarios**:

1. **CA-08** — **Given** una factura con al menos un servicio y todos los precios válidos,
   **When** la persona pulse "Generar factura", **Then** se guardará con el número siguiente del
   negocio (la primera es la 1) y se descargará un archivo que se abre e imprime en celular y en
   computadora.
2. **CA-09** — **Given** el archivo descargado, **When** se abra, **Then** mostrará:
   - el número de factura y la fecha y hora;
   - el nombre, la dirección y el RNC (si lo tiene) del negocio;
   - el nombre del cliente, si se escribió;
   - cada servicio con su precio;
   - el subtotal sin ITBIS, el ITBIS (18 %) y el total en RD$, aclarando que los precios incluyen
     ITBIS;
   - la nota "Documento sin valor fiscal".
3. **CA-10** — **Given** una factura sin servicios o con un precio vacío o inválido, **When** la
   persona intente generarla, **Then** no se guardará ni descargará, y verá qué falta.
4. **CA-11** — **Given** dos personas con acceso al mismo negocio que generan facturas al mismo
   tiempo, **When** ambas terminen, **Then** cada factura tendrá un número distinto y no se
   saltará ningún número.

---

### User Story 3 - Ver las facturas del negocio y volver a descargarlas (Priority: P2)

En **Facturas**, dentro de la gestión del negocio, la persona ve la lista de facturas generadas del negocio, de la más reciente a la
más antigua, y puede volver a descargar cualquiera.

**Why this priority**: Permite reimprimir una factura o mandarla otra vez a un cliente; la
factura ya existe, así que no bloquea el flujo principal.

**Independent Test**: Generar dos facturas, abrir la lista y volver a descargar la primera;
comprobar que el archivo es igual al original.

**Acceptance Scenarios**:

1. **CA-12** — **Given** un negocio con facturas, **When** se abra Facturas, **Then** se verá cada
   factura con su número, fecha, cliente (si tiene) y total, la más reciente primero.
2. **CA-13** — **Given** una factura de la lista, **When** la persona pulse "Descargar", **Then**
   obtendrá el mismo contenido que al generarla, aunque después hayan cambiado los precios o los
   nombres en Servicios. (Los datos del negocio también se conservan como estaban, RF-08; la app no
   tiene pantalla para cambiarlos, así que eso lo comprueba la prueba automática.)
3. **CA-14** — **Given** dos negocios A y B de la misma persona, **When** abra Facturas de A,
   **Then** verá solo las facturas de A, numeradas aparte de las de B.
4. **CA-15** — **Given** una persona sin acceso al negocio, **When** intente ver o descargar sus
   facturas, **Then** no podrá.

---

### Edge Cases

- **Negocio sin servicios activos**: "Nueva factura" avisa que no hay servicios y enlaza a
  Servicios.
- **Un servicio se desactiva o se renombra después de facturarlo**: las facturas ya generadas no
  cambian (CA-13).
- **Precio 0**: se permite (por ejemplo, un servicio de cortesía); su ITBIS es 0.
- **Redondeo**: el subtotal sin ITBIS es el total dividido entre 1.18, redondeado a 2 decimales
  (de 0.005 hacia arriba); el ITBIS es el total menos ese subtotal. Así subtotal + ITBIS siempre
  suma exactamente el total.
- **Recargar la página a mitad de una factura nueva**: lo armado se pierde; solo se guardan las
  facturas generadas.
- **Corregir una factura ya generada**: no se puede en esta versión; se genera otra.

## Requirements *(mandatory)*

### Functional Requirements

**Armar**

- **RF-01**: La gestión de cada negocio MUST navegarse con un menú lateral a la izquierda (en vez de
  pestañas arriba) que tenga el selector de negocio y los grupos Gestión (Agenda, Reserva manual,
  Servicios, Horarios, Bloqueos, Cupo) y Facturación (Facturas, Nueva factura). En celular el menú se
  abre con un botón. Cada negocio factura por separado y solo quienes tienen acceso a él.
- **RF-02**: La persona MUST poder agregar a una factura nueva cualquiera de los servicios activos
  del negocio, más de una vez, y quitarlos.
- **RF-03**: Cada línea MUST llevar un precio. Si el servicio tiene precio, entra con él y se puede
  cambiar; si no, la persona MUST escribirlo. Los precios siguen las reglas de Servicios: de 0 al
  máximo permitido, con hasta 2 decimales.
- **RF-04**: El precio de una línea MUST valer solo para esa factura: no cambia el servicio.
- **RF-05**: La factura MAY llevar el nombre del cliente (opcional, hasta 120 caracteres).
- **RF-06**: Los precios incluyen el ITBIS. La pantalla MUST mostrar, actualizados con cada
  cambio:
  - el total, que es la suma de los precios de las líneas;
  - el subtotal sin ITBIS: total ÷ 1.18, redondeado a 2 decimales;
  - el ITBIS (18 %): total menos subtotal.

**Generar y descargar**

- **RF-07**: "Generar factura" MUST guardar la factura con el número siguiente del negocio:
  consecutivo, empieza en 1, sin repetir ni saltar números, separado para cada negocio.
- **RF-08**: La factura guardada MUST conservar el nombre y el precio de cada línea, el cliente, los
  datos del negocio y los importes tal como estaban al generarla. No se puede editar ni borrar.
- **RF-09**: Al generarla, la factura MUST descargarse como un archivo que se abre e imprime en
  celular y computadora, con el contenido de CA-09.
- **RF-10**: Generar una factura sin servicios o con algún precio vacío o inválido MUST
  rechazarse.
- **RF-11**: La factura no se envía por correo, WhatsApp ni otro medio: solo se descarga.

**Lista**

- **RF-12**: Facturas MUST listar las facturas del negocio, de la más reciente a la más antigua,
  con número, fecha, cliente y total, y permitir descargar cada una otra vez.

**Textos y pantallas**

- **RF-13**: Los textos MUST estar en español y las pantallas MUST usarse cómodamente en celular y
  escritorio (Principios II y VI).

### Key Entities *(include if feature involves data)*

- **Factura**: del negocio; número consecutivo, fecha y hora, nombre del cliente (opcional),
  subtotal, ITBIS, total, y una copia de los datos del negocio al generarla.
- **Línea de factura**: nombre del servicio y precio con que se facturó (copias: no cambian si el
  servicio cambia).
- **Servicio** (existe): nombre, duración, precio opcional, activo. Esta spec no lo modifica.
- **Negocio** (existe): nombre, dirección, RNC opcional.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Una persona arma una factura de 3 servicios y la descarga en menos de 1 minuto.
- **SC-002**: En el 100 % de las facturas, el total es la suma exacta de las líneas y subtotal +
  ITBIS suman exactamente el total.
- **SC-003**: Los números de factura de cada negocio son 1, 2, 3… sin huecos ni repeticiones.
- **SC-004**: Una factura descargada otra vez desde la lista tiene el mismo contenido que al
  generarla, aunque después cambien los nombres o precios en Servicios.
- **SC-005**: Los criterios CA-01 a CA-15 se cumplen al recorrerlos a mano en la app, en
  escritorio y en celular.

## Assumptions

**Para qué sirve cada dato** (Principio V):

- **Nombre del cliente** (opcional): identificar en la factura y en la lista a quién se le
  facturó. No se pide el teléfono ni otro dato del cliente. (Cambia en la
  [spec 007](../007-client-service-history/spec.md): se agrega el teléfono del cliente, opcional.)

**Factura**

- Los precios de Servicios y los que se escriben en la factura **ya incluyen el ITBIS**
  (aclaración del 2026-12-12).
- La factura no tiene valor fiscal: no lleva NCF ni se reporta a la DGII. Por eso dice
  "Documento sin valor fiscal".
- La facturan las personas con acceso al negocio (gestores). El administrador de la plataforma no
  factura.
- Moneda: pesos dominicanos (RD$), como los precios de Servicios.
- "Descargar" significa obtener un archivo que se abre e imprime en cualquier dispositivo.

**Fuera de alcance**: enviar la factura, editarla, anularla o borrarla; NCF; pagos o cobros en
línea; descuentos; facturar desde una cita de la agenda; reportes de ventas.
