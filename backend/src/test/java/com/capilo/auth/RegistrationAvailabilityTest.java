package com.capilo.auth;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import com.capilo.TestData;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Spec 004 — US1: availability checks of steps 1 and 2 (CA-01 to CA-06, RF-02, RF-04). */
@QuarkusTest
class RegistrationAvailabilityTest {

    static final String USERNAME_FORMAT =
            "El usuario debe tener de 3 a 30 caracteres: letras, números, punto o guion bajo, y empezar con una letra.";

    static Response checkIdentity(String email, String type, String number) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "documentType", type, "documentNumber", number))
                .post("/api/auth/register/check-identity");
    }

    static Response checkUsername(String username) {
        return given().contentType(ContentType.JSON).body(Map.of("username", username))
                .post("/api/auth/register/check-username");
    }

    static AppUser activeAccount() {
        return QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("activa"), AppUser.ROLE_MANAGER));
    }

    @Test
    void freeEmailAndDocumentPass_CA01() {
        checkIdentity(TestData.uniqueEmail("libre"), "CEDULA", TestData.randomCedula()).then().statusCode(204);
        checkIdentity(TestData.uniqueEmail("libre"), "PASSPORT", "rd123456").then().statusCode(204);
    }

    @Test
    void emailOrDocumentOfActiveAccountIsTaken_CA02() {
        AppUser active = activeAccount();
        checkIdentity(active.email.toUpperCase(), "CEDULA", TestData.randomCedula())
                .then().statusCode(409).body("field", equalTo("email"))
                .body("message", equalTo("Ya existe una cuenta con ese correo."));
        checkIdentity(TestData.uniqueEmail("otra"), "CEDULA", active.documentNumber)
                .then().statusCode(409).body("field", equalTo("documentNumber"))
                .body("message", equalTo("Ya existe una cuenta con ese documento."));
    }

    @Test
    void invalidFormatsAreRejected_CA03() {
        checkIdentity("no-es-correo", "CEDULA", TestData.randomCedula())
                .then().statusCode(400).body("field", equalTo("email"));
        checkIdentity(TestData.uniqueEmail("x"), "CEDULA", "123")
                .then().statusCode(400).body("field", equalTo("documentNumber"))
                .body("message", equalTo("La cédula debe tener 11 dígitos."));
        checkIdentity(TestData.uniqueEmail("x"), "OTRO", "123")
                .then().statusCode(400).body("field", equalTo("documentType"));
    }

    @Test
    void emailAndDocumentOfPendingAccountCountAsFree() {
        String email = TestData.uniqueEmail("pendiente");
        String cedula = TestData.randomCedula();
        PhoneAccounts.register(PhoneAccounts.registration(PhoneAccounts.newPhone(), email, cedula))
                .then().statusCode(201);
        checkIdentity(email, "CEDULA", cedula).then().statusCode(204);
    }

    @Test
    void freeUsernamePasses_CA04() {
        checkUsername(TestData.uniqueUsername()).then().statusCode(204);
        checkUsername("  Ana_" + TestData.uniqueUsername() + "  ").then().statusCode(204);
    }

    @Test
    void usernameOfActiveAccountIsTakenIgnoringCase_CA05() {
        AppUser active = activeAccount();
        checkUsername(active.username.toUpperCase()).then().statusCode(409)
                .body("field", equalTo("username"))
                .body("message", equalTo("Ese nombre de usuario ya está en uso."));
    }

    @Test
    void usernameOfPendingAccountIsTaken_CA05() {
        Map<String, Object> body = PhoneAccounts.registration(PhoneAccounts.newPhone(),
                TestData.uniqueEmail("pendiente"), TestData.randomCedula());
        PhoneAccounts.register(body).then().statusCode(201);
        checkUsername((String) body.get("username")).then().statusCode(409).body("field", equalTo("username"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1ana", "an", "ana perez", "ana-perez", "añoro", "",
            "abcdefghijabcdefghijabcdefghija"})
    void invalidUsernamesAreRejected_CA06(String username) {
        checkUsername(username).then().statusCode(400)
                .body("field", equalTo("username")).body("message", equalTo(USERNAME_FORMAT));
    }
}
