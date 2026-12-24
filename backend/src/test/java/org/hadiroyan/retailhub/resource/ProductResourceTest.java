package org.hadiroyan.retailhub.resource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.PagedResponse;
import org.hadiroyan.retailhub.dto.response.ProductDetailResponse;
import org.hadiroyan.retailhub.dto.response.ProductResponse;
import org.hadiroyan.retailhub.service.ProductService;
import org.hadiroyan.retailhub.utils.CurrentUserUtil;
import org.junit.jupiter.api.Test;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;
import org.hadiroyan.retailhub.exception.ConflictException;
import org.hadiroyan.retailhub.exception.NotFoundException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@QuarkusTest
public class ProductResourceTest {

    @InjectMock
    ProductService productService;

    @InjectMock
    CurrentUserUtil currentUser;

    UUID storeId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");
    UUID productId = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");

    // Create product
    @Test
    @TestSecurity(user = "11111111-1111-1111-1111-111111111111", roles = "OWNER")
    void should_create_product_success() {
        ProductDetailResponse response = new ProductDetailResponse();
        response.sku = "SKU-001";
        response.name = "iPhone 15";
        response.costPrice = BigDecimal.valueOf(12000);

        when(currentUser.getUserId()).thenReturn(userId);
        when(productService.createProduct(eq(storeId), eq(userId), any()))
                .thenReturn(response);

        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "sku": "SKU-001",
                            "name": "iPhone 15",
                            "price": 15000
                        }
                        """)
                .when()
                .post("/api/v1/stores/" + storeId + "/products")
                .then()
                .statusCode(201)
                .body("data.sku", equalTo("SKU-001"))
                .body("data.name", equalTo("iPhone 15"))
                .body("data.costPrice", notNullValue());
    }

    @Test
    void should_failed_create_product_unauthorized() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "sku": "SKU-001",
                            "name": "iPhone 15",
                            "price": 15000
                        }
                        """)
                .when()
                .post("/api/v1/stores/" + storeId + "/products")
                .then()
                .statusCode(401);
    }

    @Test
    @TestSecurity(user = "staff@example.com", roles = "STAFF")
    void should_failed_create_product_forbidden_for_staff() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "sku": "SKU-001",
                            "name": "iPhone 15",
                            "price": 15000
                        }
                        """)
                .when()
                .post("/api/v1/stores/" + storeId + "/products")
                .then()
                .statusCode(403);
    }

    // Get list products (public)
    @Test
    void should_return_product_list_success() {
        ProductResponse product = new ProductResponse();
        product.sku = "SKU-001";
        product.name = "iPhone 15";

        when(productService.listProducts(storeId, null, null, null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(product), 0, 10, 1));

        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products")
                .then()
                .statusCode(200)
                .body("data.content[0].name", equalTo("iPhone 15"))
                .body("data.content[0].costPrice", nullValue());
    }

    @Test
    void should_filter_products_by_name() {
        ProductResponse product = new ProductResponse();
        product.name = "iPhone 15";

        when(productService.listProducts(storeId, "iphone", null, null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(product), 0, 10, 1));

        given()
                .queryParam("name", "iphone")
                .when()
                .get("/api/v1/stores/" + storeId + "/products")
                .then()
                .statusCode(200)
                .body("data.content", hasSize(1));
    }

    // Get product by SKU (public)
    @Test
    void should_get_product_by_sku_success() {
        ProductResponse response = new ProductResponse();
        response.sku = "SKU-001";
        response.name = "iPhone 15";

        when(productService.getProductBySku(storeId, "SKU-001")).thenReturn(response);

        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products/SKU-001")
                .then()
                .statusCode(200)
                .body("data.sku", equalTo("SKU-001"))
                .body("data.costPrice", nullValue());
    }

    // Get product (Internal)

    @Test
    @TestSecurity(user = "11111111-1111-1111-1111-111111111111", roles = "OWNER")
    void should_get_product_detail_success_for_owner() {
        ProductDetailResponse response = new ProductDetailResponse();
        response.sku = "SKU-001";
        response.name = "iPhone 15";
        response.costPrice = BigDecimal.valueOf(12000);

        when(currentUser.getUserId()).thenReturn(userId);
        when(productService.getProductDetail(storeId, "SKU-001", userId)).thenReturn(response);

        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products/SKU-001/detail")
                .then()
                .statusCode(200)
                .body("data.costPrice", notNullValue()); // with costPrice in response
    }

    @Test
    void should_failed_get_product_detail_unauthorized() {
        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products/SKU-001/detail")
                .then()
                .statusCode(401);
    }

    @Test
    @TestSecurity(user = "customer@example.com", roles = "CUSTOMER")
    void should_failed_get_product_detail_forbidden_for_customer() {
        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products/SKU-001/detail")
                .then()
                .statusCode(403);
    }

    // Update product
    @Test
    @TestSecurity(user = "11111111-1111-1111-1111-111111111111", roles = "OWNER")
    void should_update_product_success() {
        ProductDetailResponse response = new ProductDetailResponse();
        response.name = "iPhone 15 Pro";

        when(currentUser.getUserId()).thenReturn(userId);
        when(productService.updateProduct(eq(storeId), eq(productId), eq(userId), any()))
                .thenReturn(response);

        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "name": "iPhone 15 Pro",
                            "price": 18000
                        }
                        """)
                .when()
                .put("/api/v1/stores/" + storeId + "/products/" + productId)
                .then()
                .statusCode(200)
                .body("data.name", equalTo("iPhone 15 Pro"));
    }

    @Test
    void should_failed_update_product_unauthorized() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "name": "iPhone 15 Pro",
                            "price": 18000
                        }
                        """)
                .when()
                .put("/api/v1/stores/" + storeId + "/products/" + productId)
                .then()
                .statusCode(401);
    }

    // Delete product
    @Test
    @TestSecurity(user = "11111111-1111-1111-1111-111111111111", roles = "OWNER")
    void should_delete_product_success() {
        when(currentUser.getUserId()).thenReturn(userId);
        doNothing().when(productService).deleteProduct(storeId, productId, userId);

        given()
                .when()
                .delete("/api/v1/stores/" + storeId + "/products/" + productId)
                .then()
                .statusCode(200)
                .body("message", equalTo("Product deleted successfully"));
    }

    @Test
    @TestSecurity(user = "11111111-1111-1111-1111-111111111111", roles = "OWNER")
    void should_return_409_when_deleting_product_used_in_an_order() {
        when(currentUser.getUserId()).thenReturn(userId);
        doThrow(new ConflictException("Product is used in an order"))
                .when(productService).deleteProduct(storeId, productId, userId);

        given()
                .when()
                .delete("/api/v1/stores/" + storeId + "/products/" + productId)
                .then()
                .statusCode(409)
                .body("message", equalTo("Product is used in an order"));
    }

    @Test
    void should_failed_delete_product_unauthorized() {
        given()
                .when()
                .delete("/api/v1/stores/" + storeId + "/products/" + productId)
                .then()
                .statusCode(401);
    }

    // List products (internal)
    @Test
    @TestSecurity(user = "staff@example.com", roles = "STAFF")
    void should_list_products_internal_success_for_staff() {
        ProductDetailResponse product = new ProductDetailResponse();
        product.costPrice = BigDecimal.valueOf(12000);

        when(currentUser.getUserId()).thenReturn(userId);
        when(productService.listProductsInternal(storeId, userId, null, null, null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(product), 0, 10, 1));

        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products/internal")
                .then()
                .statusCode(200)
                .body("data.content[0].costPrice", equalTo(12000));
    }

    @Test
    void should_failed_list_products_internal_unauthorized() {
        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products/internal")
                .then()
                .statusCode(401);

        verifyNoInteractions(productService);
    }

    @Test
    @TestSecurity(user = "customer@example.com", roles = "CUSTOMER")
    void should_failed_list_products_internal_forbidden_for_customer() {
        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products/internal")
                .then()
                .statusCode(403);

        verifyNoInteractions(productService);
    }

    // Low stock count
    @Test
    @TestSecurity(user = "staff@example.com", roles = "STAFF")
    void should_count_low_stock_for_staff() {
        when(currentUser.getUserId()).thenReturn(userId);
        when(productService.countLowStock(storeId, userId)).thenReturn(12L);

        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products/internal/low-stock-count")
                .then()
                .statusCode(200)
                .body("data", equalTo(12));
    }

    @Test
    @TestSecurity(user = "customer@example.com", roles = "CUSTOMER")
    void should_not_count_low_stock_for_customer() {
        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products/internal/low-stock-count")
                .then()
                .statusCode(403);

        verifyNoInteractions(productService);
    }

    // Negative
    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{ \"name\": \"iPhone 15\", \"price\": 15000 }",
            "{ \"sku\": \"SKU-001\", \"name\": \"\", \"price\": 15000 }",
            "{ \"sku\": \"SKU-001\", \"name\": \"iPhone 15\", \"price\": -5 }",
            "{ \"sku\": \"SKU-001\", \"name\": \"iPhone 15\", \"price\": 15000, \"stockQuantity\": -3 }",
            "{ \"sku\": \"SKU-001\", \"name\": \"iPhone 15\", \"price\": 15000, \"status\": \"UNKNOWN\" }" })
    @TestSecurity(user = "11111111-1111-1111-1111-111111111111", roles = "OWNER")
    void should_return_400_when_creating_product_with_invalid_data(String body) {
        given()
                .contentType(ContentType.JSON)
                .body(body)
                .when()
                .post("/api/v1/stores/" + storeId + "/products")
                .then()
                .statusCode(400);

        verifyNoInteractions(productService);
    }

    @Test
    void should_return_404_when_listing_products_of_unknown_store() {
        when(productService.listProducts(storeId, null, null, null, 0, 10))
                .thenThrow(new NotFoundException("Store not found"));

        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products")
                .then()
                .statusCode(404);
    }

    @Test
    void should_return_404_when_sku_not_found() {
        when(productService.getProductBySku(storeId, "UNKNOWN"))
                .thenThrow(new NotFoundException("Product not found"));

        given()
                .when()
                .get("/api/v1/stores/" + storeId + "/products/UNKNOWN")
                .then()
                .statusCode(404)
                .body("message", equalTo("Product not found"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{ \"name\": \"\", \"price\": 15000 }",
            "{ \"name\": \"iPhone 15\" }",
            "{ \"name\": \"iPhone 15\", \"price\": 0 }",
            "{ \"name\": \"iPhone 15\", \"price\": 15000, \"stockQuantity\": -1 }",
            "{ \"name\": \"iPhone 15\", \"price\": 15000, \"status\": \"UNKNOWN\" }" })
    @TestSecurity(user = "11111111-1111-1111-1111-111111111111", roles = "OWNER")
    void should_return_400_when_updating_product_with_invalid_data(String body) {
        given()
                .contentType(ContentType.JSON)
                .body(body)
                .when()
                .put("/api/v1/stores/" + storeId + "/products/" + productId)
                .then()
                .statusCode(400);

        verifyNoInteractions(productService);
    }

    @ParameterizedTest
    @CsvSource({ "PUT", "DELETE" })
    @TestSecurity(user = "staff@example.com", roles = "STAFF")
    void should_return_403_when_staff_changes_product(String method) {
        given()
                .contentType(ContentType.JSON)
                .body("{ \"name\": \"iPhone 15\", \"price\": 15000 }")
                .when()
                .request(method, "/api/v1/stores/" + storeId + "/products/" + productId)
                .then()
                .statusCode(403);

        verifyNoInteractions(productService);
    }
}
