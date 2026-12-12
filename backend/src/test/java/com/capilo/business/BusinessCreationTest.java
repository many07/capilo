package com.capilo.business;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.capilo.TestData;
import com.capilo.auth.AppUser;
import com.capilo.common.PlatformClock;
import com.capilo.schedule.OpeningHours;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Spec 004 — US3: a business needs only name, address and RNC, and always gets the 11 default
 * services (CA-15 to CA-18, RF-08, RF-09). Spec 005 — US1: it also opens every day from 9:00 to
 * 18:00 (CA-01 to CA-04, CA-07). Also spec 003, CA-15: businesses never mix services.
 */
@QuarkusTest
class BusinessCreationTest {

    static final String[] DEFAULT_NAMES = {"Lavado de cabello", "Lavado y secado con blower",
            "Lavado, rolos y secado", "Lavado, blower y plancha", "Secado con blower", "Planchado",
            "Ondas con tenaza", "Definición de rizos", "Peinado sencillo", "Peinado para eventos",
            "Peinado de novia"};
    static final Integer[] DEFAULT_MINUTES = {15, 60, 90, 90, 45, 40, 60, 90, 30, 90, 120};

    private static String newManagerSession() {
        String email = TestData.uniqueEmail("duena");
        QuarkusTransaction.requiringNew().run(() -> TestData.user(email, AppUser.ROLE_MANAGER));
        return TestData.login(email);
    }

    private static Map<String, Object> business(String name, String address, String rnc) {
        Map<String, Object> b = new HashMap<>();
        b.put("name", name);
        b.put("address", address);
        b.put("rnc", rnc);
        return b;
    }

    private static Response create(String session, Map<String, Object> body) {
        return given().cookie(TestData.SESSION_COOKIE, session).contentType(ContentType.JSON).body(body)
                .post("/api/businesses");
    }

    @Test
    void businessGetsTheElevenDefaultServicesAndAPublicPage_CA16_CA17() {
        String session = newManagerSession();
        Response created = create(session, business("Salón Ana", "Calle 1, Santo Domingo", ""));
        created.then().statusCode(201).body("name", equalTo("Salón Ana"));
        int id = created.path("id");
        String slug = created.path("slug");

        given().cookie(TestData.SESSION_COOKIE, session).get("/api/me").then()
                .body("businesses.id", contains(id));
        given().cookie(TestData.SESSION_COOKIE, session).get("/api/businesses/" + id + "/services").then()
                .statusCode(200).body("$", hasSize(11))
                .body("name", containsInAnyOrder((Object[]) DEFAULT_NAMES))
                .body("price", everyItem(nullValue()))
                .body("active", everyItem(equalTo(true)));
        given().get("/api/public/businesses/" + slug).then().statusCode(200)
                .body("services", hasSize(11)).body("services[0].price", nullValue());
        Business saved = QuarkusTransaction.requiringNew().call(() -> Business.<Business>findById((long) id));
        assertEquals(null, saved.rnc);
        assertEquals("Calle 1, Santo Domingo", saved.address);
    }

    @Test
    void durationsAreThoseOfSpec003() {
        String session = newManagerSession();
        int id = create(session, business("Salón Duraciones", "Calle 9", null)).then().statusCode(201)
                .extract().path("id");
        List<Map<String, Object>> services = given().cookie(TestData.SESSION_COOKIE, session)
                .get("/api/businesses/" + id + "/services").then().extract().jsonPath().getList("$");
        for (int i = 0; i < DEFAULT_NAMES.length; i++) {
            String name = DEFAULT_NAMES[i];
            Object minutes = services.stream().filter(s -> name.equals(s.get("name"))).findFirst()
                    .orElseThrow().get("durationMinutes");
            assertEquals(DEFAULT_MINUTES[i], minutes, name);
        }
    }

    @Test
    void servicesSentInTheBodyAreIgnored() {
        String session = newManagerSession();
        Map<String, Object> body = business("Salón Ignora", "Calle 4", "101123456");
        body.put("services", List.of(Map.of("name", "Otro", "durationMinutes", 10)));
        int id = create(session, body).then().statusCode(201).extract().path("id");
        given().cookie(TestData.SESSION_COOKIE, session).get("/api/businesses/" + id + "/services").then()
                .body("$", hasSize(11));
        Business saved = QuarkusTransaction.requiringNew().call(() -> Business.<Business>findById((long) id));
        assertEquals("101123456", saved.rnc);
    }

    @Test
    void invalidDataCreatesNothing_CA18() {
        String session = newManagerSession();
        long before = QuarkusTransaction.requiringNew().call(() -> Business.count());
        long hoursBefore = QuarkusTransaction.requiringNew().call(() -> OpeningHours.count());
        create(session, business(" ", "Calle 1", null)).then().statusCode(400).body("field", equalTo("name"));
        create(session, business("Salón", "", null)).then().statusCode(400).body("field", equalTo("address"));
        create(session, business("Salón", "Calle 1", "12345")).then().statusCode(400)
                .body("field", equalTo("rnc")).body("message", equalTo("El RNC debe tener 9 u 11 dígitos."));
        assertEquals(before, (long) QuarkusTransaction.requiringNew().call(() -> Business.count()));
        // Spec 005, CA-04: no schedule either
        assertEquals(hoursBefore, (long) QuarkusTransaction.requiringNew().call(() -> OpeningHours.count()));
    }

    /** Spec 005, CA-01 and CA-02: one range from 9:00 to 18:00 for each day, Monday to Sunday. */
    @Test
    void businessOpensEveryDayFromNineToSix_CA01_CA02() {
        String session = newManagerSession();
        int id = create(session, business("Salón Horario", "Calle 7", null)).then().statusCode(201)
                .extract().path("id");
        List<Map<String, Object>> ranges = given().cookie(TestData.SESSION_COOKIE, session)
                .get("/api/businesses/" + id + "/opening-hours").then().statusCode(200)
                .extract().jsonPath().getList("$");
        assertEquals(7, ranges.size());
        for (int day = 1; day <= 7; day++) {
            Map<String, Object> range = ranges.get(day - 1);
            assertEquals(day, range.get("dayOfWeek"));
            assertEquals(LocalTime.of(9, 0), LocalTime.parse((String) range.get("opensAt")));
            assertEquals(LocalTime.of(18, 0), LocalTime.parse((String) range.get("closesAt")));
        }
    }

    /** Spec 005, CA-03: a 60-minute service on a future Sunday starts at 9:00 and lastly at 17:00. */
    @Test
    void publicPageOffersNineToFiveForAOneHourService_CA03() {
        String session = newManagerSession();
        String slug = create(session, business("Salón Domingo", "Calle 8", null)).then().statusCode(201)
                .extract().path("slug");
        Map<String, Object> oneHour = given().get("/api/public/businesses/" + slug).then().statusCode(200)
                .extract().jsonPath().<Map<String, Object>>getList("services").stream()
                .filter(s -> Integer.valueOf(60).equals(s.get("durationMinutes"))).findFirst().orElseThrow();
        LocalDate sunday = PlatformClock.now().toLocalDate().plusWeeks(1)
                .with(TemporalAdjusters.next(DayOfWeek.SUNDAY));
        List<String> slots = given().queryParam("serviceId", oneHour.get("id")).queryParam("date", sunday.toString())
                .get("/api/public/businesses/" + slug + "/availability").then().statusCode(200)
                .extract().jsonPath().getList("slots");
        assertEquals("09:00", slots.get(0));
        assertEquals("17:00", slots.get(slots.size() - 1));
        assertEquals(33, slots.size());
    }

    /** Spec 005, CA-07 and RF-03: the default ranges are edited and deleted like any other. */
    @Test
    void defaultRangesCanBeEditedAndDeleted_CA07() {
        String session = newManagerSession();
        int id = create(session, business("Salón Editable", "Calle 9", null)).then().statusCode(201)
                .extract().path("id");
        String base = "/api/businesses/" + id + "/opening-hours";
        List<Integer> ids = given().cookie(TestData.SESSION_COOKIE, session).get(base).then()
                .extract().jsonPath().getList("id");
        given().cookie(TestData.SESSION_COOKIE, session).delete(base + "/" + ids.get(6)).then().statusCode(204);
        given().cookie(TestData.SESSION_COOKIE, session).contentType(ContentType.JSON)
                .body(Map.of("dayOfWeek", 6, "opensAt", "09:00", "closesAt", "13:00"))
                .put(base + "/" + ids.get(5)).then().statusCode(200);
        given().cookie(TestData.SESSION_COOKIE, session).get(base).then()
                .body("$", hasSize(6))
                .body("find { it.dayOfWeek == 6 }.closesAt", org.hamcrest.Matchers.startsWith("13:00"));
    }

    @Test
    void defaultServicesEndpointNoLongerExists() {
        given().cookie(TestData.SESSION_COOKIE, newManagerSession()).get("/api/businesses/default-services")
                .then().statusCode(org.hamcrest.Matchers.anyOf(equalTo(404), equalTo(405)));
    }

    @Test
    void withoutSessionTheAnswerIs401() {
        given().contentType(ContentType.JSON).body(business("Salón", "Calle 1", null))
                .post("/api/businesses").then().statusCode(401);
    }

    @Test
    void twoBusinessesNeverMixTheirServices_CA15() {
        String session = newManagerSession();
        int a = create(session, business("Negocio A", "Calle A", null)).then().statusCode(201).extract().path("id");
        int b = create(session, business("Negocio B", "Calle B", null)).then().statusCode(201).extract().path("id");
        List<Integer> idsA = given().cookie(TestData.SESSION_COOKIE, session)
                .get("/api/businesses/" + a + "/services").then().extract().jsonPath().getList("id");
        given().cookie(TestData.SESSION_COOKIE, session).get("/api/businesses/" + b + "/services").then()
                .body("$", hasSize(11))
                .body("id", everyItem(org.hamcrest.Matchers.not(org.hamcrest.Matchers.in(idsA))));
    }
}
