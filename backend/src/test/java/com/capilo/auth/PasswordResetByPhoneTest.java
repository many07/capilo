package com.capilo.auth;

import static com.capilo.auth.PhoneAccounts.login;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.capilo.TestData;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Spec 003 — CA-23, RF-12: password reset with a code sent to the phone. */
@QuarkusTest
class PasswordResetByPhoneTest {

    private static final String GENERIC = "Si hay una cuenta con ese teléfono, te enviamos un código.";

    private static Response request(String phone) {
        return given().contentType(ContentType.JSON).body(Map.of("phone", phone)).post("/api/auth/password-reset");
    }

    private static Response confirm(String phone, String code, String newPassword) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("phone", phone, "code", code, "newPassword", newPassword))
                .post("/api/auth/password-reset/confirm");
    }

    private static String activePhone() {
        return QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("olvido"), AppUser.ROLE_MANAGER).phone);
    }

    private static VerificationCode resetCode(String phone) {
        return TestData.code(phone, VerificationCode.Purpose.PASSWORD_RESET);
    }

    @Test
    void codeChangesThePassword_CA23() {
        String phone = activePhone();
        request(phone).then().statusCode(202).body("message", equalTo(GENERIC));
        VerificationCode code = resetCode(phone);
        assertNotNull(code);

        confirm(phone, code.code, "nueva-clave-1").then().statusCode(204);
        login(phone, "nueva-clave-1").then().statusCode(200);
        login(phone, TestData.PASSWORD).then().statusCode(401);
        // The used code cannot be used again
        confirm(phone, code.code, "otra-clave-2").then().statusCode(400);
    }

    @Test
    void pendingAndBlockedAccountsGetNoCode() {
        String pending = PhoneAccounts.registerPending();
        request(pending).then().statusCode(202).body("message", equalTo(GENERIC));
        assertNull(resetCode(pending));

        String blocked = activePhone();
        QuarkusTransaction.requiringNew().run(() -> AppUser.update("blocked = true where phone = ?1", blocked));
        request(blocked).then().statusCode(202).body("message", equalTo(GENERIC));
        assertNull(resetCode(blocked));
    }

    @Test
    void shortNewPasswordIsRejected() {
        String phone = activePhone();
        request(phone).then().statusCode(202);
        confirm(phone, resetCode(phone).code, "corta").then().statusCode(400)
                .body("field", equalTo("newPassword"))
                .body("message", equalTo("La contraseña debe tener al menos 8 caracteres."));
    }
}
