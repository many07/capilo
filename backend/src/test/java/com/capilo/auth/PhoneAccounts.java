package com.capilo.auth;

import static io.restassured.RestAssured.given;

import com.capilo.TestData;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.LinkedHashMap;
import java.util.Map;

/** Request helpers shared by the spec 003 account tests. */
final class PhoneAccounts {

    private PhoneAccounts() {
    }

    static String newPhone() {
        return QuarkusTransaction.requiringNew().call(TestData::uniquePhone);
    }

    static Map<String, Object> registration(String phone, String email, String cedula) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", TestData.uniqueUsername());
        body.put("fullName", "Ana Pérez");
        body.put("phone", phone);
        body.put("email", email);
        body.put("documentType", "CEDULA");
        body.put("documentNumber", cedula);
        body.put("password", TestData.PASSWORD);
        return body;
    }

    /** Registers a new pending account with a random phone, email and cédula; returns its phone. */
    static String registerPending() {
        String phone = newPhone();
        register(registration(phone, TestData.uniqueEmail("pendiente"), TestData.randomCedula()))
                .then().statusCode(201);
        return phone;
    }

    static Response register(Map<String, Object> body) {
        return given().contentType(ContentType.JSON).body(body).post("/api/auth/register");
    }

    static Response confirm(String phone, String code) {
        return given().contentType(ContentType.JSON).body(Map.of("phone", phone, "code", code))
                .post("/api/auth/verification/confirm");
    }

    static Response resend(String phone) {
        return given().contentType(ContentType.JSON).body(Map.of("phone", phone))
                .post("/api/auth/verification/resend");
    }

    /** Logs in with a phone or a username (spec 004, RF-06). */
    static Response login(String login, String password) {
        return given().contentType(ContentType.URLENC).formParam("login", login).formParam("password", password)
                .post("/api/auth/login");
    }

    static Response status(String login, String password) {
        return given().contentType(ContentType.JSON).body(Map.of("login", login, "password", password))
                .post("/api/auth/verification/status");
    }

    static VerificationCode phoneCode(String phone) {
        return TestData.code(phone, VerificationCode.Purpose.PHONE);
    }

    static String wrong(String code) {
        return code.equals("000000") ? "111111" : "000000";
    }

    static AppUser account(String phone) {
        return QuarkusTransaction.requiringNew().call(() -> AppUser.findByPhone(phone).orElse(null));
    }
}
