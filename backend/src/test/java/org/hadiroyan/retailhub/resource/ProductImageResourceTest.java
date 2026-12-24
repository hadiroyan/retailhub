package org.hadiroyan.retailhub.resource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.ProductDetailResponse;
import org.hadiroyan.retailhub.exception.BadRequestException;
import org.hadiroyan.retailhub.service.ProductImageService;
import org.hadiroyan.retailhub.utils.CurrentUserUtil;
import org.junit.jupiter.api.Test;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;

@QuarkusTest
class ProductImageResourceTest {

    @InjectMock
    ProductImageService productImageService;

    @InjectMock
    CurrentUserUtil currentUser;

    UUID storeId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    UUID productId = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
    UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");

    String path = "/api/v1/stores/" + storeId + "/products/" + productId + "/images";

    // Upload image
    @Test
    @TestSecurity(user = "staff@example.com", roles = "STAFF")
    void should_upload_image_success() {
        ProductDetailResponse response = new ProductDetailResponse();
        response.sku = "SKU-001";

        when(currentUser.getUserId()).thenReturn(userId);
        when(productImageService.uploadImage(eq(storeId), eq(productId), eq(userId),
                argThat(file -> "photo.png".equals(file.fileName()) && "image/png".equals(file.contentType()))))
                .thenReturn(response);

        given()
                .multiPart("image", "photo.png", new byte[] { 1, 2, 3 }, "image/png")
                .when()
                .post(path)
                .then()
                .statusCode(201)
                .body("data.sku", equalTo("SKU-001"));
    }

    @Test
    @TestSecurity(user = "staff@example.com", roles = "STAFF")
    void should_return_400_when_image_is_rejected() {
        when(currentUser.getUserId()).thenReturn(userId);
        when(productImageService.uploadImage(any(), any(), any(), any()))
                .thenThrow(new BadRequestException("Invalid file type. Allowed: JPEG, PNG, WEBP"));

        given()
                .multiPart("image", "file.pdf", new byte[] { 1 }, "application/pdf")
                .when()
                .post(path)
                .then()
                .statusCode(400);
    }

    @Test
    void should_failed_upload_image_unauthorized() {
        given()
                .multiPart("image", "photo.png", new byte[] { 1 }, "image/png")
                .when()
                .post(path)
                .then()
                .statusCode(401);

        verifyNoInteractions(productImageService);
    }

    @Test
    @TestSecurity(user = "customer@example.com", roles = "CUSTOMER")
    void should_failed_upload_image_forbidden_for_customer() {
        given()
                .multiPart("image", "photo.png", new byte[] { 1 }, "image/png")
                .when()
                .post(path)
                .then()
                .statusCode(403);

        verifyNoInteractions(productImageService);
    }

    // Delete image
    @Test
    @TestSecurity(user = "staff@example.com", roles = "STAFF")
    void should_delete_image_success() {
        ProductDetailResponse response = new ProductDetailResponse();
        response.sku = "SKU-001";

        when(currentUser.getUserId()).thenReturn(userId);
        when(productImageService.deleteImage(storeId, productId, userId, "products/a")).thenReturn(response);

        given()
                .queryParam("publicId", "products/a")
                .when()
                .delete(path)
                .then()
                .statusCode(200)
                .body("data.sku", equalTo("SKU-001"));
    }

    @Test
    void should_failed_delete_image_unauthorized() {
        given()
                .queryParam("publicId", "products/a")
                .when()
                .delete(path)
                .then()
                .statusCode(401);

        verifyNoInteractions(productImageService);
    }

    @Test
    @TestSecurity(user = "customer@example.com", roles = "CUSTOMER")
    void should_failed_delete_image_forbidden_for_customer() {
        given()
                .queryParam("publicId", "products/a")
                .when()
                .delete(path)
                .then()
                .statusCode(403);

        verifyNoInteractions(productImageService);
    }
}
