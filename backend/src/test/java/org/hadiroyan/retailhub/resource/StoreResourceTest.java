package org.hadiroyan.retailhub.resource;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;
import org.hadiroyan.retailhub.dto.response.PagedResponse;
import org.hadiroyan.retailhub.dto.response.StoreResponse;
import org.hadiroyan.retailhub.service.StoreService;
import org.hadiroyan.retailhub.utils.CurrentUserUtil;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hadiroyan.retailhub.exception.ForbiddenException;
import org.hadiroyan.retailhub.exception.NotFoundException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@QuarkusTest
class StoreResourceTest {

    @InjectMock
    StoreService storeService;

    @InjectMock
    CurrentUserUtil currentUser;

    UUID storeId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");

    // Create store
    @Test
    @TestSecurity(user = "owner@example.com", roles = "OWNER")
    void should_create_store_success() {

        StoreResponse response = new StoreResponse();
        response.name = "Toko Maju";

        when(currentUser.getEmail()).thenReturn("owner@example.com");
        when(storeService.createStore(anyString(), any()))
                .thenReturn(response);

        given()
                .contentType(ContentType.JSON)
                .body("{ \"name\": \"Toko Maju\" }")
                .when()
                .post("/api/v1/stores")
                .then()
                .statusCode(201)
                .body("data.name", equalTo("Toko Maju"));
    }

    @Test
    void should_failed_create_store_unauthorized() {
        given()
                .contentType(ContentType.JSON)
                .body("{ \"name\": \"Toko Maju\" }")
                .when()
                .post("/api/v1/stores")
                .then()
                .statusCode(401);
    }

    // List store
    @Test
    void should_return_list_store_public_success() {

        when(currentUser.getUserIdOptional()).thenReturn(Optional.empty());
        when(currentUser.getRoles()).thenReturn(Set.of());

        when(storeService.listsStores(null, Set.of(), 0, 10))
                .thenReturn(new PagedResponse<>(List.of(), 0, 10, 0));

        given()
                .when()
                .get("/api/v1/stores")
                .then()
                .statusCode(200);
    }

    // Update store
    @Test
    @TestSecurity(user = "11111111-1111-1111-1111-111111111111", roles = "OWNER")
    void should_update_store_success() {

        when(currentUser.getUserId()).thenReturn(userId);
        when(currentUser.getRoles()).thenReturn(Set.of("OWNER"));

        when(storeService.updateStore(any(), any(), any(), any()))
                .thenReturn(new StoreResponse());

        given()
                .contentType(ContentType.JSON)
                .body("{ \"name\": \"Updated\" }")
                .when()
                .put("/api/v1/stores/" + storeId)
                .then()
                .statusCode(200);
    }

    @Test
    @TestSecurity(user = "staff@example.com", roles = "STAFF")
    void should_forbidden_when_staff_update_store() {

        given()
                .contentType(ContentType.JSON)
                .body("{ \"name\": \"Updated\" }")
                .when()
                .put("/api/v1/stores/" + storeId)
                .then()
                .statusCode(403);
    }

    // Get store by slug
    @Test
    void should_get_store_by_slug_for_anonymous_user() {
        StoreResponse response = new StoreResponse();
        response.slug = "toko-maju";

        when(currentUser.getUserIdOptional()).thenReturn(Optional.empty());
        when(currentUser.getRoles()).thenReturn(Set.of());
        when(storeService.getStoreBySlug("toko-maju", null, Set.of())).thenReturn(response);

        given()
                .when()
                .get("/api/v1/stores/toko-maju")
                .then()
                .statusCode(200)
                .body("data.slug", equalTo("toko-maju"));
    }

    @Test
    void should_return_404_when_store_slug_not_found() {
        when(currentUser.getUserIdOptional()).thenReturn(Optional.empty());
        when(currentUser.getRoles()).thenReturn(Set.of());
        when(storeService.getStoreBySlug("unknown", null, Set.of()))
                .thenThrow(new NotFoundException("Store not found"));

        given()
                .when()
                .get("/api/v1/stores/unknown")
                .then()
                .statusCode(404)
                .body("message", equalTo("Store not found"));
    }

    @Test
    void should_reject_malformed_page_when_listing_stores() {
        given()
                .queryParam("page", "abc")
                .when()
                .get("/api/v1/stores")
                .then()
                .statusCode(404);

        verifyNoInteractions(storeService);
    }

    // Delete store
    @Test
    @TestSecurity(user = "owner@example.com", roles = "OWNER")
    void should_delete_store_success() {
        when(currentUser.getUserId()).thenReturn(userId);
        when(currentUser.getRoles()).thenReturn(Set.of("OWNER"));

        given()
                .when()
                .delete("/api/v1/stores/" + storeId)
                .then()
                .statusCode(200);

        verify(storeService).deleteStore(storeId, userId, Set.of("OWNER"));
    }

    // Update store status
    @Test
    @TestSecurity(user = "superadmin@example.com", roles = "SUPER_ADMIN")
    void should_update_store_status_success() {
        StoreResponse response = new StoreResponse();
        response.status = "SUSPEND";

        when(currentUser.getUserId()).thenReturn(userId);
        when(currentUser.getRoles()).thenReturn(Set.of("SUPER_ADMIN"));
        when(storeService.updateStatus(eq(storeId), eq(userId), eq(Set.of("SUPER_ADMIN")), any()))
                .thenReturn(response);

        given()
                .contentType(ContentType.JSON)
                .body("{ \"status\": \"SUSPEND\" }")
                .when()
                .patch("/api/v1/stores/" + storeId + "/status")
                .then()
                .statusCode(200)
                .body("data.status", equalTo("SUSPEND"));
    }

    @Test
    @TestSecurity(user = "owner@example.com", roles = "OWNER")
    void should_return_403_when_owner_suspends_store() {
        when(currentUser.getUserId()).thenReturn(userId);
        when(currentUser.getRoles()).thenReturn(Set.of("OWNER"));
        when(storeService.updateStatus(any(), any(), any(), any()))
                .thenThrow(new ForbiddenException("Only SUPER_ADMIN can suspend a store"));

        given()
                .contentType(ContentType.JSON)
                .body("{ \"status\": \"SUSPEND\" }")
                .when()
                .patch("/api/v1/stores/" + storeId + "/status")
                .then()
                .statusCode(403);
    }

    @ParameterizedTest
    @CsvSource({
            "POST, '', '{ \"name\": \"\" }'",
            "PUT, /aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa, '{ \"name\": \"Toko\", \"email\": \"not-an-email\" }'",
            "PATCH, /aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa/status, '{ \"status\": \"UNKNOWN\" }'" })
    @TestSecurity(user = "owner@example.com", roles = "OWNER")
    void should_return_400_when_store_data_is_invalid(String method, String path, String body) {
        given()
                .contentType(ContentType.JSON)
                .body(body)
                .when()
                .request(method, "/api/v1/stores" + path)
                .then()
                .statusCode(400);

        verifyNoInteractions(storeService);
    }

    @ParameterizedTest
    @CsvSource({
            "POST, ''",
            "DELETE, /aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
            "PATCH, /aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa/status" })
    @TestSecurity(user = "admin@example.com", roles = "ADMIN")
    void should_return_403_when_admin_manages_store(String method, String path) {
        given()
                .contentType(ContentType.JSON)
                .body("{ \"name\": \"Toko Maju\", \"status\": \"CLOSED\" }")
                .when()
                .request(method, "/api/v1/stores" + path)
                .then()
                .statusCode(403);

        verifyNoInteractions(storeService);
    }
}
