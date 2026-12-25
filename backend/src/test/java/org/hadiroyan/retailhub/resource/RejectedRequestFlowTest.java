package org.hadiroyan.retailhub.resource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.PurchaseOrder;
import org.hadiroyan.retailhub.model.Role;
import org.hadiroyan.retailhub.model.SalesOrder;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.Supplier;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.model.UserRole;
import org.hadiroyan.retailhub.util.TestConstanst;
import org.hadiroyan.retailhub.util.TestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.jwt.Claim;
import io.quarkus.test.security.jwt.JwtSecurity;
import io.restassured.http.ContentType;

/** Requests that the database refuses must be a clear 4xx, never a 500. With the real service and database. */
@QuarkusTest
@TestSecurity(user = "owner", roles = "OWNER")
@JwtSecurity(claims = @Claim(key = "sub", value = "00000000-0000-0000-0000-000000000003"))
class RejectedRequestFlowTest {

    // The highest price that fits in products.price
    static final String MAX_PRICE = "9999999999.99";

    UUID storeId;
    UUID emptyStoreId;
    UUID supplierId;
    UUID unusedSupplierId;
    UUID productId;
    UUID orderId;
    String store;

    @BeforeEach
    void setUp() {
        QuarkusTransaction.requiringNew().run(() -> {
            Store withOrders = TestData.store("ACTIVE");
            Store empty = TestData.store("ACTIVE");
            Role owner = Role.find("name", "OWNER").firstResult();
            new UserRole(User.findById(TestConstanst.OWNER_ID), owner, withOrders.id).persist();
            Supplier supplier = TestData.supplier(withOrders, "Used");

            storeId = withOrders.id;
            emptyStoreId = empty.id;
            supplierId = supplier.id;
            unusedSupplierId = TestData.supplier(withOrders, "Unused").id;
            Product product = TestData.product(withOrders, null, "Laptop", 9_999_999_999L, "ACTIVE");
            product.stockQuantity = Integer.MAX_VALUE;
            productId = product.id;
            orderId = TestData.order(withOrders, TestConstanst.CUSTOMER_ID, "PROCESSING").id;
            TestData.purchaseOrder(withOrders, supplier, "PENDING");
            store = "/api/v1/stores/" + storeId;
        });
    }

    @AfterEach
    void cleanUp() {
        QuarkusTransaction.requiringNew().run(() -> {
            SalesOrder.delete("store.id", storeId);
            PurchaseOrder.delete("store.id", storeId);
            UserRole.delete("storeId", storeId);
            Store.delete("id IN ?1", List.of(storeId, emptyStoreId));
        });
    }

    @Test
    void should_delete_unused_supplier_but_keep_supplier_with_purchase_orders() {
        given().delete(store + "/suppliers/" + unusedSupplierId).then().statusCode(200);
        given().delete(store + "/suppliers/" + supplierId).then()
                .statusCode(409)
                .body("message", containsString("purchase order"));

        assertEquals(List.of(supplierId), QuarkusTransaction.requiringNew().call(
                () -> Supplier.<Supplier>list("store.id", storeId).stream().map(s -> s.id).toList()));
    }

    @Test
    void should_delete_empty_store_but_keep_store_with_orders() {
        given().delete("/api/v1/stores/" + emptyStoreId).then().statusCode(200);
        given().delete(store).then().statusCode(409).body("message", containsString("orders"));

        assertEquals(1, QuarkusTransaction.requiringNew()
                .call(() -> Store.count("id IN ?1", List.of(storeId, emptyStoreId))));
    }

    @Test
    void should_accept_the_highest_price() {
        given().contentType(ContentType.JSON).body(product(MAX_PRICE, MAX_PRICE))
                .post(store + "/products")
                .then().statusCode(201);
    }

    static Stream<Arguments> invalidValues() {
        String longEmail = "a@" + ("b".repeat(60) + ".").repeat(4) + "example.com";
        return Stream.of(
                Arguments.of("/products", product("10000000000", "1"), "Price is too high"),
                Arguments.of("/products", product("1", "10000000000"), "Cost price is too high"),
                Arguments.of("/employees", employee("a".repeat(300)),
                        "Full name must be between 2 and 255 characters"),
                Arguments.of("/suppliers", Map.of("name", "PT Maju", "email", longEmail),
                        "Email must not exceed 255 characters"));
    }

    @ParameterizedTest
    @MethodSource("invalidValues")
    void should_reject_values_that_do_not_fit_in_the_database(String path, Map<String, Object> body, String message) {
        given().contentType(ContentType.JSON).body(body)
                .post(store + path)
                .then()
                .statusCode(400)
                .body("violations.message", contains(message));
    }

    @Test
    void should_reject_long_tracking_number() {
        given().contentType(ContentType.JSON)
                .body(Map.of("status", "SHIPPED", "trackingNumber", "1".repeat(101)))
                .patch(store + "/orders/" + orderId + "/status")
                .then()
                .statusCode(400)
                .body("violations.message", contains("Tracking number must not exceed 100 characters"));

        assertEquals("PROCESSING", QuarkusTransaction.requiringNew()
                .call(() -> SalesOrder.<SalesOrder>findById(orderId).status));
    }

    @Test
    void should_reject_purchase_order_when_the_total_is_too_large() {
        given().contentType(ContentType.JSON)
                .body(Map.of("supplierId", supplierId, "items",
                        List.of(Map.of("productId", productId, "quantity", Integer.MAX_VALUE, "unitPrice", 9_999_999_999L))))
                .post(store + "/purchase-orders")
                .then().statusCode(400).body("message", containsString("too large"));

        assertEquals(1, QuarkusTransaction.requiringNew().call(() -> PurchaseOrder.count("store.id", storeId)));
    }

    @Test
    @TestSecurity(user = TestConstanst.CUSTOMER_EMAIL, roles = "CUSTOMER")
    @JwtSecurity(claims = {
            @Claim(key = "sub", value = "00000000-0000-0000-0000-000000000002"),
            @Claim(key = "upn", value = TestConstanst.CUSTOMER_EMAIL) })
    void should_reject_order_when_the_total_is_too_large() {
        given().contentType(ContentType.JSON)
                .body(Map.of("storeId", storeId, "recipientName", "Budi", "phone", "0812", "shippingAddress", "Jakarta",
                        "items", List.of(Map.of("productId", productId, "quantity", Integer.MAX_VALUE))))
                .post("/api/v1/orders")
                .then().statusCode(400).body("message", containsString("too large"));

        assertEquals(1, QuarkusTransaction.requiringNew().call(() -> SalesOrder.count("store.id", storeId)));
    }

    private static Map<String, Object> product(String price, String costPrice) {
        return Map.of("sku", "SKU-MAX", "name", "Laptop", "price", price, "costPrice", costPrice);
    }

    private static Map<String, Object> employee(String fullName) {
        return Map.of("email", "dodi@test.com", "fullName", fullName, "password", "password123", "role", "STAFF");
    }
}
