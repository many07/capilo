package com.capilo.auth;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import com.capilo.TestData;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.mailer.MockMailbox;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import jakarta.inject.Inject;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Spec 003 — US4: CA-17 to CA-19, email validation from the profile. */
@QuarkusTest
class EmailValidationTest {

    @Inject
    MockMailbox mailbox;

    record Account(String email, String phone, String session) {
    }

    private static Account account() {
        String email = TestData.uniqueEmail("perfil");
        AppUser user = QuarkusTransaction.requiringNew().call(() -> TestData.user(email, AppUser.ROLE_MANAGER));
        return new Account(user.email, user.phone, TestData.login(email));
    }

    private static Response send(String session) {
        return given().cookie(TestData.SESSION_COOKIE, session).post("/api/me/email-verification");
    }

    private static Response confirm(String session, String code) {
        return given().cookie(TestData.SESSION_COOKIE, session).contentType(ContentType.JSON)
                .body(Map.of("code", code)).post("/api/me/email-verification/confirm");
    }

    private static VerificationCode emailCode(String phone) {
        return TestData.code(phone, VerificationCode.Purpose.EMAIL);
    }

    @Test
    void profileShowsTheAccountData_CA17() {
        Account a = account();
        given().cookie(TestData.SESSION_COOKIE, a.session()).get("/api/me").then().statusCode(200)
                .body("fullName", equalTo("Persona de Prueba"))
                .body("phone", equalTo(a.phone()))
                .body("documentType", equalTo("CEDULA"))
                .body("emailVerified", equalTo(false));
    }

    @Test
    void codeByEmailValidatesTheEmail_CA18() {
        Account a = account();
        mailbox.clear();
        send(a.session()).then().statusCode(202)
                .body("message", equalTo("Te enviamos un código a " + a.email() + "."));
        org.junit.jupiter.api.Assertions.assertEquals(1, mailbox.getMailsSentTo(a.email()).size());

        confirm(a.session(), emailCode(a.phone()).code).then().statusCode(204);
        given().cookie(TestData.SESSION_COOKIE, a.session()).get("/api/me").then().body("emailVerified", equalTo(true));
        send(a.session()).then().statusCode(409).body("message", equalTo("Tu correo ya está validado."));
    }

    @Test
    void codeRules_CA19() {
        Account a = account();
        send(a.session()).then().statusCode(202);
        send(a.session()).then().statusCode(429)
                .body("message", equalTo("Espera un momento antes de pedir otro código."));
        VerificationCode code = emailCode(a.phone());
        confirm(a.session(), PhoneAccounts.wrong(code.code)).then().statusCode(400)
                .body("message", equalTo("El código no es correcto."));
        QuarkusTransaction.requiringNew().run(() -> VerificationCode.update(
                "expiresAt = ?1 where id = ?2", com.capilo.common.PlatformClock.now().minusMinutes(1), code.id));
        confirm(a.session(), code.code).then().statusCode(400)
                .body("message", equalTo("El código venció. Pide uno nuevo."));
    }

    @Test
    void withoutSessionTheAnswerIs401() {
        given().post("/api/me/email-verification").then().statusCode(401);
        given().get("/api/me").then().statusCode(401);
    }
}
