package org.hadiroyan.retailhub.resource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.PagedResponse;
import org.hadiroyan.retailhub.dto.response.ProductResponse;
import org.hadiroyan.retailhub.service.ProductService;
import org.junit.jupiter.api.Test;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;

@QuarkusTest
class ExploreResourceTest {

    @InjectMock
    ProductService productService;

    UUID storeId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    @Test
    void should_list_products_with_filters_for_anonymous_user() {
        ProductResponse product = new ProductResponse();
        product.sku = "SKU-001";

        when(productService.listProductsGlobal("iphone", storeId, null, "asc", 1, 5))
                .thenReturn(new PagedResponse<>(List.of(product), 1, 5, 6));

        given()
                .queryParam("name", "iphone")
                .queryParam("storeId", storeId)
                .queryParam("sortByPrice", "asc")
                .queryParam("page", 1)
                .queryParam("size", 5)
                .when()
                .get("/api/v1/products")
                .then()
                .statusCode(200)
                .body("data.content[0].sku", equalTo("SKU-001"))
                .body("data.totalElements", equalTo(6));
    }

    @Test
    void should_reject_malformed_store_id_filter() {
        given()
                .queryParam("storeId", "not-a-uuid")
                .when()
                .get("/api/v1/products")
                .then()
                .statusCode(404);

        verifyNoInteractions(productService);
    }
}
