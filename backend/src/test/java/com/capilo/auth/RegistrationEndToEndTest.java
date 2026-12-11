package com.capilo.auth;

import static com.capilo.auth.RegistrationVerificationTest.confirm;
import static com.capilo.auth.RegistrationVerificationTest.currentCode;
import static com.capilo.auth.RegistrationVerificationTest.register;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.capilo.TestData;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Spec 002 — US3 (CA-10, CA-11, SC-004): the whole registration runs in tests without sending real
 * emails. The mock mailbox only records messages; the code is read from the database (RF-08).
 */
@QuarkusTest
class RegistrationEndToEndTest {

    @Inject
    MockMailbox mailbox;

    @Test
    void registerReadStoredCodeConfirmAndLogIn_CA10_CA11() {
        String email = TestData.uniqueEmail("e2e");
        register(email, "Salón Punta a Punta").then().statusCode(201).body("pending", equalTo(true));

        // CA-10: nothing left for a real server; the single message stays in the mock mailbox
        List<Mail> sent = mailbox.getMailsSentTo(email);
        assertEquals(1, sent.size());
        String storedCode = currentCode(email).code;
        assertTrue(sent.get(0).getText().contains(storedCode), "the email carries the stored code");

        // CA-11: the test confirms through the normal path with the code read from the database
        confirm(email, storedCode).then().statusCode(204);
        String session = TestData.login(email);
        given().cookie(TestData.SESSION_COOKIE, session).get("/api/me")
                .then().statusCode(200).body("businesses.name", hasItem("Salón Punta a Punta"));
    }
}
