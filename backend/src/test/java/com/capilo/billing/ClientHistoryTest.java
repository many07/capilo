package com.capilo.billing;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

import com.capilo.TestData;
import com.capilo.auth.AppUser;
import com.capilo.business.Business;
import com.capilo.catalog.ServiceOffering;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Spec 007 — a client's service history from the invoices: by phone (US2) and by name (US3). */
@QuarkusTest
class ClientHistoryTest {

    private static final String PHONE_ERROR = "Ingresa un número de teléfono válido (de 7 a 15 dígitos).";

    /** A manager with one business and two services (Corte, Tinte); ids read back from the database. */
    record Salon(String session, long userId, long businessId, long corte, long tinte) {
    }

    private static Salon newSalon(String name) {
        String email = TestData.uniqueEmail("historial");
        long[] ids = QuarkusTransaction.requiringNew().call(() -> {
            AppUser user = TestData.user(email, AppUser.ROLE_MANAGER);
            Business business = TestData.business(name, 1);
            TestData.grant(business, user);
            ServiceOffering corte = TestData.service(business, "Corte", 30);
            ServiceOffering tinte = TestData.service(business, "Tinte", 90);
            return new long[] {user.id, business.id, corte.id, tinte.id};
        });
        return new Salon(TestData.login(email), ids[0], ids[1], ids[2], ids[3]);
    }

    /** A second business for the same manager. */
    private static Salon otherBusinessOf(Salon salon, String name) {
        long[] ids = QuarkusTransaction.requiringNew().call(() -> {
            Business business = TestData.business(name, 1);
            AppUser user = AppUser.findById(salon.userId());
            TestData.grant(business, user);
            ServiceOffering corte = TestData.service(business, "Corte", 30);
            return new long[] {business.id, corte.id};
        });
        return new Salon(salon.session(), salon.userId(), ids[0], ids[1], ids[1]);
    }

    /** Generates an invoice through the API; each price adds one line. Returns its id. */
    private static long invoice(Salon salon, String name, String phone, long serviceId, Object... prices) {
        List<Map<String, Object>> lines = new ArrayList<>();
        for (Object price : prices) {
            Map<String, Object> line = new HashMap<>();
            line.put("serviceId", serviceId);
            line.put("price", price);
            lines.add(line);
        }
        Map<String, Object> body = new HashMap<>();
        body.put("clientName", name);
        body.put("clientPhone", phone);
        body.put("lines", lines);
        return ((Number) given().cookie(TestData.SESSION_COOKIE, salon.session()).contentType(ContentType.JSON)
                .body(body).post("/api/businesses/" + salon.businessId() + "/invoices")
                .then().statusCode(201).extract().path("id")).longValue();
    }

    private static ValidatableResponse history(String session, long businessId, String phone, String name) {
        RequestSpecification request = given();
        if (session != null) {
            request = request.cookie(TestData.SESSION_COOKIE, session);
        }
        if (phone != null) {
            request = request.queryParam("phone", phone);
        }
        if (name != null) {
            request = request.queryParam("name", name);
        }
        return request.get("/api/businesses/" + businessId + "/client-history").then();
    }

    private static ValidatableResponse history(Salon salon, String phone, String name) {
        return history(salon.session(), salon.businessId(), phone, name);
    }

    // ---------- US2: by phone ----------

    @Test
    void findsEveryServiceOfThePhoneNewestFirst_CA05_CA06() {
        Salon salon = newSalon("Salón Historial");
        long first = invoice(salon, "María", "8095551234", salon.corte(), 500);
        invoice(salon, "Mario Gómez", "8295550000", salon.corte(), 400);
        long second = invoice(salon, "María Pérez", "809-555-1234", salon.tinte(), 1300, 450.5);
        invoice(salon, "María Pérez", null, salon.tinte(), 999);

        for (String phone : List.of("809-555-1234", "8095551234", " (809) 555.1234 ")) {
            history(salon, phone, null).statusCode(200)
                    .body("lineCount", equalTo(3))
                    .body("invoiceCount", equalTo(2))
                    .body("total", equalTo(2250.50f))
                    .body("items.invoiceId", contains((int) second, (int) second, (int) first))
                    .body("items.price", contains(1300.00f, 450.50f, 500.00f))
                    .body("items.serviceName", contains("Tinte", "Tinte", "Corte"))
                    .body("items.clientName", contains("María Pérez", "María Pérez", "María"))
                    .body("items.clientPhone", everyItem(equalTo("8095551234")))
                    .body("items[0].invoiceNumber", equalTo(3))
                    .body("items[2].invoiceNumber", equalTo(1))
                    .body("items[0].issuedAt", org.hamcrest.Matchers.notNullValue());
        }
    }

    @Test
    void anUnknownPhoneGivesAnEmptyResult_CA08() {
        Salon salon = newSalon("Salón Vacío");
        invoice(salon, "Ana", "8095551111", salon.corte(), 500);
        history(salon, "8090000000", null).statusCode(200)
                .body("lineCount", equalTo(0)).body("invoiceCount", equalTo(0))
                .body("total", equalTo(0.0f)).body("items", empty());
    }

    @Test
    void invoicesWithoutAPhoneNeverMatchAPhone() {
        Salon salon = newSalon("Salón Sin Teléfonos");
        invoice(salon, "Ana", null, salon.corte(), 500);
        invoice(salon, null, null, salon.corte(), 500);
        history(salon, "8095551111", null).statusCode(200).body("items", empty());
    }

    @Test
    void anInvalidPhoneIsRejected_CA09() {
        Salon salon = newSalon("Salón Teléfono Malo");
        for (String bad : List.of("12", "abc1234", "1234567890123456")) {
            history(salon, bad, null).statusCode(400).body("field", equalTo("phone")).body("message", equalTo(PHONE_ERROR));
        }
    }

    @Test
    void onlyTheInvoicesOfThisBusinessAppear_CA10() {
        Salon a = newSalon("Salón A");
        Salon b = otherBusinessOf(a, "Salón B");
        invoice(a, "Luisa", "8095552222", a.corte(), 500);
        invoice(b, "Luisa", "8095552222", b.corte(), 700);
        history(a, "8095552222", null).statusCode(200).body("items", hasSize(1)).body("total", equalTo(500.00f));
        history(b, "8095552222", null).statusCode(200).body("items", hasSize(1)).body("total", equalTo(700.00f));
    }

    @Test
    void aSearchNeedsAPhoneOrAName_CA13() {
        Salon salon = newSalon("Salón Sin Búsqueda");
        history(salon, null, null).statusCode(400)
                .body("message", equalTo("Escribe el teléfono o el nombre del cliente.")).body("field", nullValue());
        history(salon, "  ", " ").statusCode(400)
                .body("message", equalTo("Escribe el teléfono o el nombre del cliente."));
    }

    @Test
    void outsidersCannotSeeTheHistory_CA14() {
        Salon salon = newSalon("Salón Privado");
        invoice(salon, "Ana", "8095553333", salon.corte(), 500);
        history(null, salon.businessId(), "8095553333", null).statusCode(401);
        history(newSalon("Salón Intruso").session(), salon.businessId(), "8095553333", null).statusCode(403);
        String adminEmail = TestData.uniqueEmail("admin");
        QuarkusTransaction.requiringNew().run(() -> TestData.user(adminEmail, AppUser.ROLE_ADMIN));
        history(TestData.login(adminEmail), salon.businessId(), "8095553333", null).statusCode(403);
    }

    // ---------- US3: by name ----------

    private static List<String> namesFor(Salon salon, String phone, String name) {
        return history(salon, phone, name).statusCode(200).extract().path("items.clientName");
    }

    @Test
    void aPartialNameMatchesIgnoringCaseAndAccents_CA11() {
        Salon salon = newSalon("Salón Nombres");
        invoice(salon, "María Pérez", "8095551234", salon.corte(), 500);
        invoice(salon, "María Pérez", null, salon.tinte(), 900);
        invoice(salon, "Mario Gómez", "8295550000", salon.corte(), 400);
        invoice(salon, null, "8095559999", salon.corte(), 100);

        for (String search : List.of("maria", "MARÍA", "pérez", "PEREZ", "  maría  ")) {
            org.junit.jupiter.api.Assertions.assertEquals(List.of("María Pérez", "María Pérez"),
                    namesFor(salon, null, search), search);
        }
        org.junit.jupiter.api.Assertions.assertEquals(List.of("Mario Gómez", "María Pérez", "María Pérez"),
                namesFor(salon, null, "mar"));
        history(salon, null, "maria").statusCode(200).body("invoiceCount", equalTo(2)).body("total", equalTo(1400.00f));
    }

    @Test
    void theEnyeIsALetterOfItsOwn() {
        Salon salon = newSalon("Salón Eñe");
        invoice(salon, "Rosa PEÑA", null, salon.corte(), 500);
        invoice(salon, "Ana Pena", null, salon.corte(), 300);
        org.junit.jupiter.api.Assertions.assertEquals(List.of("Rosa PEÑA"), namesFor(salon, null, "peña"));
        org.junit.jupiter.api.Assertions.assertEquals(List.of("Rosa PEÑA"), namesFor(salon, null, "PEÑA"));
        org.junit.jupiter.api.Assertions.assertEquals(List.of("Ana Pena"), namesFor(salon, null, "pena"));
    }

    @Test
    void wildcardsAreTakenLiterally() {
        Salon salon = newSalon("Salón Comodines");
        invoice(salon, "Ana", null, salon.corte(), 500);
        invoice(salon, "Ana_100%", null, salon.corte(), 300);
        history(salon, null, "%").statusCode(200).body("items.clientName", contains("Ana_100%"));
        history(salon, null, "_").statusCode(200).body("items.clientName", contains("Ana_100%"));
        history(salon, null, "\\").statusCode(200).body("items", empty());
    }

    @Test
    void phoneAndNameMustBothMatch_CA12() {
        Salon salon = newSalon("Salón Ambos");
        long withPhone = invoice(salon, "María Pérez", "8095551234", salon.corte(), 500);
        invoice(salon, "María Pérez", null, salon.tinte(), 900);
        invoice(salon, "María", "8095551234", salon.corte(), 400);
        history(salon, "8095551234", "pérez").statusCode(200)
                .body("items.invoiceId", contains((int) withPhone)).body("invoiceCount", equalTo(1));
    }
}
