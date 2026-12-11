package com.capilo.auth;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.capilo.TestData;
import com.capilo.business.Business;
import com.capilo.business.BusinessAccess;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Spec 002 — US1: CA-02, CA-03, CA-04, CA-05, RF-06, RF-10 and code format edge cases. */
@QuarkusTest
class RegistrationVerificationTest {

    static Response register(String email, String businessName) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "password", TestData.PASSWORD, "businessName", businessName))
                .post("/api/auth/register");
    }

    static Response confirm(String email, String code) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "code", code))
                .post("/api/auth/verification/confirm");
    }

    /** Reads the current code straight from the database, as RF-08 allows. */
    static EmailVerificationCode currentCode(String email) {
        return QuarkusTransaction.requiringNew().call(() -> {
            AppUser user = AppUser.findByEmail(email).orElseThrow();
            return EmailVerificationCode.latestNotVoided(user.id).orElseThrow();
        });
    }

    static String wrongCode(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    static Business businessOf(String email) {
        return QuarkusTransaction.requiringNew().call(() -> {
            AppUser user = AppUser.findByEmail(email).orElseThrow();
            BusinessAccess access = BusinessAccess.<BusinessAccess>find("userId", user.id).firstResult();
            return Business.<Business>findById(access.businessId);
        });
    }

    @Test
    void pendingAccountCannotLogInAndStatusSaysPending_CA04() {
        String email = TestData.uniqueEmail("pendiente");
        register(email, "Salón Pendiente").then().statusCode(201)
                .body("email", equalTo(email)).body("pending", equalTo(true));

        given().contentType(ContentType.URLENC)
                .formParam("email", email).formParam("password", TestData.PASSWORD)
                .post("/api/auth/login").then().statusCode(401);
        given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "password", TestData.PASSWORD))
                .post("/api/auth/verification/status").then().statusCode(200).body("pending", equalTo(true));
        given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "password", "otra-clave-123"))
                .post("/api/auth/verification/status").then().statusCode(401);
    }

    @Test
    void wrongCodeThenCorrectCodeActivatesAccount_CA02_CA03() {
        String email = TestData.uniqueEmail("ana");
        register(email, "Salón Luna").then().statusCode(201);
        String code = currentCode(email).code;

        confirm(email, wrongCode(code)).then().statusCode(400)
                .body("message", equalTo("El código no es correcto.")).body("field", equalTo("code"));
        assertEquals(1, currentCode(email).failedAttempts);

        confirm(email, code).then().statusCode(204);
        String session = TestData.login(email);
        given().cookie(TestData.SESSION_COOKIE, session).get("/api/me")
                .then().statusCode(200).body("businesses.name", hasItem("Salón Luna"));
        confirm(email, code).then().statusCode(400).body("message", equalTo("El código no es correcto."));
    }

    @Test
    void codeFormatIsNormalizedAndShortCodesDoNotCount() {
        String email = TestData.uniqueEmail("formato");
        register(email, "Salón Formato").then().statusCode(201);
        String code = currentCode(email).code;

        confirm(email, "123").then().statusCode(400)
                .body("message", equalTo("El código debe tener 6 dígitos."));
        assertEquals(0, currentCode(email).failedAttempts);

        String spaced = code.substring(0, 2) + " " + code.substring(2, 4) + "-" + code.substring(4);
        confirm(email, spaced).then().statusCode(204);
    }

    @Test
    void pendingBusinessIsInvisible_CA05() {
        String email = TestData.uniqueEmail("oculto");
        register(email, "Salón Oculto").then().statusCode(201);
        Business business = businessOf(email);
        Long userId = QuarkusTransaction.requiringNew().call(() -> AppUser.findByEmail(email).orElseThrow().id);

        given().get("/api/public/businesses/" + business.slug).then().statusCode(404);

        String admin = TestData.uniqueEmail("admin");
        QuarkusTransaction.requiringNew().run(() -> TestData.user(admin, AppUser.ROLE_ADMIN));
        String session = TestData.login(admin);
        given().cookie(TestData.SESSION_COOKIE, session).get("/api/admin/businesses")
                .then().statusCode(200).body("id", not(hasItem(business.id.intValue())));
        given().cookie(TestData.SESSION_COOKIE, session).get("/api/admin/managers")
                .then().statusCode(200).body("email", not(hasItem(email)));
        Long otherBusiness = QuarkusTransaction.requiringNew().call(() -> TestData.business("Otro", 1).id);
        given().cookie(TestData.SESSION_COOKIE, session)
                .put("/api/admin/businesses/" + otherBusiness + "/managers/" + userId).then().statusCode(404);

        confirm(email, currentCode(email).code).then().statusCode(204);
        given().get("/api/public/businesses/" + business.slug).then().statusCode(200);
    }

    @Test
    void reRegisteringPendingEmailUpdatesDataButVerifiedEmailIsRejected_RF06() {
        String email = TestData.uniqueEmail("carla");
        register(email, "Nombre Viejo").then().statusCode(201);
        register(email, "Nombre Nuevo").then().statusCode(201);
        assertEquals("Nombre Nuevo", businessOf(email).name);

        confirm(email, currentCode(email).code).then().statusCode(204);
        register(email, "Otro Nombre").then().statusCode(409)
                .body("message", equalTo("Ya existe una cuenta con ese correo."));
    }

    @Test
    void existingAccountsLogInWithoutCode_RF10() {
        String email = TestData.uniqueEmail("antiguo");
        QuarkusTransaction.requiringNew().run(() -> TestData.user(email, AppUser.ROLE_MANAGER));
        TestData.login(email);
    }
}
