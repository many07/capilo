---

description: "Task list for 006-simple-invoicing"
---

# Tasks: Facturación simple

**Input**: Design documents from `specs/006-simple-invoicing/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/rest-api.md, quickstart.md

**Tests**: Incluidas para el backend. La spec no las pide de forma explícita, pero numerar, calcular
importes y conservar copias son reglas que se comprueban mejor por API. El texto del PDF se
comprueba con `PdfTextExtractor`. Se usa `@QuarkusTest`, como en las specs anteriores, todo en
`InvoiceTest`.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1–US3)
- Rutas de la app web: `backend/src/`, `frontend/src/`

---

## Phase 1: Setup (Shared Infrastructure)

- [X] T001 Add `com.github.librepdf:openpdf` **3.0.7** to backend/pom.xml. Do not use 4.x, which needs Java 25, and do not add its optional dependencies (research §1). Run `./mvnw -q compile` from `backend/`.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: tablas, entidades, recurso base y navegación que usan las tres historias.

- [X] T002 Create backend/src/main/resources/db/migration/V5__invoices.sql. It creates the tables `invoice` and `invoice_line`, with their columns, constraints and unique keys, and does not touch existing tables or data. Fields, all as defined in data-model.md:
  - `Invoice.id`, `Invoice.business`, `Invoice.number`, `Invoice.issuedAt`, `Invoice.clientName`;
  - `Invoice.businessName`, `Invoice.businessAddress`, `Invoice.businessRnc`;
  - `Invoice.subtotal`, `Invoice.itbis`, `Invoice.total`;
  - `InvoiceLine.id`, `InvoiceLine.invoice`, `InvoiceLine.position`, `InvoiceLine.serviceName`, `InvoiceLine.price`.
- [X] T003 [P] Create backend/src/main/java/com/capilo/billing/Invoice.java as a Panache entity mapped to `invoice`. It covers every `Invoice.*` field of data-model.md, with `BigDecimal` amounts and a `LocalDateTime` `issuedAt`. Add:
  - `@OneToMany(mappedBy = "invoice") @OrderBy("position") List<InvoiceLine> lines`;
  - `static int nextNumber(Long businessId)`, which returns `coalesce(max(number), 0) + 1` for that business (research §2);
  - `static List<Invoice> listFor(Long businessId)`, ordered by `number desc`.
- [X] T004 [P] Create backend/src/main/java/com/capilo/billing/InvoiceLine.java as a Panache entity mapped to `invoice_line`, with fields as in data-model.md → `InvoiceLine.invoice`, `InvoiceLine.position`, `InvoiceLine.serviceName`, `InvoiceLine.price`.
- [X] T005 Create backend/src/main/java/com/capilo/billing/InvoiceResource.java:
  - `@Path("/businesses/{businessId}/invoices")`;
  - inject `BusinessAccessGuard` and `AvailabilityService`;
  - every method starts with `guard.requireAccess(businessId)`, which gives 401 without a session and 403 for another account or the admin (contracts/rest-api.md; CA-15).

  Do not add any endpoint yet: each story adds its own.
- [X] T006 [P] Create frontend/src/app/billing/invoice-api.service.ts (`providedIn: 'root'`), with the types `InvoiceSummary` and `NewInvoice {clientName, lines: {serviceId, price}[]}` from contracts/rest-api.md, and with:
  - `list(businessId)`;
  - `create(businessId, input)`;
  - `download(businessId, invoiceId)`: GET of the PDF with `observe: 'response'` and `responseType: 'blob'`; take the file name from the `Content-Disposition` header (the server is the only source of the name, contracts/rest-api.md), falling back to `factura.pdf`; then `URL.createObjectURL`, a temporary `<a download>`, a click, and `revokeObjectURL` (research §6).
- [X] T007 [P] Create frontend/src/app/billing/invoices.page.ts (standalone): heading "Facturas" and a "Nueva factura" link to `facturas/nueva`. US3 adds the list.
- [X] T008 Register the child route `facturas` (InvoicesPage) under `gestion/:businessId` in frontend/src/app/app.routes.ts. The route `facturas/nueva` is registered in T013. In frontend/src/app/manager/manager-shell.component.ts, add the tab `{ path: 'facturas', label: 'Facturas' }` after "Cupo" (contracts/rest-api.md → Rutas del frontend; RF-01).

**Checkpoint**: la app arranca, V5 se aplica y la pestaña Facturas abre.

---

## Phase 3: User Story 1 - Armar una factura con los servicios del negocio (Priority: P1) 🎯 MVP

**Goal**: La pantalla "Nueva factura" permite agregar servicios activos, escribir o cambiar precios y ver subtotal, ITBIS y total al momento. El servidor valida y guarda con las mismas reglas y la misma fórmula.

**Independent Test**: quickstart.md → recorrido 1 (CA-01 a CA-07).

### Tests for User Story 1 ⚠️

- [X] T009 [US1] Create backend/src/test/java/com/capilo/billing/InvoiceTest.java. Use `TestData` and `PhoneAccounts` to log in a manager and create a business, as in `BusinessCreationTest`. Tests:
  - `POST /api/businesses/{id}/invoices` with two default services at 500 and 1000 returns 201 with `total` 1500.00, `subtotal` 1271.19 and `itbis` 228.81 (CA-05).
  - Further amount checks: `subtotal + itbis == total` for a few totals (0, 0.01, 99.99, 1234.56), and a line at 0 is allowed (SC-002; edge case "Precio 0").
  - After invoicing a service whose price is set to 700 and another without a price, `GET /services` still shows the old prices (CA-04).
  - The same `serviceId` twice gives two lines and is counted twice in the total (CA-06).
  - Each of these returns 400 with `field` `lines[0].price`: a missing price (CA-03), a price of -1, 10.555 or 100000000 (CA-07).
  - Empty `lines` and 101 lines each return 400 with `field` `lines`. A `clientName` of 121 characters returns 400 with `field` `clientName`. In all three cases nothing is saved (CA-10).
  - An inactive service, a service of another business and an unknown id each return 409 with `field` `lines` (research §5).

### Implementation for User Story 1

- [X] T010 [US1] Add `POST` to backend/src/main/java/com/capilo/billing/InvoiceResource.java, as `@Transactional`, with request and response records as in contracts/rest-api.md. Steps:
  1. Validate:
     - `lines` holds 1 to 100 entries;
     - for each line `i`, a missing price gives 400 "Escribe el precio de este servicio." on `lines[i].price`; any other price goes through `ServiceResource.checkPrice("lines[" + i + "].price", price)` (data-model.md → `InvoiceLine.price`);
     - `clientName` is trimmed and an empty value becomes null (data-model.md → `Invoice.clientName`).
  2. Call `availability.lockBusiness(businessId)`.
  3. For each line, look up the service among the **active** services of this business. If it is missing, return 409 `BusinessRule(message, "lines")`. Copy its name (data-model.md → `InvoiceLine.serviceName`, `InvoiceLine.position`).
  4. Compute the amounts (data-model.md → `Invoice.total`, `Invoice.subtotal`, `Invoice.itbis`; research §3):
     - `total` = sum of the line prices;
     - `subtotal` = `total.divide(1.18, 2, HALF_UP)`;
     - `itbis` = `total - subtotal`.
  5. Set the number to `Invoice.nextNumber(businessId)` (data-model.md → `Invoice.number`).
  6. Copy the business fields (data-model.md → `Invoice.business`, `Invoice.businessName`, `Invoice.businessAddress`, `Invoice.businessRnc`).
  7. Set `issuedAt` to `LocalDateTime.now(PlatformClock.zone())` (data-model.md → `Invoice.issuedAt`).
  8. Persist the invoice and its lines, and return 201 with `Location` and the summary.
- [X] T011 [US1] Run the US1 tests with `./mvnw test -Dtest=InvoiceTest` from `backend/`. They pass.
- [X] T012 [P] [US1] Add `itbisBreakdown(totalCents: number)` to frontend/src/app/billing/invoice-api.service.ts. It returns `{subtotalCents, itbisCents}`, where:
  - `subtotalCents = Math.floor((totalCents * 100 + 59) / 118)`;
  - `itbisCents = totalCents - subtotalCents` (research §3).
- [X] T013 [US1] Create frontend/src/app/billing/new-invoice.page.ts (standalone, signals) and register it as the child route `facturas/nueva` under `gestion/:businessId` in frontend/src/app/app.routes.ts:
  - Load the active services with `ManagerApiService.services(businessId)`. With none, show an `app-message` with a link to `../servicios` (edge case).
  - Optional "Cliente" input, `maxlength` 120.
  - A service selector and an "Agregar" button. Each line starts with the service price, or empty when it has none; the price input takes decimals, and each line has a "Quitar" button (CA-01, CA-02, CA-03, CA-06).
  - A per-line message for an empty price, a negative price, more than 2 decimals or more than 99,999,999.99 (CA-07).
  - Live totals from `itbisBreakdown`, formatted as `RD$ 1,500.00` with the `currency` pipe, as in services.page.ts, plus "Los precios incluyen ITBIS." (CA-05).
  - "Generar factura" is disabled while the invoice is invalid or has no lines (CA-10). "Cancelar" goes back to `../`.
  - On a 400 or 409 from the server, show its message next to the matching line or field.
  - At 390 px, lines stack: name above, price and "Quitar" below (Principio VI).
- [X] T014 [US1] Run `npx tsc -p tsconfig.app.json --noEmit` from `frontend/`.

**Checkpoint**: US1 completa; recorrido 1 del quickstart (la factura se guarda; la descarga llega en US2).

---

## Phase 4: User Story 2 - Generar y descargar la factura (Priority: P1)

**Goal**: "Generar factura" guarda la factura con el número siguiente y descarga su PDF.

**Independent Test**: quickstart.md → recorrido 2 (CA-08 a CA-11).

### Tests for User Story 2 ⚠️

- [X] T015 [US2] Add to backend/src/test/java/com/capilo/billing/InvoiceTest.java:
  - The first invoice of a new business is number 1 and the next one is 2 (CA-08, RF-07).
  - `GET .../invoices/{id}/pdf` returns 200 with `application/pdf` and `Content-Disposition` `attachment; filename="factura-{slug}-1.pdf"`. Its text, read with `org.openpdf.text.pdf.PdfReader` and `org.openpdf.text.pdf.parser.PdfTextExtractor`, contains (CA-09):
    - "Factura N.º 1";
    - the business name, address and "RNC …" when it has one;
    - "Cliente: …" when a client name was given, and no "Cliente" line otherwise;
    - each service name with its price formatted as `RD$ 1,000.00`;
    - the subtotal, "ITBIS (18 %)" and the total;
    - "Los precios incluyen ITBIS." and "Documento sin valor fiscal".
  - Ten parallel `POST`s to the same business, run with an `ExecutorService` and separate REST Assured calls that share the session cookie, produce the numbers 1..10 with no repeats and no gaps (CA-11, SC-003).
  - The PDF of an invoice of another business, requested through this business id, returns 404.

### Implementation for User Story 2

- [X] T016 [P] [US2] Create backend/src/main/java/com/capilo/billing/InvoicePdf.java (`@ApplicationScoped`, `byte[] render(Invoice invoice)`). It uses OpenPDF (`org.openpdf.text.*`), letter size and Helvetica, and builds the content of research §1 in that order.
  - It reads only the saved fields: data-model.md → `Invoice.number`, `Invoice.issuedAt`, `Invoice.businessName`, `Invoice.businessAddress`, `Invoice.businessRnc`, `Invoice.clientName`, `Invoice.subtotal`, `Invoice.itbis`, `Invoice.total`, `InvoiceLine.serviceName`, `InvoiceLine.price`.
  - It formats dates with `DateTimeFormatter.ofPattern("dd/MM/yyyy h:mm a", Locale.forLanguageTag("es-DO"))` ("12/12/2026 10:15 a. m.", the same text as the list) and amounts with `RD$ #,##0.00` (US symbols).
- [X] T017 [US2] Add `GET {invoiceId}/pdf` to backend/src/main/java/com/capilo/billing/InvoiceResource.java:
  - load the invoice and check that it belongs to `businessId`, otherwise return 404 "La factura no existe.";
  - return `InvoicePdf.render` as `application/pdf` with `Content-Disposition: attachment; filename="factura-{slug}-{number}.pdf"` (contracts/rest-api.md).
- [X] T018 [US2] In frontend/src/app/billing/new-invoice.page.ts, make "Generar factura" do the following:
  1. call `create`;
  2. call `download(businessId, id)`;
  3. navigate to `../` with the message "Factura N.º {n} generada" (research §6).

  Disable the button while it is working, so it cannot be pressed twice.
- [X] T019 [US2] Run `./mvnw test -Dtest=InvoiceTest` from `backend/` and `npx tsc -p tsconfig.app.json --noEmit` from `frontend/`.

**Checkpoint**: US1 + US2 completas; recorrido 2 del quickstart. El PDF se abre en celular y escritorio.

---

## Phase 5: User Story 3 - Ver las facturas del negocio y volver a descargarlas (Priority: P2)

**Goal**: Lista de facturas del negocio, de la más reciente a la más antigua, con "Descargar".

**Independent Test**: quickstart.md → recorrido 3 (CA-12 a CA-15).

### Tests for User Story 3 ⚠️

- [X] T020 [US3] Add to backend/src/test/java/com/capilo/billing/InvoiceTest.java:
  - `GET /api/businesses/{id}/invoices` returns the invoices with `number` descending and `id`, `number`, `issuedAt`, `clientName` and `total` (CA-12).
  - After renaming a service and changing its price through the API, and changing the business address directly in the database (the app has no screen for it; RF-08), the PDF of an earlier invoice has exactly the same extracted text as before (CA-13, SC-004).
  - Two businesses of the same manager each list only their own invoices, and each is numbered from 1 (CA-14).
  - The list and the PDF return 401 without a session, and 403 for another manager and for the admin (CA-15).

### Implementation for User Story 3

- [X] T021 [US3] Add `GET` (list) to backend/src/main/java/com/capilo/billing/InvoiceResource.java. It uses `Invoice.listFor(businessId)` and maps each invoice to `InvoiceSummary` as in contracts/rest-api.md.
- [X] T022 [US3] In frontend/src/app/billing/invoices.page.ts:
  - Load `list(businessId)` and show the columns N.º, Fecha (`date: 'dd/MM/yyyy h:mm a'` with the app's `es-DO` locale, the same text as the PDF), Cliente ("—" when empty), Total (`RD$`) and a "Descargar" button that calls `download(...)` (CA-12, CA-13).
  - With no invoices, show the empty state "Aún no has generado facturas.".
  - Show the "Factura N.º {n} generada" message passed from new-invoice.page.ts.
  - At 390 px, the table turns into stacked cards, as other manager lists do (Principio VI).
- [X] T023 [US3] Run `./mvnw test -Dtest=InvoiceTest` from `backend/` and `npx tsc -p tsconfig.app.json --noEmit` from `frontend/`.

**Checkpoint**: las tres historias completas; recorrido 3 del quickstart.

---

## Phase 6: Polish & Cross-Cutting Concerns

- [X] T024 [P] Update README.md:
  - add a spec 006 row;
  - say that each business has Facturas: simple invoices with 18 % ITBIS included, "Documento sin valor fiscal", downloaded as a PDF;
  - say that V5 only adds tables.
- [X] T025 Run `./mvnw test` from `backend/` and `npx ng build` from `frontend/`. Everything must pass.
### Cambio: menú lateral en la gestión del negocio (pedido del 2026-12-12)

- [X] T027 Move the billing screens and API service from `frontend/src/app/manager/` to frontend/src/app/billing/; keep their routes as children `facturas` and `facturas/nueva` of `gestion/:businessId` in frontend/src/app/app.routes.ts (spec.md → RF-01, Clarifications).
- [X] T028 In frontend/src/app/manager/manager-shell.component.ts, replace the top tabs with a navigation sidebar on the left: the business selector (or name) and the groups Gestión (Agenda, Reserva manual, Servicios, Horarios, Bloqueos, Cupo) and Facturación (Facturas, Nueva factura). Under 768 px it is hidden and opens over the page with "☰ Menú". Styles in frontend/src/styles.css; remove the unused `.tabs` styles.
- [X] T029 Update the links of frontend/src/app/billing/invoices.page.ts and frontend/src/app/billing/new-invoice.page.ts to `/gestion/:businessId/facturas` and `/gestion/:businessId/facturas/nueva`; run `npx tsc -p tsconfig.app.json --noEmit` and `npx ng build`.

- [X] T026 Run the quickstart.md walkthroughs 1 to 3 in the app at 390 px and on desktop: open the downloaded PDFs and fix whatever does not match. Check that existing data (Salón Ana, its services and its schedule) did not change after V5.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (T001)** → **Foundational (T002–T008)** → stories.
- T002 before T003 and T004, which run together. T003 and T004 before T005. T006 and T007 run together, and T008 depends on T007.
- **US1 (Phase 3)**: T009 (fails until T010) → T010 → T011. T012 → T013 → T014.
- **US2 (Phase 4)**: needs the POST from US1. T016 → T017. T018 needs T013.
- **US3 (Phase 5)**: needs saved invoices from US1 and the PDF endpoint from US2 for "Descargar". T021 → T022.
- **Polish**: after the three stories.

### Parallel Opportunities

- T003 ∥ T004; T006 ∥ T007 (frontend) alongside the backend entities.
- In US1: backend (T009–T011) ∥ frontend (T012–T014).
- In US2: T016 (PDF) ∥ T018 (frontend button).
- T024 ∥ T025.

---

## Parallel Example: User Story 1

```text
Task: "T010 POST /invoices in InvoiceResource.java"
Task: "T012 itbisBreakdown in invoice-api.service.ts"
```

## Parallel Example: User Story 2

```text
Task: "T016 InvoicePdf.java"
Task: "T018 Generar factura → create + download in new-invoice.page.ts"
```

---

## Implementation Strategy

### MVP First (US1)

1. Setup + Foundational.
2. US1: build the invoice and save it with its number and amounts.
3. **Stop and validate**: quickstart.md, walkthrough 1.

### Incremental Delivery

1. US2: the PDF and its download. This is the first version the person can actually use.
2. US3: list and download again.
3. Polish: README, full build and walkthroughs at 390 px and on desktop.

### Notes

- Do not commit unless the user asks.
- V5 only creates tables: existing data stays as it is.
- Invoices are never updated or deleted: add no PUT or DELETE (RF-08, Principio III).
