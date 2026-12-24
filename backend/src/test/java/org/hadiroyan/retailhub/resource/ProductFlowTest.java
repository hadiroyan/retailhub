package org.hadiroyan.retailhub.resource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;

import org.hadiroyan.retailhub.model.Product;
import org.hadiroyan.retailhub.model.Role;
import org.hadiroyan.retailhub.model.SalesOrder;
import org.hadiroyan.retailhub.model.SalesOrderItem;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.model.UserRole;
import org.hadiroyan.retailhub.util.TestConstanst;
import org.hadiroyan.retailhub.util.TestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.jwt.Claim;
import io.quarkus.test.security.jwt.JwtSecurity;

/** Product endpoints with the real service and database. */
@QuarkusTest
class ProductFlowTest {

    // Same value as TestConstanst.OWNER_ID, an annotation needs a constant
    private static final String OWNER_ID = "00000000-0000-0000-0000-000000000003";

    Product ordered;
    Product draft;
    UUID orderId;
    String products;

    @BeforeEach
    void setUp() {
        QuarkusTransaction.requiringNew().run(() -> {
            Store store = TestData.store("ACTIVE");
            new UserRole(User.findById(TestConstanst.OWNER_ID), Role.find("name", "OWNER").firstResult(), store.id)
                    .persist();
            ordered = TestData.product(store, null, "Ordered", 100, "ACTIVE");
            draft = TestData.product(store, null, "Draft", 100, "DRAFT");

            SalesOrder order = TestData.order(store, TestConstanst.CUSTOMER_ID, "PENDING");
            SalesOrderItem item = new SalesOrderItem();
            item.salesOrder = order;
            item.product = ordered;
            item.quantity = 1;
            item.unitPrice = ordered.price;
            item.subtotal = ordered.price;
            item.persist();

            orderId = order.id;
            products = "/api/v1/stores/" + store.id + "/products";
        });
    }

    @AfterEach
    void cleanUp() {
        QuarkusTransaction.requiringNew().run(() -> {
            SalesOrder.deleteById(orderId);
            UserRole.delete("storeId", ordered.store.id);
            Store.deleteById(ordered.store.id);
        });
    }

    @Test
    void should_not_show_draft_products_to_the_public() {
        given().get(products).then()
                .statusCode(200)
                .body("data.content.name", contains("Ordered"))
                .body("data.totalElements", equalTo(1));

        given().get(products + "/" + ordered.sku).then().statusCode(200);
        given().get(products + "/" + draft.sku).then().statusCode(404);
    }

    @ParameterizedTest
    @ValueSource(strings = { "SUSPEND", "CLOSED" })
    void should_not_show_products_of_an_inactive_store_to_the_public(String status) {
        setStoreStatus(status);

        given().get(products).then().statusCode(404);
        given().get(products + "/" + ordered.sku).then().statusCode(404);
    }

    @Test
    @TestSecurity(user = "owner", roles = "OWNER")
    @JwtSecurity(claims = @Claim(key = "sub", value = OWNER_ID))
    void should_show_products_of_a_suspended_store_to_the_owner() {
        setStoreStatus("SUSPEND");

        given().get(products + "/internal").then().statusCode(200).body("data.totalElements", equalTo(2));
        given().get(products + "/" + ordered.sku + "/detail").then().statusCode(200);
    }

    @Test
    void should_not_show_the_owner_email_to_the_public() {
        given().get("/api/v1/stores/" + ordered.store.slug).then()
                .statusCode(200)
                .body("data.owner.fullName", notNullValue())
                .body("data.owner", not(hasKey("email")));

        given().get("/api/v1/stores").then()
                .statusCode(200)
                .body("data.content.owner", everyItem(not(hasKey("email"))));
    }

    private void setStoreStatus(String status) {
        QuarkusTransaction.requiringNew()
                .run(() -> Store.update("status = ?1 WHERE id = ?2", status, ordered.store.id));
    }

    @Test
    @TestSecurity(user = "owner", roles = "OWNER")
    @JwtSecurity(claims = @Claim(key = "sub", value = OWNER_ID))
    void should_show_draft_products_to_the_owner() {
        given().get(products + "/internal").then()
                .statusCode(200)
                .body("data.content.name", contains("Draft", "Ordered"));

        given().get(products + "/" + draft.sku + "/detail").then().statusCode(200);
    }

    @Test
    @TestSecurity(user = "owner", roles = "OWNER")
    @JwtSecurity(claims = @Claim(key = "sub", value = OWNER_ID))
    void should_delete_unused_product_but_keep_ordered_product() {
        given().delete(products + "/" + draft.id).then().statusCode(200);
        given().delete(products + "/" + ordered.id).then()
                .statusCode(409)
                .body("message", containsString("used in an order"));

        assertEquals(0, countById(draft.id));
        assertEquals(1, countById(ordered.id));
    }

    private long countById(UUID productId) {
        return QuarkusTransaction.requiringNew().call(() -> Product.count("id", productId));
    }
}
