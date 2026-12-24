package org.hadiroyan.retailhub.resource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.hadiroyan.retailhub.dto.request.CreateEmployeeRequest;
import org.hadiroyan.retailhub.exception.EmailAlreadyExistsException;
import org.hadiroyan.retailhub.model.Role;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.model.UserRole;
import org.hadiroyan.retailhub.service.EmployeeService;
import org.hadiroyan.retailhub.util.TestConstanst;
import org.hadiroyan.retailhub.util.TestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.jwt.Claim;
import io.quarkus.test.security.jwt.JwtSecurity;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;

/** Hiring, removing and hiring again, with the real service and database. */
@QuarkusTest
@TestSecurity(user = "owner", roles = "OWNER")
@JwtSecurity(claims = @Claim(key = "sub", value = "00000000-0000-0000-0000-000000000003"))
class EmployeeFlowTest {

    static final String EMAIL = "rehired@test.com";

    @Inject
    EmployeeService employeeService;

    UUID storeId;
    UUID otherStoreId;

    @BeforeEach
    void setUp() {
        QuarkusTransaction.requiringNew().run(() -> {
            storeId = storeOfOwner();
            otherStoreId = storeOfOwner();
        });
    }

    @AfterEach
    void cleanUp() {
        QuarkusTransaction.requiringNew().run(() -> {
            UserRole.delete("storeId IN ?1", List.of(storeId, otherStoreId));
            Store.delete("id IN ?1", List.of(storeId, otherStoreId));
            User.delete("email", EMAIL);
        });
    }

    @Test
    void should_hire_a_removed_employee_again_with_the_new_data() {
        String id = hire(storeId, EMAIL, "oldPassword1", "ADMIN").statusCode(201).extract().path("data.id");
        QuarkusTransaction.requiringNew()
                .run(() -> User.update("phone = '0812', address = 'Jakarta' WHERE email = ?1", EMAIL));
        given().contentType(ContentType.JSON).delete("/api/v1/stores/" + storeId + "/employees/" + id)
                .then().statusCode(200);

        hire(otherStoreId, EMAIL, "newPassword1", "STAFF").statusCode(201)
                .body("data.id", equalTo(id))
                .body("data.role", equalTo("STAFF"));

        login("oldPassword1").statusCode(401);
        login("newPassword1").statusCode(200).body("data.user.assignedStore.id", equalTo(otherStoreId.toString()));
        // The new store knows the password, so it must not see the old personal data
        User user = QuarkusTransaction.requiringNew().call(() -> User.<User>find("email", EMAIL).firstResult());
        assertNull(user.phone);
        assertNull(user.address);
    }

    @Test
    void should_not_hire_someone_who_still_has_an_account_in_use() {
        hire(storeId, EMAIL, "oldPassword1", "STAFF").statusCode(201);

        hire(otherStoreId, EMAIL, "newPassword1", "STAFF").statusCode(409);
        hire(storeId, TestConstanst.CUSTOMER_EMAIL, "newPassword1", "STAFF").statusCode(409);

        login("newPassword1").statusCode(401);
        login("oldPassword1").statusCode(200);
        given().contentType(ContentType.JSON)
                .body(Map.of("email", TestConstanst.CUSTOMER_EMAIL, "password", TestConstanst.TEST_PASSWORD))
                .post("/api/auth/login").then().statusCode(200);
    }

    @RepeatedTest(3)
    void should_let_only_one_of_two_stores_hire_the_same_removed_employee() {
        QuarkusTransaction.requiringNew().run(() -> new User(EMAIL, "hash", "Removed").persist());

        long hired = List.of(hireAsync(storeId), hireAsync(otherStoreId)).stream()
                .filter(CompletableFuture::join).count();

        assertEquals(1, hired);
        assertEquals(1, QuarkusTransaction.requiringNew().call(() -> UserRole.count("user.email", EMAIL)));
    }

    private CompletableFuture<Boolean> hireAsync(UUID store) {
        CreateEmployeeRequest request = new CreateEmployeeRequest();
        request.email = EMAIL;
        request.password = "newPassword1";
        request.fullName = "Rina";
        request.role = "STAFF";
        return CompletableFuture.supplyAsync(() -> {
            try {
                employeeService.createEmployee(request, TestConstanst.OWNER_ID, store, null);
                return true;
            } catch (EmailAlreadyExistsException e) {
                return false;
            }
        });
    }

    private ValidatableResponse hire(UUID store, String email, String password, String role) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("email", email, "password", password, "fullName", "Rina", "role", role))
                .post("/api/v1/stores/" + store + "/employees")
                .then();
    }

    private ValidatableResponse login(String password) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("email", EMAIL, "password", password))
                .post("/api/auth/login")
                .then();
    }

    private UUID storeOfOwner() {
        Store store = TestData.store("ACTIVE");
        new UserRole(User.findById(TestConstanst.OWNER_ID), Role.find("name", "OWNER").firstResult(), store.id)
                .persist();
        return store.id;
    }
}
