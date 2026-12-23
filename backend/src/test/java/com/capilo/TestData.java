package com.capilo;

import com.capilo.auth.AppUser;
import com.capilo.auth.VerificationCode;
import com.capilo.booking.Booking;
import com.capilo.business.Business;
import com.capilo.business.BusinessAccess;
import com.capilo.catalog.ServiceOffering;
import com.capilo.common.PlatformClock;
import com.capilo.schedule.AvailabilityBlock;
import com.capilo.schedule.AvailabilityService;
import com.capilo.schedule.OpeningHours;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Builders for test data. Call inside a transaction. */
public final class TestData {

    public static final String PASSWORD = "secreta123";

    private TestData() {
    }

    public static final String SESSION_COOKIE = "capilo-session";

    /** Logs in with the phone of the active account that has this email; returns the session cookie value. */
    public static String login(String email) {
        return loginWithPhone(phoneOf(email));
    }

    /** Logs in through the form endpoint with a phone and returns the session cookie value. */
    public static String loginWithPhone(String phone) {
        return loginAs(phone);
    }

    /** Logs in with a phone or a username (spec 004, RF-06) and returns the session cookie value. */
    public static String loginAs(String login) {
        return io.restassured.RestAssured.given()
                .contentType(io.restassured.http.ContentType.URLENC)
                .formParam("login", login).formParam("password", PASSWORD)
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

    /** A random Dominican phone (809 + 7 digits) not used by any account yet. Call inside a transaction. */
    public static String uniquePhone() {
        String phone;
        do {
            phone = "809" + String.format("%07d", ThreadLocalRandom.current().nextInt(10_000_000));
        } while (AppUser.count("phone", phone) > 0);
        return phone;
    }

    /** A valid username (spec 004, RF-04) not used by any account: starts with a letter, 3 to 30 characters. */
    public static String uniqueUsername() {
        return "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    /** A random 11-digit cédula. */
    public static String randomCedula() {
        return String.format("%011d", ThreadLocalRandom.current().nextLong(100_000_000_000L));
    }

    /** An active account (phone confirmed) with a full name, a random phone and a random cédula. */
    public static AppUser user(String email, String role) {
        AppUser user = new AppUser();
        user.fullName = "Persona de Prueba";
        user.username = uniqueUsername();
        user.phone = uniquePhone();
        user.email = AppUser.normalizeEmail(email);
        user.documentType = AppUser.DocumentType.CEDULA;
        user.documentNumber = randomCedula();
        user.passwordHash = BcryptUtil.bcryptHash(PASSWORD);
        user.role = role;
        user.phoneVerified = true;
        user.persist();
        return user;
    }

    /** Phone of the active account with this email. Runs in its own transaction. */
    public static String phoneOf(String email) {
        return QuarkusTransaction.requiringNew().call(() -> AppUser.<AppUser>find(
                "email = ?1 and phoneVerified = true", AppUser.normalizeEmail(email)).firstResult().phone);
    }

    /**
     * Latest non-voided code of that purpose for the account found by phone (or by email when the
     * value contains "@"), read from the database as RF-18 allows. Runs in its own transaction.
     */
    public static VerificationCode code(String phoneOrEmail, VerificationCode.Purpose purpose) {
        return QuarkusTransaction.requiringNew().call(() -> {
            AppUser user = phoneOrEmail.contains("@")
                    ? AppUser.<AppUser>find("email = ?1 order by id desc", AppUser.normalizeEmail(phoneOrEmail)).firstResult()
                    : AppUser.findByPhone(phoneOrEmail).orElseThrow();
            return VerificationCode.latestNotVoided(user.id, purpose).orElse(null);
        });
    }

    public static Business business(String name, int hourlyQuota) {
        Business business = new Business();
        business.name = name;
        business.slug = "test-" + UUID.randomUUID();
        business.hourlyQuota = hourlyQuota;
        business.address = "Calle de Prueba 1, Santo Domingo";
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
        booking.endsAt = start.plusMinutes(AvailabilityService.durationMinutes(service)); // service may be null
        booking.status = status;
        booking.origin = origin;
        if (origin == Booking.Origin.REQUEST) {
            booking.statusToken = UUID.randomUUID().toString().replace("-", "");
        }
        booking.persist();
        return booking;
    }
}
