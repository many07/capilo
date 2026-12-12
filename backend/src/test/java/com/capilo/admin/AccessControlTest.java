package com.capilo.admin;

import static io.restassured.RestAssured.given;

import com.capilo.TestData;
import com.capilo.auth.AppUser;
import com.capilo.business.Business;
import com.capilo.business.BusinessAccess;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

/** CA-30, CA-31, CA-32, CA-33, CA-37: access is checked against the database on every request. */
@QuarkusTest
class AccessControlTest {

    private static final String COOKIE = "capilo-session";

    record Setup(String managerEmail, Long managerId, Long businessA, Long businessB, Long businessC) {
    }

    /** Manager with access to A and B; C belongs to nobody else relevant. */
    private Setup setup() {
        return QuarkusTransaction.requiringNew().call(() -> {
            AppUser manager = TestData.user(TestData.uniqueEmail("gestor"), AppUser.ROLE_MANAGER);
            Business a = TestData.business("Negocio A", 1);
            Business b = TestData.business("Negocio B", 1);
            Business c = TestData.business("Negocio C", 1);
            TestData.grant(a, manager);
            TestData.grant(b, manager);
            return new Setup(manager.email, manager.id, a.id, b.id, c.id);
        });
    }

    private static String login(String email) {
        return TestData.login(email);
    }

    @Test
    void managerCannotSeeOtherBusinesses_CA30() {
        Setup s = setup();
        String session = login(s.managerEmail());
        given().cookie(COOKIE, session).get("/api/businesses/" + s.businessA()).then().statusCode(200);
        given().cookie(COOKIE, session).get("/api/businesses/" + s.businessC()).then().statusCode(403);
    }

    @Test
    void revocationAppliesOnNextRequestWithOpenSession_CA31() {
        Setup s = setup();
        String session = login(s.managerEmail());
        given().cookie(COOKIE, session).get("/api/businesses/" + s.businessA()).then().statusCode(200);

        QuarkusTransaction.requiringNew().run(() ->
                BusinessAccess.delete("businessId = ?1 and userId = ?2", s.businessA(), s.managerId()));

        given().cookie(COOKIE, session).get("/api/businesses/" + s.businessA()).then().statusCode(403);
        given().cookie(COOKIE, session).get("/api/businesses/" + s.businessB()).then().statusCode(200);
    }

    @Test
    void onlyAdminsManagePermissions_CA32() {
        Setup s = setup();
        String session = login(s.managerEmail());
        given().cookie(COOKIE, session).get("/api/admin/businesses").then().statusCode(403);
        given().cookie(COOKIE, session).put("/api/admin/businesses/" + s.businessC() + "/managers/" + s.managerId())
                .then().statusCode(403);
        given().get("/api/admin/businesses").then().statusCode(401);
    }

    @Test
    void anonymousMustAuthenticate_CA33() {
        Setup s = setup();
        given().get("/api/businesses/" + s.businessA()).then().statusCode(401);
        given().get("/api/me").then().statusCode(401);
    }

    @Test
    void blockedAccountLosesOpenSessionAndCannotLogIn_CA37() {
        Setup s = setup();
        String session = login(s.managerEmail());
        given().cookie(COOKIE, session).get("/api/businesses/" + s.businessB()).then().statusCode(200);

        QuarkusTransaction.requiringNew().run(() ->
                AppUser.update("blocked = true where id = ?1", s.managerId()));

        given().cookie(COOKIE, session).get("/api/businesses/" + s.businessB()).then().statusCode(401);
        given().contentType(ContentType.URLENC)
                .formParam("login", TestData.phoneOf(s.managerEmail())).formParam("password", TestData.PASSWORD)
                .when().post("/api/auth/login")
                .then().statusCode(401);

        QuarkusTransaction.requiringNew().run(() ->
                AppUser.update("blocked = false where id = ?1", s.managerId()));
        given().cookie(COOKIE, login(s.managerEmail())).get("/api/businesses/" + s.businessB())
                .then().statusCode(200);
    }
}
