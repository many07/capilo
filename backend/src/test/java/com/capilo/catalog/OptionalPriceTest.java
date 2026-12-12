package com.capilo.catalog;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import com.capilo.TestData;
import com.capilo.auth.AppUser;
import com.capilo.business.Business;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Spec 003 — RF-17: the service price is optional. */
@QuarkusTest
class OptionalPriceTest {

    record Setup(String email, Long businessId, String slug) {
    }

    private static Setup setup() {
        return QuarkusTransaction.requiringNew().call(() -> {
            AppUser manager = TestData.user(TestData.uniqueEmail("precio"), AppUser.ROLE_MANAGER);
            Business business = TestData.business("Salón Precio", 1);
            TestData.grant(business, manager);
            return new Setup(manager.email, business.id, business.slug);
        });
    }

    private static Map<String, Object> service(Object price) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", "Peinado");
        body.put("durationMinutes", 30);
        body.put("price", price);
        return body;
    }

    @Test
    void priceCanBeEmptyAndNegativeIsRejected() {
        Setup s = setup();
        String session = TestData.login(s.email());
        String base = "/api/businesses/" + s.businessId() + "/services";

        int id = given().cookie(TestData.SESSION_COOKIE, session).contentType(ContentType.JSON).body(service(null))
                .post(base).then().statusCode(201).body("price", nullValue()).extract().path("id");
        given().cookie(TestData.SESSION_COOKIE, session).contentType(ContentType.JSON).body(service(250))
                .put(base + "/" + id).then().statusCode(200).body("price", equalTo(250));
        given().cookie(TestData.SESSION_COOKIE, session).contentType(ContentType.JSON).body(service(null))
                .put(base + "/" + id).then().statusCode(200).body("price", nullValue());
        given().cookie(TestData.SESSION_COOKIE, session).contentType(ContentType.JSON).body(service(-5))
                .post(base).then().statusCode(400).body("field", equalTo("price"));

        given().get("/api/public/businesses/" + s.slug()).then().statusCode(200)
                .body("services[0].price", nullValue());
    }
}
