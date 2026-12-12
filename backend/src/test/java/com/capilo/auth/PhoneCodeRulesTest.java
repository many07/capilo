package com.capilo.auth;

import static com.capilo.auth.PhoneAccounts.confirm;
import static com.capilo.auth.PhoneAccounts.phoneCode;
import static com.capilo.auth.PhoneAccounts.resend;
import static com.capilo.auth.PhoneAccounts.wrong;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.capilo.TestData;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Spec 003 — CA-07 (code rules on the phone) and responses that reveal no accounts. */
@QuarkusTest
class PhoneCodeRulesTest {

    private static void moveSentAtBack(Long codeId, int seconds) {
        QuarkusTransaction.requiringNew().run(() -> VerificationCode.update(
                "sentAt = ?1 where id = ?2", com.capilo.common.PlatformClock.now().minusSeconds(seconds), codeId));
    }

    @Test
    void wrongCodeAndWrongFormat_CA07() {
        String phone = PhoneAccounts.registerPending();
        confirm(phone, wrong(phoneCode(phone).code)).then().statusCode(400)
                .body("field", equalTo("code")).body("message", equalTo("El código no es correcto."));
        confirm(phone, "12345").then().statusCode(400).body("message", equalTo("El código debe tener 6 dígitos."));
    }

    @Test
    void resendBefore60SecondsSendsNothing_CA07() {
        String phone = PhoneAccounts.registerPending();
        Long first = phoneCode(phone).id;
        resend(phone).then().statusCode(202);
        assertEquals(first, phoneCode(phone).id);
    }

    @Test
    void resendGoesBySmsAndVoidsThePreviousCode_CA07() {
        String phone = PhoneAccounts.registerPending();
        VerificationCode first = phoneCode(phone);
        moveSentAtBack(first.id, 61);

        resend(phone).then().statusCode(202);
        VerificationCode second = phoneCode(phone);
        assertNotEquals(first.id, second.id);
        assertEquals(VerificationCode.Channel.SMS, second.channel);

        if (!first.code.equals(second.code)) {
            confirm(phone, first.code).then().statusCode(400).body("message", equalTo("El código no es correcto."));
        }
        confirm(phone, second.code).then().statusCode(204);
    }

    @Test
    void expiredCode_CA07() {
        String phone = PhoneAccounts.registerPending();
        VerificationCode code = phoneCode(phone);
        QuarkusTransaction.requiringNew().run(() -> VerificationCode.update(
                "expiresAt = ?1 where id = ?2", com.capilo.common.PlatformClock.now().minusMinutes(1), code.id));
        confirm(phone, code.code).then().statusCode(400).body("message", equalTo("El código venció. Pide uno nuevo."));
    }

    @Test
    void fiveFailuresBlockTheCode_CA07() {
        String phone = PhoneAccounts.registerPending();
        String code = phoneCode(phone).code;
        for (int i = 1; i <= 4; i++) {
            confirm(phone, wrong(code)).then().statusCode(400).body("message", equalTo("El código no es correcto."));
        }
        String tooMany = "Superaste los intentos permitidos. Pide un código nuevo.";
        confirm(phone, wrong(code)).then().statusCode(400).body("message", equalTo(tooMany));
        confirm(phone, code).then().statusCode(400).body("message", equalTo(tooMany));
    }

    @Test
    void answersAreTheSameForUnknownPhones() {
        String pending = PhoneAccounts.registerPending();
        String unknown = PhoneAccounts.newPhone();
        assertEquals(resend(pending).then().statusCode(202).extract().asString(),
                resend(unknown).then().statusCode(202).extract().asString());

        String active = QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("activa"), AppUser.ROLE_MANAGER).phone);
        assertEquals(reset(active), reset(unknown));
    }

    private static String reset(String phone) {
        return given().contentType(ContentType.JSON).body(Map.of("phone", phone))
                .post("/api/auth/password-reset").then().statusCode(202).extract().asString();
    }
}
