package com.capilo.booking;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.capilo.TestData;
import com.capilo.auth.AppUser;
import com.capilo.business.Business;
import com.capilo.catalog.ServiceOffering;
import com.capilo.schedule.AvailabilityService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import jakarta.inject.Inject;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Spec 008 — booking without choosing a service (60 minutes). */
@QuarkusTest
class OptionalServiceTest {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    @Inject
    AvailabilityService availability;

    /**
     * A manager's business with quota 1, open on {@code monday} 09:00–18:00 with a block
     * 13:00–14:00, a 90-minute service and an inactive one.
     */
    record Salon(String session, long businessId, String slug, long tinte, long inactive, LocalDate monday) {
    }

    private static Salon newSalon() {
        String email = TestData.uniqueEmail("sinservicio");
        LocalDate monday = TestData.futureMonday();
        Object[] data = QuarkusTransaction.requiringNew().call(() -> {
            AppUser user = TestData.user(email, AppUser.ROLE_MANAGER);
            Business business = TestData.business("Salón Sin Servicio", 1);
            TestData.grant(business, user);
            TestData.openingHours(business, DayOfWeek.MONDAY, "09:00", "18:00");
            TestData.block(business, monday.atTime(13, 0), monday.atTime(14, 0));
            ServiceOffering tinte = TestData.service(business, "Tinte", 90);
            ServiceOffering inactive = TestData.service(business, "Retirado", 30);
            inactive.active = false;
            return new Object[] {business.id, business.slug, tinte.id, inactive.id};
        });
        return new Salon(TestData.login(email), (Long) data[0], (String) data[1], (Long) data[2], (Long) data[3],
                monday);
    }

    private static Map<String, Object> bookingBody(Long serviceId, String startsAt) {
        Map<String, Object> body = new HashMap<>();
        body.put("serviceId", serviceId);
        body.put("startsAt", startsAt);
        body.put("clientName", "Ana Pérez");
        body.put("clientPhone", "809-555-1234");
        return body;
    }

    private static Response publicSlots(Salon salon, Long serviceId) {
        var request = given().queryParam("date", salon.monday().toString());
        if (serviceId != null) {
            request = request.queryParam("serviceId", serviceId);
        }
        return request.get("/api/public/businesses/" + salon.slug() + "/availability");
    }

    private static Response publicRequest(Salon salon, Long serviceId, String time) {
        return given().contentType(ContentType.JSON).body(bookingBody(serviceId, salon.monday() + "T" + time))
                .post("/api/public/businesses/" + salon.slug() + "/requests");
    }

    private static Booking bookingByToken(String token) {
        return QuarkusTransaction.requiringNew().call(() -> Booking.<Booking>find("statusToken", token).firstResult());
    }

    private static List<String> sixtyMinuteSlots() {
        List<String> slots = new ArrayList<>();
        for (LocalTime t = LocalTime.of(9, 0); !t.isAfter(LocalTime.of(12, 0)); t = t.plusMinutes(15)) {
            slots.add(HH_MM.format(t));
        }
        for (LocalTime t = LocalTime.of(14, 0); !t.isAfter(LocalTime.of(17, 0)); t = t.plusMinutes(15)) {
            slots.add(HH_MM.format(t));
        }
        return slots;
    }

    // --- US1: the client books without a service -------------------------------------------

    @Test
    void publicSlotsWithoutServiceUseSixtyMinutes_CA01_CA04() {
        Salon salon = newSalon();
        List<String> slots = publicSlots(salon, null).then().statusCode(200).extract().path("slots");
        assertEquals(sixtyMinuteSlots(), slots);
    }

    @Test
    void requestWithoutServiceIsPendingAndTrackable_CA02_CA03() {
        Salon salon = newSalon();
        String token = publicRequest(salon, null, "10:00").then().statusCode(201)
                .body("status", equalTo("PENDING")).extract().path("statusToken");

        Booking stored = bookingByToken(token);
        assertNull(stored.service);
        assertEquals(salon.monday().atTime(10, 0), stored.startsAt);
        assertEquals(salon.monday().atTime(11, 0), stored.endsAt);

        given().get("/api/public/requests/" + token).then().statusCode(200)
                .body("serviceName", nullValue())
                .body("startsAt", equalTo(salon.monday() + "T10:00:00"))
                .body("endsAt", equalTo(salon.monday() + "T11:00:00"))
                .body("status", equalTo("PENDING"));
    }

    @Test
    void requestWithoutServiceWhenHourIsTaken_CA05() {
        Salon salon = newSalon();
        QuarkusTransaction.requiringNew().run(() -> TestData.booking(Business.findById(salon.businessId()), null,
                salon.monday().atTime(10, 0), Booking.Status.CONFIRMED, Booking.Origin.MANUAL));

        publicRequest(salon, null, "10:30").then().statusCode(409)
                .body("message", equalTo("Ese horario ya no está disponible. Elige otro."));
    }

    @Test
    void invalidPublicServiceStillRejected() {
        Salon salon = newSalon();
        publicSlots(salon, salon.inactive()).then().statusCode(400)
                .body("field", equalTo("serviceId")).body("message", equalTo("Elige un servicio de este negocio."));
        publicRequest(salon, salon.inactive(), "10:00").then().statusCode(400)
                .body("field", equalTo("serviceId")).body("message", equalTo("Elige un servicio de este negocio."));
    }

    // --- US2: with a service, as before -----------------------------------------------------

    @Test
    void withServiceNothingChanges_CA06_CA08() {
        Salon salon = newSalon();
        List<String> slots = publicSlots(salon, salon.tinte()).then().statusCode(200).extract().path("slots");
        List<String> expected = QuarkusTransaction.requiringNew().call(() -> availability
                .availableStarts(Business.findById(salon.businessId()), ServiceOffering.findById(salon.tinte()),
                        salon.monday())
                .stream().map(HH_MM::format).toList());
        assertEquals(expected, slots);
        assertEquals("11:30", slots.get(slots.indexOf("14:00") - 1));
        assertEquals("16:30", slots.get(slots.size() - 1));

        String token = publicRequest(salon, salon.tinte(), "09:00").then().statusCode(201)
                .extract().path("statusToken");
        given().get("/api/public/requests/" + token).then().statusCode(200)
                .body("serviceName", equalTo("Tinte"))
                .body("endsAt", equalTo(salon.monday() + "T10:30:00"));
    }

    // --- US3: the manager sees and approves requests without a service ----------------------

    @Test
    void managerSeesAndApprovesRequestWithoutService_CA09_CA10_CA11() {
        Salon salon = newSalon();
        publicRequest(salon, null, "10:00").then().statusCode(201);

        String base = "/api/businesses/" + salon.businessId() + "/bookings";
        Response list = given().cookie(TestData.SESSION_COOKIE, salon.session()).get(base);
        list.then().statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].serviceName", nullValue())
                .body("[0].endsAt", equalTo(salon.monday() + "T11:00:00"));
        int id = list.path("[0].id");

        given().cookie(TestData.SESSION_COOKIE, salon.session()).post(base + "/" + id + "/approve")
                .then().statusCode(200).body("status", equalTo("CONFIRMED")).body("serviceName", nullValue());

        publicSlots(salon, null).then().statusCode(200)
                .body("slots", not(hasItem("10:00"))).body("slots", not(hasItem("10:15")))
                .body("slots", not(hasItem("10:30"))).body("slots", not(hasItem("10:45")))
                .body("slots", hasItem("11:00"));
    }

    @Test
    void approvingWithoutServiceChecksSixtyMinutes() {
        Salon salon = newSalon();
        publicRequest(salon, null, "11:00").then().statusCode(201);
        // A new block that the 60 minutes now touch (11:00–12:00 overlaps 11:45–12:15)
        QuarkusTransaction.requiringNew().run(() -> TestData.block(Business.findById(salon.businessId()),
                salon.monday().atTime(11, 45), salon.monday().atTime(12, 15)));

        String base = "/api/businesses/" + salon.businessId() + "/bookings";
        int id = given().cookie(TestData.SESSION_COOKIE, salon.session()).get(base).path("[0].id");
        given().cookie(TestData.SESSION_COOKIE, salon.session()).post(base + "/" + id + "/approve")
                .then().statusCode(409).body("message", equalTo(AvailabilityService.BLOCKED));
    }

    // --- US4: manual booking without a service ----------------------------------------------

    @Test
    void manualBookingWithoutService_CA12_CA13() {
        Salon salon = newSalon();
        String base = "/api/businesses/" + salon.businessId();

        List<String> slots = given().cookie(TestData.SESSION_COOKIE, salon.session())
                .queryParam("date", salon.monday().toString()).get(base + "/availability")
                .then().statusCode(200).extract().path("slots");
        assertEquals(sixtyMinuteSlots(), slots);

        given().cookie(TestData.SESSION_COOKIE, salon.session()).contentType(ContentType.JSON)
                .body(bookingBody(null, salon.monday() + "T15:00")).post(base + "/bookings")
                .then().statusCode(201)
                .body("status", equalTo("CONFIRMED"))
                .body("serviceName", nullValue())
                .body("endsAt", equalTo(salon.monday() + "T16:00:00"));

        given().cookie(TestData.SESSION_COOKIE, salon.session()).contentType(ContentType.JSON)
                .body(bookingBody(null, salon.monday() + "T17:15")).post(base + "/bookings")
                .then().statusCode(409).body("message", equalTo("El horario está fuera del horario de atención."));
    }

    @Test
    void invalidManagerServiceStillRejected() {
        Salon salon = newSalon();
        String base = "/api/businesses/" + salon.businessId();
        String message = "Selecciona un servicio del negocio que estás gestionando.";

        given().cookie(TestData.SESSION_COOKIE, salon.session())
                .queryParam("date", salon.monday().toString()).queryParam("serviceId", salon.inactive())
                .get(base + "/availability")
                .then().statusCode(400).body("field", equalTo("serviceId")).body("message", equalTo(message));
        given().cookie(TestData.SESSION_COOKIE, salon.session()).contentType(ContentType.JSON)
                .body(bookingBody(salon.inactive(), salon.monday() + "T10:00")).post(base + "/bookings")
                .then().statusCode(400).body("field", equalTo("serviceId")).body("message", equalTo(message));
    }
}
