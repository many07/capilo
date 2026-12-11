package com.capilo.auth;

import static com.capilo.auth.RegistrationVerificationTest.confirm;
import static com.capilo.auth.RegistrationVerificationTest.currentCode;
import static com.capilo.auth.RegistrationVerificationTest.register;
import static com.capilo.auth.RegistrationVerificationTest.wrongCode;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.capilo.TestData;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Spec 002 — US2: CA-06, CA-07, CA-08, CA-09 and the resend answer that reveals nothing. */
@QuarkusTest
class VerificationResendTest {

    private static final String RESEND_MESSAGE =
            "Si hay una cuenta pendiente con ese correo, te enviamos un código nuevo.";

    static ValidatableResponse resend(String email) {
        return given().contentType(ContentType.JSON).body(Map.of("email", email))
                .post("/api/auth/verification/resend").then();
    }

    /** Moves the current code's send time back, as if more than 60 seconds had passed. */
    static void ageCurrentCode(String email, long seconds) {
        Long id = currentCode(email).id;
        QuarkusTransaction.requiringNew().run(() -> {
            EmailVerificationCode code = EmailVerificationCode.findById(id);
            code.sentAt = code.sentAt.minusSeconds(seconds);
        });
    }

    static long codeCount(String email) {
        return QuarkusTransaction.requiringNew().call(() ->
                EmailVerificationCode.count("userId", AppUser.findByEmail(email).orElseThrow().id));
    }

    @Test
    void newCodeReplacesThePreviousOne_CA06() {
        String email = TestData.uniqueEmail("reenvio");
        register(email, "Salón Reenvío").then().statusCode(201);
        String first = currentCode(email).code;
        Long firstId = currentCode(email).id;
        ageCurrentCode(email, 61);

        resend(email).statusCode(202).body("message", equalTo(RESEND_MESSAGE));
        EmailVerificationCode second = currentCode(email);
        assertNotEquals(firstId, second.id);

        if (!first.equals(second.code)) {
            confirm(email, first).then().statusCode(400).body("message", equalTo("El código no es correcto."));
        }
        confirm(email, second.code).then().statusCode(204);
    }

    @Test
    void resendWithinSixtySecondsSendsNothing_CA07() {
        String email = TestData.uniqueEmail("espera");
        register(email, "Salón Espera").then().statusCode(201);
        resend(email).statusCode(202).body("message", equalTo(RESEND_MESSAGE));
        assertEquals(1, codeCount(email));
    }

    @Test
    void expiredCodeIsRejected_CA08() {
        String email = TestData.uniqueEmail("vencido");
        register(email, "Salón Vencido").then().statusCode(201);
        EmailVerificationCode code = currentCode(email);
        QuarkusTransaction.requiringNew().run(() -> {
            EmailVerificationCode stored = EmailVerificationCode.findById(code.id);
            stored.expiresAt = stored.sentAt.minusMinutes(1);
        });
        confirm(email, code.code).then().statusCode(400).body("message", equalTo("El código venció. Pide uno nuevo."));
    }

    @Test
    void fiveFailuresVoidTheCodeEvenForTheRightOne_CA09() {
        String email = TestData.uniqueEmail("intentos");
        register(email, "Salón Intentos").then().statusCode(201);
        String code = currentCode(email).code;
        String wrong = wrongCode(code);
        for (int i = 1; i <= 4; i++) {
            confirm(email, wrong).then().statusCode(400).body("message", equalTo("El código no es correcto."));
        }
        confirm(email, wrong).then().statusCode(400)
                .body("message", equalTo("Superaste los intentos permitidos. Pide un código nuevo."));
        confirm(email, code).then().statusCode(400)
                .body("message", equalTo("Superaste los intentos permitidos. Pide un código nuevo."));

        ageCurrentCode(email, 61);
        resend(email).statusCode(202);
        confirm(email, currentCode(email).code).then().statusCode(204);
    }

    @Test
    void resendAnswersTheSameForUnknownAndVerifiedEmails() {
        resend(TestData.uniqueEmail("nadie")).statusCode(202).body("message", equalTo(RESEND_MESSAGE));
        String verified = TestData.uniqueEmail("verificado");
        QuarkusTransaction.requiringNew().run(() -> TestData.user(verified, AppUser.ROLE_MANAGER));
        resend(verified).statusCode(202).body("message", equalTo(RESEND_MESSAGE));
        assertEquals(0, codeCount(verified));
    }
}
