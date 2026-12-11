package com.capilo.booking;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.capilo.TestData;
import com.capilo.auth.AppUser;
import com.capilo.business.Business;
import com.capilo.catalog.ServiceOffering;
import com.capilo.schedule.AvailabilityService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

/** CA-18 and CA-27 with truly simultaneous operations (backs up the manual check). */
@QuarkusTest
class ConfirmationConcurrencyTest {

    record Setup(String managerEmail, Long businessA, Long a1, Long a2, Long businessB, Long b1) {
    }

    private Setup setup() {
        return QuarkusTransaction.requiringNew().call(() -> {
            AppUser manager = TestData.user(TestData.uniqueEmail("gestor"), AppUser.ROLE_MANAGER);
            LocalDateTime start = TestData.futureMonday().atTime(10, 0);
            Business a = openBusiness("Negocio A", manager);
            Business b = openBusiness("Negocio B", manager);
            ServiceOffering cutA = TestData.service(a, "Corte", 45);
            ServiceOffering cutB = TestData.service(b, "Corte", 45);
            Booking a1 = TestData.booking(a, cutA, start, Booking.Status.PENDING, Booking.Origin.REQUEST);
            Booking a2 = TestData.booking(a, cutA, start.plusMinutes(15), Booking.Status.PENDING, Booking.Origin.REQUEST);
            Booking b1 = TestData.booking(b, cutB, start, Booking.Status.PENDING, Booking.Origin.REQUEST);
            return new Setup(manager.email, a.id, a1.id, a2.id, b.id, b1.id);
        });
    }

    private static Business openBusiness(String name, AppUser manager) {
        Business business = TestData.business(name, 1);
        for (DayOfWeek day : DayOfWeek.values()) {
            TestData.openingHours(business, day, "00:00", "23:45");
        }
        TestData.grant(business, manager);
        return business;
    }

    @Test
    void lastQuotaSlotIsConfirmedOnlyOnce_CA18_CA27() throws Exception {
        Setup s = setup();
        String session = TestData.login(s.managerEmail());
        String base = "/api/businesses/";

        List<Callable<Response>> approvals = List.of(
                () -> given().cookie("capilo-session", session).post(base + s.businessA() + "/bookings/" + s.a1() + "/approve"),
                () -> given().cookie("capilo-session", session).post(base + s.businessA() + "/bookings/" + s.a2() + "/approve"),
                () -> given().cookie("capilo-session", session).post(base + s.businessB() + "/bookings/" + s.b1() + "/approve"));

        ExecutorService pool = Executors.newFixedThreadPool(approvals.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Response>> futures = new ArrayList<>();
        for (Callable<Response> approval : approvals) {
            futures.add(pool.submit(() -> {
                go.await();
                return approval.call();
            }));
        }
        go.countDown();
        int a1 = futures.get(0).get().statusCode();
        int a2 = futures.get(1).get().statusCode();
        Response a2Response = futures.get(1).get();
        Response a1Response = futures.get(0).get();
        int b1 = futures.get(2).get().statusCode();
        pool.shutdown();

        // Business A: exactly one of the two simultaneous approvals wins; the other gets the quota message
        assertEquals(1, (a1 == 200 ? 1 : 0) + (a2 == 200 ? 1 : 0), "a1=" + a1 + " a2=" + a2);
        Response loser = a1 == 200 ? a2Response : a1Response;
        assertEquals(409, loser.statusCode());
        assertEquals(AvailabilityService.QUOTA_FULL, loser.jsonPath().getString("message"));
        assertEquals(1L, confirmedCount(s.businessA()));
        // Business B is not affected by A's quota
        assertEquals(200, b1);
        assertEquals(1L, confirmedCount(s.businessB()));

        // Approving the confirmed one again keeps a single confirmation (CA-27)
        Long winner = a1 == 200 ? s.a1() : s.a2();
        given().cookie("capilo-session", session)
                .post(base + s.businessA() + "/bookings/" + winner + "/approve")
                .then().statusCode(200);
        assertEquals(1L, confirmedCount(s.businessA()));
    }

    private static long confirmedCount(Long businessId) {
        return QuarkusTransaction.requiringNew().call(() ->
                Booking.count("businessId = ?1 and status = ?2", businessId, Booking.Status.CONFIRMED));
    }
}
