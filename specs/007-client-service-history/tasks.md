---

description: "Task list for 007-client-service-history"
---

# Tasks: Historial de servicios del cliente

**Input**: Design documents from `specs/007-client-service-history/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/rest-api.md, quickstart.md

**Tests**: Se incluyen para el backend, como en la spec 006. Comparar teléfonos normalizados, ignorar
tildes y mayúsculas, combinar filtros con AND y separar negocios se comprueba mejor por API.
Herramientas: `@QuarkusTest` y REST Assured.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1–US3)
- Rutas de la app web: `backend/src/`, `frontend/src/`

---

## Phase 1: Setup (Shared Infrastructure)

Sin tareas: no hay dependencias nuevas ni configuración (plan → Primary Dependencies).

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: la columna del teléfono, que usan las tres historias.

- [X] T001 Create backend/src/main/resources/db/migration/V6__invoice_client_phone.sql. It adds the nullable column for data-model.md → `Invoice.clientPhone` (`client_phone VARCHAR(16) NULL`) and the index `invoice_business_phone_idx ON invoice (business_id, client_phone)`. It does not change existing rows.
- [X] T002 Add `clientPhone` to backend/src/main/java/com/capilo/billing/Invoice.java, mapped as data-model.md → `Invoice.clientPhone` (`@Column(name = "client_phone", length = 16)`).

**Checkpoint**: la app arranca y Flyway aplica V6; las facturas existentes siguen igual, sin teléfono.

---

## Phase 3: User Story 1 - Anotar el teléfono del cliente en la factura (Priority: P1) 🎯 MVP

**Goal**: la factura nueva guarda un teléfono opcional y normalizado.

**Independent Test**: generar una factura con teléfono "809-555-1234" y otra sin él; las dos se generan, la primera guarda "8095551234", y un teléfono inválido se rechaza.

### Tests for User Story 1

- [X] T003 [US1] Add tests to backend/src/test/java/com/capilo/billing/InvoiceTest.java:
  - CA-02: `clientPhone` "809-555-1234" → 201 with `clientPhone` "8095551234";
  - CA-03: "abc123" and "12" → 400, `field` `clientPhone`, message "Ingresa un número de teléfono válido (de 7 a 15 dígitos).", and no invoice number is used (the next valid invoice is still consecutive);
  - CA-04: absent, "" and "   " → 201 with `clientPhone` null;
  - RF-03: the PDF text does not contain the phone.

### Implementation for User Story 1

- [X] T004 [US1] In backend/src/main/java/com/capilo/billing/InvoiceResource.java:
  - add `clientPhone` to the create request and to `InvoiceCreated`;
  - blank → `null`; otherwise apply `PhoneNumbers.normalize` per data-model.md → `Invoice.clientPhone`. If that returns null, throw `ApiExceptions.invalid("clientPhone", …)` with the message from contracts/rest-api.md, before locking the business or using a number;
  - save the result on the invoice.

  Do not change `InvoicePdf` (RF-03).
- [X] T005 [P] [US1] In frontend/src/app/billing/invoice-api.service.ts, add `clientPhone: string | null` to `NewInvoice` and `InvoiceCreated`.
- [X] T006 [US1] In frontend/src/app/billing/new-invoice.page.ts:
  - add an optional `type="tel"` input "Teléfono del cliente", placeholder "809-555-1234", next to the client name (CA-01);
  - before sending, if it is not blank, validate it with the same expression as frontend/src/app/public/business.page.ts (`/^\+?\d{7,15}$/` after removing `[\s\-.()]`) and show the message under the field (CA-03);
  - map a server error with `field` `clientPhone` to that field;
  - send blank as `null` (CA-04).

**Checkpoint**: US1 se puede probar sola: CA-01 a CA-04 del quickstart, sección 1.

---

## Phase 4: User Story 2 - Buscar el historial de un cliente por teléfono (Priority: P1)

**Goal**: la pantalla Historial de clientes muestra los servicios facturados a un teléfono, con resumen y descarga.

**Independent Test** (requiere US1, que guarda el teléfono): dos facturas con el mismo teléfono (escrito de dos formas) y una con otro teléfono; al buscar el primero salen solo las líneas de las dos primeras, con "N servicios en 2 facturas" y la suma correcta.

### Tests for User Story 2

- [X] T007 [P] [US2] Create backend/src/test/java/com/capilo/billing/ClientHistoryTest.java. It creates its own manager and businesses through the API, as InvoiceTest does, and covers:
  - CA-05: a search with "809-555-1234" and with "8095551234" returns the same rows, ordered newest invoice first and lines by position; each item has the fields of contracts/rest-api.md;
  - CA-06: `lineCount`, `invoiceCount` and `total` match the rows;
  - CA-08: an unknown phone gives 200 with 0 / 0 / 0 and empty `items`;
  - CA-09: phone "12" → 400 with `field` `phone`;
  - CA-10: an invoice with the same phone in another business of the same manager does not appear;
  - CA-13: no `phone` or `name`, or both blank → 400 "Escribe el teléfono o el nombre del cliente.";
  - CA-14: no session → 401; another manager or admin → 403;
  - edge case: invoices without a phone never match a phone search.

### Implementation for User Story 2

- [X] T008 [US2] Create backend/src/main/java/com/capilo/billing/ClientHistoryResource.java with `@Path("/businesses/{businessId}/client-history")` and a `GET` with `@QueryParam` `phone` and `name` (research §4, contracts/rest-api.md):
  - `guard.requireAccess(businessId)` first;
  - blank params count as absent; with neither present → 400 without `field`;
  - `phone` → `PhoneNumbers.normalize`, null → 400 with `field` `phone`;
  - one HQL query over `InvoiceLine` joined to its invoice, where `businessId` matches and, if present, `invoice.clientPhone = :phone`. Order by `issuedAt desc, number desc, position asc`;
  - map each line to the item record `HistoryItem(invoiceId, invoiceNumber, issuedAt, clientName, clientPhone, serviceName, price)`;
  - return `ClientHistory(lineCount, invoiceCount, total, items)`, where `invoiceCount` is the number of distinct `invoiceId` and `total` is the `BigDecimal` sum, 0 when empty.

  Leave a clear place for the `name` filter, which US3 adds.
- [X] T009 [P] [US2] In frontend/src/app/billing/invoice-api.service.ts, add the types `ClientHistory` and `HistoryItem` from contracts/rest-api.md, and `history(businessId, {phone?, name?})` calling `GET /api/businesses/{id}/client-history` with only the non-blank params.
- [X] T010 [US2] Create frontend/src/app/billing/client-history.page.ts (standalone, `businessId` input as in InvoicesPage), following contracts/rest-api.md → Rutas del frontend and research §5:
  - heading "Historial de clientes";
  - a form with "Teléfono del cliente" (`type="tel"`) and a "Buscar" submit button. US3 adds the name field;
  - client-side checks with the messages of CA-13 and CA-09, shown in the form;
  - server errors mapped by `field`;
  - summary "{lineCount} servicios en {invoiceCount} facturas · Total RD$ …", using singular "servicio" or "factura" when the count is 1;
  - rows as `table.desktop-only` (Fecha, N.º, Servicio, Precio, Cliente, Teléfono) plus `.mobile-only` cards. Missing name or phone shows "—". Date uses `dd/MM/yyyy h:mm a`, like InvoicesPage;
  - the invoice number is a button calling `InvoiceApiService.download(businessId, invoiceId)` (CA-07);
  - empty result: "No hay servicios facturados para esta búsqueda." (CA-08);
  - nothing is shown until the first search.
- [X] T011 [US2] Register the child route `historial` (ClientHistoryPage) under `gestion/:businessId` in frontend/src/app/app.routes.ts. In frontend/src/app/manager/manager-shell.component.ts, add the link "Historial de clientes" to the Facturación group after "Nueva factura" (RF-04).

**Checkpoint**: US2 funciona sola: quickstart, sección 2.

---

## Phase 5: User Story 3 - Filtrar el historial por nombre (Priority: P2)

**Goal**: buscar por nombre parcial, sin importar mayúsculas ni tildes, solo o junto con el teléfono.

**Independent Test**: facturas a "María Pérez" y "Mario Gómez"; "MARIA" trae solo a María, "mar" trae a los dos y "pérez" junto con el teléfono de María trae solo la intersección.

### Tests for User Story 3

- [X] T012 [US3] Add tests to backend/src/test/java/com/capilo/billing/ClientHistoryTest.java:
  - CA-11: "maria", "MARÍA" and "pérez" find "María Pérez", including an invoice without a phone; "mar" also finds "Mario Gómez";
  - "pena" does not find "Peña", and "peña" finds a client saved as "PEÑA" (research §3);
  - "%" and "_" are taken as literal characters;
  - CA-12: phone + name returns only the invoices that match both;
  - invoices without a client name never match a name search.

### Implementation for User Story 3

- [X] T013 [US3] In backend/src/main/java/com/capilo/billing/ClientHistoryResource.java, add the `name` filter as research §3 describes:
  - Java: trim, lowercase with `Locale.ROOT`, remove accents with NFD while keeping ñ, escape `\ % _`, then wrap in `%…%`;
  - HQL: `lower(function('translate', i.clientName, 'ÁÉÍÓÚÜÑáéíóúü', 'aeiouuñaeiouu')) like :name escape '\'`. If Hibernate rejects `function('translate', …)` inside `lower`, write that query as native SQL with the same parameters (research §3).

  Combine it with the phone filter with AND (RF-08), using the `Invoice.clientName` defined in data-model.md.
- [X] T014 [US3] In frontend/src/app/billing/client-history.page.ts, add the "Nombre del cliente" field to the form and send it with the phone. The CA-13 check now passes if either field is filled.

**Checkpoint**: todas las historias funcionan: quickstart, sección 3.

---

## Phase 6: Polish & Cross-Cutting Concerns

- [X] T015 [P] Update README.md: add the spec 007 row, a Historial de clientes bullet, and a note that the V6 migration only adds a nullable column.
- [X] T016 Run `./mvnw test` in backend/; everything must pass.
- [X] T017 Run `npx tsc --noEmit -p tsconfig.app.json` and `npx ng build` in frontend/; both must pass.
- [X] T018 Walk through quickstart.md sections 1 to 3 with headless Edge at 390 px and 1280 px, using the dev app on port 8080. Review screenshots of Nueva factura with the phone field, and of the history with results and with no results, in both sizes (Principio VI).
- [X] T019 Review the final code against the six principles of the constitution, and against RF-01 to RF-14 and CA-01 to CA-14 of spec.md.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Foundational (T001–T002)**: before every story.
- **US1 (T003–T006)**: depends only on Foundational.
- **US2 (T007–T011)**: depends on Foundational. Its tests create invoices with a phone, so it needs T004 (US1 backend).
- **US3 (T012–T014)**: depends on US2 (same resource and page).
- **Polish (T015–T019)**: after the stories.

### Within Each User Story

- Tests first; they must fail before the implementation.
- Backend before the screen that calls it.
- T004 and T008/T013 edit different files; T008 → T013 and T010 → T014 edit the same file, so they run in order.

### Parallel Opportunities

- US1: T005 in parallel with T003/T004.
- US2: T007 and T009 in parallel, then T008 and T010.
- Polish: T015 in parallel with T016/T017.

## Parallel Example: User Story 2

```text
Task: "T007 ClientHistoryTest (phone cases) in backend/src/test/java/com/capilo/billing/ClientHistoryTest.java"
Task: "T009 history() and types in frontend/src/app/billing/invoice-api.service.ts"
```

## Implementation Strategy

### MVP First

1. Foundational (T001–T002).
2. US1 (T003–T006): new invoices already save the phone, so history builds up from now on.
3. US2 (T007–T011): search by phone. **This is the minimum useful version** for the business.

### Incremental Delivery

- Then US3 (search by name), which also finds invoices from before this version.
- Each checkpoint can be shown in the app with its section of the quickstart.
