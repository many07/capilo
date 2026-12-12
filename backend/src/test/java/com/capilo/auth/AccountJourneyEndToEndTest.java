package com.capilo.auth;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.capilo.TestData;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Spec 003 — US5 (CA-21, CA-22, SC-006) with the spec 004 flow: the two availability checks,
 * registration with a username, login by username and a business without a service list. Codes
 * are read from the database; nothing is sent to a real phone or mailbox.
 */
@QuarkusTest
class AccountJourneyEndToEndTest {

    @Inject
    MockMailbox mailbox;

    @Test
    void registerConfirmLogInAddBusinessAndValidateEmail() {
        String phone = PhoneAccounts.newPhone();
        String email = TestData.uniqueEmail("recorrido");
        mailbox.clear();

        String cedula = TestData.randomCedula();
        String username = TestData.uniqueUsername();

        given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "documentType", "CEDULA", "documentNumber", cedula))
                .post("/api/auth/register/check-identity").then().statusCode(204);
        given().contentType(ContentType.JSON).body(Map.of("username", username))
                .post("/api/auth/register/check-username").then().statusCode(204);
        Map<String, Object> body = PhoneAccounts.registration(phone, email, cedula);
        body.put("username", username);
        PhoneAccounts.register(body).then().statusCode(201);
        PhoneAccounts.confirm(phone, PhoneAccounts.phoneCode(phone).code).then().statusCode(204);
        String session = TestData.loginAs(username);

        given().cookie(TestData.SESSION_COOKIE, session).contentType(ContentType.JSON)
                .body(Map.of("name", "Salón Recorrido", "address", "Calle 5, Santiago"))
                .post("/api/businesses").then().statusCode(201);

        given().cookie(TestData.SESSION_COOKIE, session).post("/api/me/email-verification").then().statusCode(202);
        String emailCode = TestData.code(phone, VerificationCode.Purpose.EMAIL).code;
        given().cookie(TestData.SESSION_COOKIE, session).contentType(ContentType.JSON)
                .body(Map.of("code", emailCode)).post("/api/me/email-verification/confirm").then().statusCode(204);

        given().cookie(TestData.SESSION_COOKIE, session).get("/api/me").then().statusCode(200)
                .body("username", equalTo(username))
                .body("emailVerified", equalTo(true))
                .body("businesses", hasSize(1));
        // Only the email code went to the (simulated) mailbox; phone codes only exist in the database
        assertEquals(1, mailbox.getTotalMessagesSent());
        assertEquals(1, mailbox.getMailsSentTo(email).size());
    }
}
