package com.capilo.admin;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

import com.capilo.TestData;
import com.capilo.auth.AppUser;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

/** Spec 004 — US4: the username in "Mi perfil" and in the administrator's lists (CA-19 to CA-21). */
@QuarkusTest
class UsernameVisibleTest {

    @Test
    void profileReturnsTheUsername_CA19_CA20() {
        AppUser user = QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("perfil"), AppUser.ROLE_MANAGER));
        given().cookie(TestData.SESSION_COOKIE, TestData.loginAs(user.username)).get("/api/me").then()
                .statusCode(200).body("username", equalTo(user.username));
    }

    @Test
    void adminSeesEachManagersUsername_CA21() {
        AppUser manager = QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("gestora"), AppUser.ROLE_MANAGER));
        AppUser admin = QuarkusTransaction.requiringNew()
                .call(() -> TestData.user(TestData.uniqueEmail("admin"), AppUser.ROLE_ADMIN));
        given().cookie(TestData.SESSION_COOKIE, TestData.loginAs(admin.username)).get("/api/admin/managers")
                .then().statusCode(200).body("username", hasItem(manager.username));
    }
}
