package com.capilo;

import com.capilo.auth.AppUser;
import com.capilo.booking.Booking;
import com.capilo.business.Business;
import com.capilo.business.BusinessAccess;
import com.capilo.catalog.ServiceOffering;
import com.capilo.common.PlatformClock;
import com.capilo.schedule.AvailabilityBlock;
import com.capilo.schedule.OpeningHours;
import io.quarkus.elytron.security.common.BcryptUtil;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;

/** Builders for test data. Call inside a transaction. */
public final class TestData {

    public static final String PASSWORD = "secreta123";

    private TestData() {
    }

    public static final String SESSION_COOKIE = "capilo-session";

    /** Logs in through the form endpoint and returns the session cookie value. */
    public static String login(String email) {
        return io.restassured.RestAssured.given()
                .contentType(io.restassured.http.ContentType.URLENC)
                .formParam("email", email).formParam("password", PASSWORD)
                .when().post("/api/auth/login")
                .then().statusCode(200)
                .extract().cookie(SESSION_COOKIE);
    }

    /** A Monday at least one week ahead, so no slot is in the past. */
    public static LocalDate futureMonday() {
        return PlatformClock.now().toLocalDate().plusWeeks(1).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    public static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@test.do";
    }

    public static AppUser user(String email, String role) {
        AppUser user = new AppUser();
        user.email = AppUser.normalizeEmail(email);
        user.passwordHash = BcryptUtil.bcryptHash(PASSWORD);
        user.role = role;
        user.persist();
        return user;
    }

    public static Business business(String name, int hourlyQuota) {
        Business business = new Business();
        business.name = name;
        business.slug = "test-" + UUID.randomUUID();
        business.hourlyQuota = hourlyQuota;
        business.persist();
        return business;
    }

    public static void grant(Business business, AppUser user) {
        BusinessAccess access = new BusinessAccess();
        access.businessId = business.id;
        access.userId = user.id;
        access.persist();
    }

    public static ServiceOffering service(Business business, String name, int minutes) {
        ServiceOffering service = new ServiceOffering();
        service.businessId = business.id;
        service.name = name;
        service.durationMinutes = minutes;
        service.price = new BigDecimal("500.00");
        service.persist();
        return service;
    }

    public static void openingHours(Business business, DayOfWeek day, String opens, String closes) {
        OpeningHours range = new OpeningHours();
        range.businessId = business.id;
        range.dayOfWeek = (short) day.getValue();
        range.opensAt = LocalTime.parse(opens);
        range.closesAt = LocalTime.parse(closes);
        range.persist();
    }

    public static void block(Business business, LocalDateTime from, LocalDateTime to) {
        AvailabilityBlock block = new AvailabilityBlock();
        block.businessId = business.id;
        block.startsAt = from;
        block.endsAt = to;
        block.persist();
    }

    public static Booking booking(Business business, ServiceOffering service, LocalDateTime start,
                                  Booking.Status status, Booking.Origin origin) {
        Booking booking = new Booking();
        booking.businessId = business.id;
        booking.service = service;
        booking.clientName = "Cliente Prueba";
        booking.clientPhone = "8095551234";
        booking.startsAt = start;
        booking.endsAt = start.plusMinutes(service.durationMinutes);
        booking.status = status;
        booking.origin = origin;
        if (origin == Booking.Origin.REQUEST) {
            booking.statusToken = UUID.randomUUID().toString().replace("-", "");
        }
        booking.persist();
        return booking;
    }
}
