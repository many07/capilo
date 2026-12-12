package com.capilo.auth;

import static com.capilo.auth.PhoneAccounts.login;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import com.capilo.TestData;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Spec 004 — US2: login with the username or the phone (CA-11 to CA-14, RF-06, RF-07). */
@QuarkusTest
class LoginByUsernameOrPhoneTest {

    static AppUser activeAccount() {
        return QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("ingreso"), AppUser.ROLE_MANAGER));
    }

    @Test
    void usernameInAnyCaseLogsIn_CA11() {
        AppUser user = activeAccount();
        login(user.username, TestData.PASSWORD).then().statusCode(200);
        login(user.username.toUpperCase(), TestData.PASSWORD).then().statusCode(200);
        login("  " + user.username + " ", TestData.PASSWORD).then().statusCode(200);
    }

    @Test
    void phoneInAnyFormatLogsIn_CA12() {
        AppUser user = activeAccount();
        String p = user.phone;
        login(p, TestData.PASSWORD).then().statusCode(200);
        login(p.substring(0, 3) + "-" + p.substring(3, 6) + "-" + p.substring(6), TestData.PASSWORD)
                .then().statusCode(200);
        login("(" + p.substring(0, 3) + ") " + p.substring(3, 6) + " " + p.substring(6), TestData.PASSWORD)
                .then().statusCode(200);
    }

    @Test
    void wrongPasswordOrUnknownLoginIs401_CA13() {
        AppUser user = activeAccount();
        login(user.username, "otra-clave").then().statusCode(401);
        login(user.phone, "otra-clave").then().statusCode(401);
        login(TestData.uniqueUsername(), TestData.PASSWORD).then().statusCode(401);
        login(PhoneAccounts.newPhone(), TestData.PASSWORD).then().statusCode(401);
        login("", TestData.PASSWORD).then().statusCode(401);
    }

    @Test
    void blockedAccountCannotLogIn() {
        AppUser user = QuarkusTransaction.requiringNew().call(() -> {
            AppUser created = TestData.user(TestData.uniqueEmail("bloqueada"), AppUser.ROLE_MANAGER);
            created.blocked = true;
            return created;
        });
        login(user.username, TestData.PASSWORD).then().statusCode(401);
        login(user.phone, TestData.PASSWORD).then().statusCode(401);
    }

    @Test
    void pendingAccountCannotLogInButStatusGivesItsPhone_CA14() {
        String phone = PhoneAccounts.newPhone();
        Map<String, Object> body = PhoneAccounts.registration(phone, TestData.uniqueEmail("pendiente"),
                TestData.randomCedula());
        PhoneAccounts.register(body).then().statusCode(201);
        String username = (String) body.get("username");

        login(username, TestData.PASSWORD).then().statusCode(401);
        login(phone, TestData.PASSWORD).then().statusCode(401);
        PhoneAccounts.status(username.toUpperCase(), TestData.PASSWORD).then().statusCode(200)
                .body("pending", equalTo(true)).body("phone", equalTo(phone));
        PhoneAccounts.status(username, "otra-clave").then().statusCode(401);
    }

    @Test
    void sessionCookieFromUsernameLoginWorks() {
        AppUser user = activeAccount();
        String cookie = TestData.loginAs(user.username);
        given().cookie(TestData.SESSION_COOKIE, cookie).get("/api/me").then().statusCode(200)
                .body("phone", equalTo(user.phone));
    }
}
