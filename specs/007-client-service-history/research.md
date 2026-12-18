# Research: Historial de servicios del cliente

## §1 Dónde guardar el teléfono

- **Decision**: una columna `invoice.client_phone VARCHAR(16) NULL`, más el índice
  `(business_id, client_phone)`. Se escribe solo al generar la factura y no cambia después.
- **Rationale**: el historial sale de las facturas (RF-12), así que el teléfono va con cada una,
  igual que el nombre. El índice cubre la búsqueda principal, que siempre se filtra por negocio.
  Las facturas existentes quedan con `NULL`, que es justamente "sin teléfono" (spec, casos límite).
- **Alternatives considered**: una tabla `client` con nombre y teléfono, enlazada desde la
  factura. Agrega fichas de clientes, que la spec deja fuera de alcance, y obliga a decidir cómo
  juntar nombres distintos con el mismo teléfono. Descartada (Principios I y III).

## §2 Validar y normalizar el teléfono

- **Decision**: reutilizar `com.capilo.common.PhoneNumbers.normalize`, que da 7 a 15 dígitos, "+"
  opcional y quita espacios, guiones, puntos y paréntesis. El mensaje es el de las reservas: "Ingresa
  un número de teléfono válido (de 7 a 15 dígitos).". Un valor vacío o solo con espacios se trata
  como ausente (`NULL`). El buscador normaliza igual, así que "809-555-1234" y "8095551234"
  coinciden (CA-05).
- **Rationale**: es la regla que la app ya usa para los teléfonos de clientes (RF-01). En el
  frontend se repite la expresión que ya está en `public/business.page.ts`.
- **Alternatives considered**: guardar el teléfono tal como se escribe y normalizar al comparar.
  Obliga a normalizar en SQL cada búsqueda y no aprovecha el índice. Descartada.

## §3 Buscar por nombre sin mayúsculas ni tildes

- **Decision**: en HQL,
  `lower(function('translate', i.clientName, 'ÁÉÍÓÚÜÑáéíóúü', 'aeiouuñaeiouu')) like :pattern escape '\'`.
  `translate` pasa a minúsculas las letras con tilde y la Ñ, para no depender de cómo `lower` trata
  las letras que no son ASCII según la configuración regional de la base. Si Hibernate rechaza
  `function('translate', …)` dentro de `lower`, esa condición se escribe como consulta SQL nativa
  con los mismos parámetros.
  `pattern` se arma en Java:
  1. recortar el texto;
  2. pasarlo a minúsculas (`Locale.ROOT`);
  3. quitar las tildes con `java.text.Normalizer` (NFD y eliminar las marcas combinantes, salvo la
     de la ñ);
  4. escapar `\`, `%` y `_`;
  5. envolverlo en `%…%`.
- **Rationale**: `translate` viene con PostgreSQL, así que no hace falta la extensión `unaccent`,
  que pide permisos de superusuario en algunos servidores. El volumen por negocio es pequeño, así
  que no hace falta un índice de texto. La ñ es una letra propia del español, no una tilde: buscar
  "pena" no encuentra "Peña".
- **Alternatives considered**:
  - extensión `unaccent`: pide `CREATE EXTENSION`;
  - una columna normalizada guardada aparte: hay que rellenarla en las facturas existentes;
  - filtrar en Java: hay que traer todas las facturas del negocio.

  Las tres son más complejas sin ganancia a esta escala.

## §4 Forma de la consulta

- **Decision**: `GET /businesses/{businessId}/client-history?phone=&name=`, en una clase nueva
  `ClientHistoryResource`. Un solo HQL trae las `InvoiceLine` cuyo `invoice.businessId` es el
  negocio, con los filtros presentes combinados con AND (RF-08). Ordena por `issuedAt` y `number`
  descendentes y por `position` ascendente (RF-09). La respuesta lleva:
  - `lineCount`, el número de filas;
  - `invoiceCount`, el número de facturas distintas;
  - `total`, la suma de `price`;
  - `items`.

  Sin `phone` ni `name`, responde 400 (CA-13); con un teléfono inválido, 400 con `field: "phone"`
  (CA-09). El acceso se controla con `BusinessAccessGuard.requireAccess`, como en las facturas
  (CA-14).
- **Rationale**: la consulta solo lee las facturas, así que no hace falta transacción ni
  bloqueos. Una clase aparte deja `InvoiceResource` igual que antes, salvo el teléfono.
- **Alternatives considered**: poner los filtros en `GET /invoices`. Ese endpoint devuelve
  facturas y el historial devuelve líneas, así que mezclar las dos formas complica a los dos.

## §5 Pantalla

- **Decision**: `ClientHistoryPage` en `/gestion/:businessId/historial`:
  - Formulario con "Teléfono del cliente", "Nombre del cliente" y el botón "Buscar". Solo busca al
    enviar, no al escribir.
  - Antes de llamar al servidor, comprueba en el cliente que haya al menos un campo y que el
    teléfono sea válido.
  - Resumen: "{n} servicios en {m} facturas · Total RD$ …".
  - Filas: tabla `desktop-only` y tarjetas `mobile-only`, como Facturas.
  - El número de factura es un botón que llama a `InvoiceApiService.download`.
  - Sin resultados: "No hay servicios facturados para esta búsqueda.".

  El menú lateral agrega "Historial de clientes" al grupo Facturación, después de "Nueva factura"
  (RF-04).
- **Rationale**: reutiliza los patrones y estilos de Facturas y la descarga que ya existe. Buscar
  al enviar evita una consulta por cada tecla.
- **Alternatives considered**: búsqueda en vivo mientras se escribe. Necesita esperar a que la
  persona deje de escribir y cancelar las búsquedas viejas, sin ganancia para la spec.
