package com.capilo.billing;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.capilo.TestData;
import com.capilo.auth.AppUser;
import com.capilo.business.Business;
import com.capilo.catalog.ServiceOffering;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

/** Spec 006 — simple invoices: build (US1), generate and download (US2), list (US3). */
@QuarkusTest
class InvoiceTest {

    /** A manager with one business and services; ids are read back from the database. */
    record Salon(String session, long userId, long businessId, String slug, long corte, long tinte, long inactive) {
    }

    private static Salon newSalon(String name) {
        String email = TestData.uniqueEmail("factura");
        long[] ids = QuarkusTransaction.requiringNew().call(() -> {
            AppUser user = TestData.user(email, AppUser.ROLE_MANAGER);
            Business business = TestData.business(name, 1);
            business.rnc = "131234567";
            TestData.grant(business, user);
            ServiceOffering corte = TestData.service(business, "Corte", 30);
            ServiceOffering tinte = TestData.service(business, "Tinte", 90);
            tinte.price = null;
            ServiceOffering inactive = TestData.service(business, "Retirado", 30);
            inactive.active = false;
            return new long[] {user.id, business.id, corte.id, tinte.id, inactive.id};
        });
        String slug = QuarkusTransaction.requiringNew().call(() -> Business.<Business>findById(ids[1]).slug);
        return new Salon(TestData.login(email), ids[0], ids[1], slug, ids[2], ids[3], ids[4]);
    }

    private static Map<String, Object> line(Long serviceId, Object price) {
        Map<String, Object> line = new HashMap<>();
        line.put("serviceId", serviceId);
        line.put("price", price);
        return line;
    }

    private static Map<String, Object> invoice(String clientName, List<Map<String, Object>> lines) {
        Map<String, Object> body = new HashMap<>();
        body.put("clientName", clientName);
        body.put("lines", lines);
        return body;
    }

    private static Response post(Salon salon, Map<String, Object> body) {
        return post(salon.session(), salon.businessId(), body);
    }

    private static Response post(String session, long businessId, Map<String, Object> body) {
        return given().cookie(TestData.SESSION_COOKIE, session).contentType(ContentType.JSON).body(body)
                .post("/api/businesses/" + businessId + "/invoices");
    }

    private static Response pdf(String session, long businessId, long invoiceId) {
        return given().cookie(TestData.SESSION_COOKIE, session)
                .get("/api/businesses/" + businessId + "/invoices/" + invoiceId + "/pdf");
    }

    private static String pdfText(Salon salon, long invoiceId) throws Exception {
        Response response = pdf(salon.session(), salon.businessId(), invoiceId);
        response.then().statusCode(200).contentType("application/pdf");
        PdfReader reader = new PdfReader(response.asByteArray());
        try {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                text.append(extractor.getTextFromPage(page)).append('\n');
            }
            return text.toString();
        } finally {
            reader.close();
        }
    }

    private static long invoiceCount(long businessId) {
        return QuarkusTransaction.requiringNew().call(() -> Invoice.count("businessId", businessId));
    }

    // ---------- US1: build the invoice ----------

    @Test
    void totalsSplitTheIncludedItbis_CA05() {
        Salon salon = newSalon("Salón Totales");
        post(salon, invoice(null, List.of(line(salon.corte(), 500), line(salon.tinte(), 1000))))
                .then().statusCode(201)
                .body("number", equalTo(1))
                .body("total", equalTo(1500.00f))
                .body("subtotal", equalTo(1271.19f))
                .body("itbis", equalTo(228.81f))
                .body("clientName", nullValue());
    }

    @Test
    void subtotalPlusItbisAlwaysAddsUpToTheTotal_SC002() {
        for (String total : List.of("0.00", "0.01", "99.99", "1234.56", "9999999999.00")) {
            BigDecimal t = new BigDecimal(total);
            BigDecimal subtotal = InvoiceResource.subtotalOf(t);
            assertEquals(2, subtotal.scale());
            assertEquals(0, subtotal.add(t.subtract(subtotal)).compareTo(t), total);
        }
        Salon salon = newSalon("Salón Cortesía");
        post(salon, invoice(null, List.of(line(salon.corte(), 0))))
                .then().statusCode(201).body("total", equalTo(0f)).body("itbis", equalTo(0f));
    }

    @Test
    void invoicePricesDoNotChangeTheServices_CA04() {
        Salon salon = newSalon("Salón Precios");
        post(salon, invoice("María", List.of(line(salon.corte(), 700), line(salon.tinte(), 1000))))
                .then().statusCode(201);
        given().cookie(TestData.SESSION_COOKIE, salon.session())
                .get("/api/businesses/" + salon.businessId() + "/services").then().statusCode(200)
                .body("find { it.name == 'Corte' }.price", equalTo(500.00f))
                .body("find { it.name == 'Tinte' }.price", nullValue());
    }

    @Test
    void theSameServiceCanBeAddedTwice_CA06() {
        Salon salon = newSalon("Salón Doble");
        long id = ((Number) post(salon, invoice(null, List.of(line(salon.corte(), 500), line(salon.corte(), 500))))
                .then().statusCode(201).body("total", equalTo(1000.00f)).extract().path("id")).longValue();
        List<String> names = QuarkusTransaction.requiringNew().call(() ->
                Invoice.<Invoice>findById(id).lines.stream().map(l -> l.serviceName).toList());
        assertEquals(List.of("Corte", "Corte"), names);
    }

    @Test
    void missingOrInvalidPricesAreRejected_CA03_CA07() {
        Salon salon = newSalon("Salón Validación");
        for (Object price : new Object[] {null, -1, 10.555, 100000000}) {
            post(salon, invoice(null, List.of(line(salon.tinte(), price))))
                    .then().statusCode(400).body("field", equalTo("lines[0].price"));
        }
        post(salon, invoice(null, List.of(line(salon.corte(), 500), line(salon.tinte(), null))))
                .then().statusCode(400).body("field", equalTo("lines[1].price"))
                .body("message", equalTo("Escribe el precio de este servicio."));
        assertEquals(0, invoiceCount(salon.businessId()));
    }

    @Test
    void emptyTooLongOrBadClientNameSavesNothing_CA10() {
        Salon salon = newSalon("Salón Vacío");
        post(salon, invoice(null, List.of())).then().statusCode(400).body("field", equalTo("lines"));
        List<Map<String, Object>> many = new ArrayList<>();
        IntStream.range(0, 101).forEach(i -> many.add(line(salon.corte(), 1)));
        post(salon, invoice(null, many)).then().statusCode(400).body("field", equalTo("lines"));
        post(salon, invoice("x".repeat(121), List.of(line(salon.corte(), 500))))
                .then().statusCode(400).body("field", equalTo("clientName"));
        assertEquals(0, invoiceCount(salon.businessId()));
    }

    @Test
    void onlyActiveServicesOfTheBusinessCanBeInvoiced_RF02() {
        Salon salon = newSalon("Salón Activos");
        Salon other = newSalon("Salón Ajeno");
        for (Long serviceId : new Long[] {salon.inactive(), other.corte(), 999_999_999L}) {
            post(salon, invoice(null, List.of(line(serviceId, 500))))
                    .then().statusCode(409).body("field", equalTo("lines"));
        }
        assertEquals(0, invoiceCount(salon.businessId()));
    }

    // ---------- US2: generate and download ----------

    @Test
    void numbersStartAtOneAndThePdfHasEverything_CA08_CA09() throws Exception {
        Salon salon = newSalon("Salón Ana");
        long first = ((Number) post(salon, invoice("  María Gómez ", List.of(line(salon.corte(), 500), line(salon.tinte(), 1000))))
                .then().statusCode(201).body("number", equalTo(1)).body("clientName", equalTo("María Gómez"))
                .extract().path("id")).longValue();
        long second = ((Number) post(salon, invoice("", List.of(line(salon.corte(), 500))))
                .then().statusCode(201).body("number", equalTo(2)).body("clientName", nullValue())
                .extract().path("id")).longValue();

        pdf(salon.session(), salon.businessId(), first).then().statusCode(200)
                .header("Content-Disposition", equalTo("attachment; filename=\"factura-" + salon.slug() + "-1.pdf\""));
        String text = pdfText(salon, first);
        for (String expected : List.of("Factura N.º 1", "Salón Ana", "Calle de Prueba 1, Santo Domingo",
                "RNC 131234567", "Cliente: María Gómez", "Corte", "RD$ 500.00", "Tinte", "RD$ 1,000.00",
                "Subtotal sin ITBIS", "RD$ 1,271.19", "ITBIS (18 %)", "RD$ 228.81", "Total", "RD$ 1,500.00",
                "Los precios incluyen ITBIS.", "Documento sin valor fiscal")) {
            assertTrue(text.contains(expected), "PDF lacks: " + expected + "\n" + text);
        }
        assertFalse(pdfText(salon, second).contains("Cliente"));
    }

    @Test
    void concurrentInvoicesGetConsecutiveNumbers_CA11() throws Exception {
        Salon salon = newSalon("Salón Concurrente");
        int count = 10;
        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            calls.add(() -> post(salon, invoice(null, List.of(line(salon.corte(), 500))))
                    .then().statusCode(201).extract().path("number"));
        }
        ExecutorService pool = Executors.newFixedThreadPool(count);
        try {
            List<Integer> numbers = new ArrayList<>();
            for (Future<Integer> f : pool.invokeAll(calls)) {
                numbers.add(f.get());
            }
            numbers.sort(Integer::compareTo);
            assertEquals(IntStream.rangeClosed(1, count).boxed().toList(), numbers);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void anInvoiceOfAnotherBusinessIsNotFound() {
        Salon salon = newSalon("Salón Uno");
        Salon other = newSalon("Salón Dos");
        long foreign = ((Number) post(other, invoice(null, List.of(line(other.corte(), 500))))
                .then().statusCode(201).extract().path("id")).longValue();
        pdf(salon.session(), salon.businessId(), foreign).then().statusCode(404)
                .body("message", equalTo("La factura no existe."));
    }

    // ---------- US3: list and download again ----------

    @Test
    void listShowsNewestFirst_CA12() {
        Salon salon = newSalon("Salón Lista");
        post(salon, invoice("María", List.of(line(salon.corte(), 500)))).then().statusCode(201);
        post(salon, invoice(null, List.of(line(salon.corte(), 800)))).then().statusCode(201);
        given().cookie(TestData.SESSION_COOKIE, salon.session())
                .get("/api/businesses/" + salon.businessId() + "/invoices").then().statusCode(200)
                .body("$", hasSize(2))
                .body("number", contains(2, 1))
                .body("clientName", contains(null, "María"))
                .body("total", contains(800.00f, 500.00f))
                .body("[0].issuedAt", org.hamcrest.Matchers.notNullValue());
    }

    @Test
    void downloadingAgainGivesTheSameContentAfterChanges_CA13_SC004() throws Exception {
        Salon salon = newSalon("Salón Copias");
        long id = ((Number) post(salon, invoice("Luisa", List.of(line(salon.corte(), 500))))
                .then().statusCode(201).extract().path("id")).longValue();
        String before = pdfText(salon, id);

        Map<String, Object> rename = new HashMap<>();
        rename.put("name", "Corte dama");
        rename.put("durationMinutes", 30);
        rename.put("price", 700);
        given().cookie(TestData.SESSION_COOKIE, salon.session()).contentType(ContentType.JSON).body(rename)
                .put("/api/businesses/" + salon.businessId() + "/services/" + salon.corte()).then().statusCode(200);
        // The app has no screen to edit the business, so change it directly (RF-08).
        QuarkusTransaction.requiringNew().run(() -> {
            Business business = Business.findById(salon.businessId());
            business.name = "Otro nombre";
            business.address = "Otra dirección";
            business.rnc = null;
        });

        assertEquals(before, pdfText(salon, id));
        assertTrue(before.contains("Corte") && !before.contains("Corte dama"));
    }

    @Test
    void eachBusinessListsAndNumbersItsOwnInvoices_CA14() {
        Salon salon = newSalon("Salón A");
        long second = QuarkusTransaction.requiringNew().call(() -> {
            Business b = TestData.business("Salón B", 1);
            TestData.grant(b, AppUser.findById(salon.userId()));
            return b.id;
        });
        long serviceB = QuarkusTransaction.requiringNew().call(() ->
                TestData.service(Business.findById(second), "Corte B", 30).id);

        post(salon, invoice(null, List.of(line(salon.corte(), 500)))).then().statusCode(201).body("number", equalTo(1));
        post(salon, invoice(null, List.of(line(salon.corte(), 500)))).then().statusCode(201).body("number", equalTo(2));
        post(salon.session(), second, invoice(null, List.of(line(serviceB, 300))))
                .then().statusCode(201).body("number", equalTo(1));

        given().cookie(TestData.SESSION_COOKIE, salon.session()).get("/api/businesses/" + second + "/invoices")
                .then().statusCode(200).body("$", hasSize(1)).body("total", contains(300.00f));
        given().cookie(TestData.SESSION_COOKIE, salon.session()).get("/api/businesses/" + salon.businessId() + "/invoices")
                .then().statusCode(200).body("$", hasSize(2));
    }

    @Test
    void outsidersCannotSeeOrDownload_CA15() {
        Salon salon = newSalon("Salón Privado");
        long id = ((Number) post(salon, invoice(null, List.of(line(salon.corte(), 500))))
                .then().statusCode(201).extract().path("id")).longValue();
        String list = "/api/businesses/" + salon.businessId() + "/invoices";
        String file = list + "/" + id + "/pdf";

        given().get(list).then().statusCode(401);
        given().get(file).then().statusCode(401);
        post(newSalon("Salón Intruso").session(), salon.businessId(), invoice(null, List.of(line(salon.corte(), 1))))
                .then().statusCode(403);

        String intruder = newSalon("Salón Otro").session();
        String adminEmail = TestData.uniqueEmail("admin");
        QuarkusTransaction.requiringNew().run(() -> TestData.user(adminEmail, AppUser.ROLE_ADMIN));
        String admin = TestData.login(adminEmail);
        for (String session : List.of(intruder, admin)) {
            given().cookie(TestData.SESSION_COOKIE, session).get(list).then().statusCode(403);
            given().cookie(TestData.SESSION_COOKIE, session).get(file).then().statusCode(403);
        }
    }

    // ---------- Spec 007, US1: client phone on the invoice ----------

    private static Map<String, Object> withPhone(Map<String, Object> body, String phone) {
        body.put("clientPhone", phone);
        return body;
    }

    @Test
    void thePhoneIsSavedWithoutSeparatorsAndIsNotPrinted_007_CA02_RF03() throws Exception {
        Salon salon = newSalon("Salón Teléfono");
        long id = ((Number) post(salon, withPhone(invoice("María Pérez", List.of(line(salon.corte(), 500))), "809-555-1234"))
                .then().statusCode(201).body("clientPhone", equalTo("8095551234"))
                .extract().path("id")).longValue();
        assertEquals("8095551234", QuarkusTransaction.requiringNew().call(() -> Invoice.<Invoice>findById(id).clientPhone));
        String text = pdfText(salon, id);
        assertFalse(text.contains("8095551234"));
        assertFalse(text.contains("809-555-1234"));
    }

    @Test
    void anInvalidPhoneSavesNothingAndUsesNoNumber_007_CA03() {
        Salon salon = newSalon("Salón Teléfono Malo");
        for (String bad : List.of("abc123", "12", "1234567890123456")) {
            post(salon, withPhone(invoice(null, List.of(line(salon.corte(), 500))), bad))
                    .then().statusCode(400).body("field", equalTo("clientPhone"))
                    .body("message", equalTo("Ingresa un número de teléfono válido (de 7 a 15 dígitos)."));
        }
        assertEquals(0, invoiceCount(salon.businessId()));
        post(salon, withPhone(invoice(null, List.of(line(salon.corte(), 500))), "+18095551234"))
                .then().statusCode(201).body("number", equalTo(1)).body("clientPhone", equalTo("+18095551234"));
    }

    @Test
    void aBlankPhoneIsSavedAsNoPhone_007_CA04() {
        Salon salon = newSalon("Salón Sin Teléfono");
        post(salon, invoice(null, List.of(line(salon.corte(), 500))))
                .then().statusCode(201).body("clientPhone", nullValue());
        for (String blank : List.of("", "   ")) {
            post(salon, withPhone(invoice(null, List.of(line(salon.corte(), 500))), blank))
                    .then().statusCode(201).body("clientPhone", nullValue());
        }
    }
}
