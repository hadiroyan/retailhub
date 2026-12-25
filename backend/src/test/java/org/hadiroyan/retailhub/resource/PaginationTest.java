package org.hadiroyan.retailhub.resource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.jwt.Claim;
import io.quarkus.test.security.jwt.JwtSecurity;

/** The page and size limits of every list endpoint. */
@QuarkusTest
@TestSecurity(user = "owner", roles = { "OWNER", "CUSTOMER" })
@JwtSecurity(claims = @Claim(key = "sub", value = "00000000-0000-0000-0000-000000000003"))
class PaginationTest {

    static final String STORE = "/api/v1/stores/aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

    static Stream<Arguments> invalidPages() {
        List<String> lists = List.of("/api/v1/stores", "/api/v1/products", "/api/v1/orders",
                STORE + "/products", STORE + "/products/internal", STORE + "/categories", STORE + "/employees",
                STORE + "/orders", STORE + "/suppliers", STORE + "/purchase-orders");
        return lists.stream().flatMap(path -> Stream.of(
                Arguments.of(path, "page", -1),
                Arguments.of(path, "page", Integer.MAX_VALUE),
                Arguments.of(path, "size", 0),
                Arguments.of(path, "size", 101)));
    }

    @ParameterizedTest
    @MethodSource("invalidPages")
    void should_reject_page_or_size_out_of_range(String path, String param, int value) {
        given().queryParam(param, value)
                .get(path)
                .then()
                .statusCode(400)
                .body("violations.field", contains(endsWith("." + param)));
    }

    @ParameterizedTest
    @CsvSource({ "/api/v1/stores, 0, 1", "/api/v1/stores, 1000000, 100", "/api/v1/products, 0, 100" })
    void should_accept_page_and_size_at_the_limits(String path, int page, int size) {
        given().queryParam("page", page).queryParam("size", size)
                .get(path)
                .then()
                .statusCode(200)
                .body("data.page", equalTo(page))
                .body("data.size", equalTo(size));
    }

    @Test
    void should_use_the_default_page_when_no_parameters_are_sent() {
        given().get("/api/v1/stores").then()
                .statusCode(200)
                .body("data.page", equalTo(0))
                .body("data.size", equalTo(10));
    }
}
