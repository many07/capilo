package com.capilo.auth;

import static com.capilo.auth.PhoneAccounts.account;
import static com.capilo.auth.PhoneAccounts.confirm;
import static com.capilo.auth.PhoneAccounts.login;
import static com.capilo.auth.PhoneAccounts.newPhone;
import static com.capilo.auth.PhoneAccounts.phoneCode;
import static com.capilo.auth.PhoneAccounts.register;
import static com.capilo.auth.PhoneAccounts.registration;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.capilo.TestData;
import com.capilo.business.BusinessAccess;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Spec 003 — US1: CA-01 to CA-06, RF-07 and research §5. */
@QuarkusTest
class PhoneRegistrationTest {

    @Test
    void registerSendsPhoneCodeAndCreatesNoBusiness_CA01() {
        String phone = newPhone();
        register(registration(phone.substring(0, 3) + "-" + phone.substring(3, 6) + "-" + phone.substring(6),
                TestData.uniqueEmail("ana"), TestData.randomCedula()))
                .then().statusCode(201)
                .body("phone", equalTo(phone))
                .body("channel", equalTo("WHATSAPP"))
                .body("pending", equalTo(true));

        AppUser user = account(phone);
        assertFalse(user.phoneVerified);
        assertEquals("Ana Pérez", user.fullName);
        assertEquals(0L, (long) QuarkusTransaction.requiringNew().call(() -> BusinessAccess.count("userId", user.id)));
        assertEquals(VerificationCode.Channel.WHATSAPP, phoneCode(phone).channel);
    }

    @Test
    void confirmedCodeActivatesAccountAndAllowsLogin_CA02() {
        String phone = PhoneAccounts.registerPending();
        confirm(phone, phoneCode(phone).code).then().statusCode(204);

        String session = TestData.loginWithPhone(phone);
        given().cookie(TestData.SESSION_COOKIE, session).get("/api/me").then().statusCode(200)
                .body("phone", equalTo(phone))
                .body("fullName", equalTo("Ana Pérez"))
                .body("emailVerified", equalTo(false));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "fullName       |              | Escribe tu nombre completo.",
            "fullName       | A            | Escribe tu nombre completo.",
            "phone          | 8005551234   | Escribe un teléfono dominicano de 10 dígitos (809, 829 u 849).",
            "phone          | +34600000000 | Escribe un teléfono dominicano de 10 dígitos (809, 829 u 849).",
            "email          | no-es-correo | Ingresa un correo válido.",
            "documentNumber | 123          | La cédula debe tener 11 dígitos.",
            "password       | corta        | La contraseña debe tener al menos 8 caracteres."})
    void invalidFieldsAreRejected_CA03(String field, String value, String message) {
        Map<String, Object> body = registration(newPhone(), TestData.uniqueEmail("ana"), TestData.randomCedula());
        body.put(field, value == null ? "" : value);
        register(body).then().statusCode(400).body("field", equalTo(field)).body("message", equalTo(message));
    }

    @Test
    void invalidPassportIsRejected_CA03() {
        Map<String, Object> body = registration(newPhone(), TestData.uniqueEmail("ana"), "AB-1");
        body.put("documentType", "PASSPORT");
        register(body).then().statusCode(400).body("field", equalTo("documentNumber"))
                .body("message", equalTo("El pasaporte debe tener de 6 a 20 letras o números."));
    }

    @Test
    void dataOfAnActiveAccountIsRejected_CA04() {
        AppUser active = QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("activa"), AppUser.ROLE_MANAGER));

        register(registration(active.phone, TestData.uniqueEmail("otra"), TestData.randomCedula()))
                .then().statusCode(409).body("message", equalTo("Ya existe una cuenta con ese teléfono."));
        register(registration(newPhone(), active.email.toUpperCase(), TestData.randomCedula()))
                .then().statusCode(409).body("message", equalTo("Ya existe una cuenta con ese correo."));
        register(registration(newPhone(), TestData.uniqueEmail("otra"), active.documentNumber))
                .then().statusCode(409).body("message", equalTo("Ya existe una cuenta con ese documento."));
    }

    @Test
    void registeringAPendingPhoneAgainReplacesItsData_RF07() {
        String phone = PhoneAccounts.registerPending();
        Long firstCodeId = phoneCode(phone).id;
        String newEmail = TestData.uniqueEmail("nueva");
        Map<String, Object> body = registration(phone, newEmail, TestData.randomCedula());
        body.put("fullName", "  Ana Nueva  ");
        register(body).then().statusCode(201).body("pending", equalTo(true));

        AppUser user = account(phone);
        assertEquals("Ana Nueva", user.fullName);
        assertEquals(newEmail, user.email);
        assertEquals(1L, (long) QuarkusTransaction.requiringNew().call(() -> AppUser.count("phone", phone)));
        // Within 60 seconds no new code is sent (RF-05)
        assertEquals(firstCodeId, phoneCode(phone).id);
    }

    @Test
    void confirmingRemovesOtherPendingAccountsWithTheSameEmail_research5() {
        String email = TestData.uniqueEmail("compartido");
        String first = newPhone();
        register(registration(first, email, TestData.randomCedula())).then().statusCode(201);
        String second = newPhone();
        register(registration(second, email, TestData.randomCedula())).then().statusCode(201);

        confirm(first, phoneCode(first).code).then().statusCode(204);
        assertNull(account(second));
    }

    @Test
    void confirmingFailsWhenAnActiveAccountTookTheDocument_research5() {
        String cedula = TestData.randomCedula();
        String phone = newPhone();
        register(registration(phone, TestData.uniqueEmail("tarde"), cedula)).then().statusCode(201);
        QuarkusTransaction.requiringNew().run(() -> {
            AppUser other = TestData.user(TestData.uniqueEmail("primera"), AppUser.ROLE_MANAGER);
            other.documentNumber = cedula;
        });

        confirm(phone, phoneCode(phone).code).then().statusCode(409)
                .body("message", equalTo("Ya existe una cuenta con ese documento."));
        assertFalse(account(phone).phoneVerified);
    }

    /** Spec 004: the username is stored in lowercase (RF-04). */
    @Test
    void usernameIsStoredInLowercase() {
        String phone = newPhone();
        Map<String, Object> body = registration(phone, TestData.uniqueEmail("ana"), TestData.randomCedula());
        String username = (String) body.get("username");
        body.put("username", "  " + username.toUpperCase() + " ");
        register(body).then().statusCode(201);
        assertEquals(username, account(phone).username);
    }

    /** Spec 004, CA-09: a username another account took meanwhile, even pending, fails at step 3. */
    @Test
    void usernameTakenMeanwhileFailsWithItsField_CA09() {
        Map<String, Object> first = registration(newPhone(), TestData.uniqueEmail("a"), TestData.randomCedula());
        register(first).then().statusCode(201);

        Map<String, Object> second = registration(newPhone(), TestData.uniqueEmail("b"), TestData.randomCedula());
        second.put("username", first.get("username"));
        register(second).then().statusCode(409)
                .body("field", equalTo("username"))
                .body("message", equalTo("Ese nombre de usuario ya está en uso."));
    }

    /** Spec 004, CA-09: email and document conflicts also say which field. */
    @Test
    void emailAndDocumentConflictsCarryTheirField_CA09() {
        AppUser active = QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("activa"), AppUser.ROLE_MANAGER));
        register(registration(newPhone(), active.email, TestData.randomCedula()))
                .then().statusCode(409).body("field", equalTo("email"));
        register(registration(newPhone(), TestData.uniqueEmail("c"), active.documentNumber))
                .then().statusCode(409).body("field", equalTo("documentNumber"));
    }

    /** Spec 004, CA-10: the phone of an active account. */
    @Test
    void takenPhoneCarriesItsField_CA10() {
        AppUser active = QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("activa"), AppUser.ROLE_MANAGER));
        register(registration(active.phone, TestData.uniqueEmail("d"), TestData.randomCedula()))
                .then().statusCode(409).body("field", equalTo("phone"))
                .body("message", equalTo("Ya existe una cuenta con ese teléfono."));
    }

    /** Spec 004: re-registering a pending phone may keep its own username or change it to a free one. */
    @Test
    void reRegisteringPendingPhoneKeepsOrChangesItsUsername() {
        String phone = newPhone();
        Map<String, Object> body = registration(phone, TestData.uniqueEmail("e"), TestData.randomCedula());
        register(body).then().statusCode(201);
        register(body).then().statusCode(201);

        String other = TestData.uniqueUsername();
        body.put("username", other);
        register(body).then().statusCode(201);
        assertEquals(other, account(phone).username);
    }

    @Test
    void pendingAccountCannotLogInAndStatusSaysPending_CA05() {
        String phone = PhoneAccounts.registerPending();
        login(phone, TestData.PASSWORD).then().statusCode(401);

        PhoneAccounts.status(phone, TestData.PASSWORD).then().statusCode(200)
                .body("pending", equalTo(true)).body("phone", equalTo(phone));
        PhoneAccounts.status(phone, "otra-clave").then().statusCode(401);
    }

    /**
     * CA-06: the login form sends the 10 digits; the frontend normalizes what the person typed
     * (research §2, DominicanPhoneTest covers the formats). Wrong data gets 401.
     */
    @Test
    void activeAccountLogsInWithItsPhone_CA06() {
        AppUser user = QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("ingreso"), AppUser.ROLE_MANAGER));
        login(user.phone, TestData.PASSWORD).then().statusCode(200);
        login(user.phone, "otra-clave").then().statusCode(401);
        login(newPhone(), TestData.PASSWORD).then().statusCode(401);
    }
}
