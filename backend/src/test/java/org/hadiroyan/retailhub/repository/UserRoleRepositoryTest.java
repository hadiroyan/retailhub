package org.hadiroyan.retailhub.repository;

import static org.hadiroyan.retailhub.util.TestConstanst.SUPER_ADMIN_ID;
import static org.junit.jupiter.api.Assertions.*;
import static org.hadiroyan.retailhub.util.TestConstanst.CUSTOMER_ID;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.hadiroyan.retailhub.model.UserRole;
import org.junit.jupiter.api.Test;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.hadiroyan.retailhub.model.Role;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.util.TestData;

@QuarkusTest
public class UserRoleRepositoryTest {

    @Inject
    UserRoleRepository userRoleRepository;

    @Test
    void should_find_user_roles_by_user_id() {
        List<UserRole> userRoles = userRoleRepository.findByUserId(SUPER_ADMIN_ID);

        assertEquals(1, userRoles.size());
    }

    @Test
    void should_find_user_roles_with_roles_and_privileges_loaded() {
        List<UserRole> userRoles = userRoleRepository.findByUserIdWithRoles(SUPER_ADMIN_ID);

        assertFalse(userRoles.isEmpty());

        assertDoesNotThrow(() -> {
            userRoles.forEach(ur -> {
                assertNotNull(ur.role);
                assertEquals("SUPER_ADMIN", ur.role.name);
                assertFalse(ur.role.privileges.isEmpty(), "SUPER_ADMIN should have privileges");
            });
        });
    }

    @Test
    void should_find_global_roles() {
        List<UserRole> globalRoles = userRoleRepository.findGlobalRolesByUserId(SUPER_ADMIN_ID);

        assertEquals(1, globalRoles.size());
        assertNull(globalRoles.get(0).storeId, "Global role should have NULL storeId");
    }

    @Test
    void should_check_user_has_global_role() {
        boolean hasSuperAdmin = userRoleRepository.userHasGlobalRole(SUPER_ADMIN_ID, "SUPER_ADMIN");
        boolean hasOwner = userRoleRepository.userHasGlobalRole(SUPER_ADMIN_ID, "OWNER");

        assertTrue(hasSuperAdmin);
        assertFalse(hasOwner);
    }

    @Test
    void should_return_empty_for_store_roles_when_no_store_assigned() {
        UUID randomStoreId = UUID.randomUUID();

        List<UserRole> storeRoles = userRoleRepository
                .findStoreRolesByUserId(SUPER_ADMIN_ID, randomStoreId);

        assertTrue(storeRoles.isEmpty(), "User should not have store-specific roles yet");
    }

    @Test
    void should_not_have_role_in_non_existent_store() {
        UUID randomStoreId = UUID.randomUUID();

        boolean hasRole = userRoleRepository
                .userHasRoleInStore(SUPER_ADMIN_ID, "SUPER_ADMIN", randomStoreId);

        assertFalse(hasRole, "SUPER_ADMIN is global, not store-specific");
    }

    @Test
    void should_return_false_when_user_has_no_any_role_in_store() {
        UUID randomStoreId = UUID.randomUUID();

        Set<String> roleNames = Set.of("SUPER_ADMIN");

        boolean hasAnyRole = userRoleRepository
                .userHasAnyRoleInStore(SUPER_ADMIN_ID, roleNames, randomStoreId);

        assertFalse(hasAnyRole,
                "SUPER_ADMIN is global, so should not match store-specific role check");
    }

    @Test
    @TestTransaction
    void should_delete_user_roles_by_user_id() {
        UUID nonExistentUserId = UUID.randomUUID();

        assertDoesNotThrow(() -> {
            long deleted = userRoleRepository.deleteByUserId(nonExistentUserId);
            assertEquals(0, deleted);
        });
    }

    @Test
    void should_return_nothing_for_unknown_user() {
        UUID unknownUser = UUID.randomUUID();

        assertTrue(userRoleRepository.findByUserId(unknownUser).isEmpty());
        assertTrue(userRoleRepository.findByUserIdWithRoles(unknownUser).isEmpty());
        assertTrue(userRoleRepository.findGlobalRolesByUserId(unknownUser).isEmpty());
    }

    @Test
    @TestTransaction
    void should_find_store_role_of_member() {
        UUID storeId = TestData.store("ACTIVE").id;
        UserRole member = persistMember("MANAGER", storeId);

        assertTrue(userRoleRepository.userHasRoleInStore(CUSTOMER_ID, "MANAGER", storeId));
        assertTrue(userRoleRepository.userHasAnyRoleInStore(CUSTOMER_ID, Set.of("OWNER", "MANAGER"), storeId));
        assertTrue(userRoleRepository.userHasAnyRoleInStoreAlready(CUSTOMER_ID, storeId));
        assertEquals(1, userRoleRepository.findStoreRolesByUserId(CUSTOMER_ID, storeId).size());
        assertEquals(member.id, userRoleRepository.findEmployeeRoleInStore(CUSTOMER_ID, storeId).orElseThrow().id);
        assertEquals(member.id, userRoleRepository
                .findByUserRoleAndStore(CUSTOMER_ID, member.role.id, storeId).orElseThrow().id);
        assertEquals(member.id, userRoleRepository
                .findByUserAndRole(CUSTOMER_ID, member.role.id).orElseThrow().id);
    }

    @Test
    @TestTransaction
    void should_not_find_store_role_in_another_store() {
        UserRole member = persistMember("MANAGER", TestData.store("ACTIVE").id);
        UUID anotherStoreId = TestData.store("ACTIVE").id;

        assertFalse(userRoleRepository.userHasRoleInStore(CUSTOMER_ID, "MANAGER", anotherStoreId));
        assertFalse(userRoleRepository.userHasAnyRoleInStore(CUSTOMER_ID, Set.of("MANAGER"), anotherStoreId));
        assertFalse(userRoleRepository.userHasAnyRoleInStoreAlready(CUSTOMER_ID, anotherStoreId));
        assertTrue(userRoleRepository.findEmployeeRoleInStore(CUSTOMER_ID, anotherStoreId).isEmpty());
        assertTrue(userRoleRepository
                .findByUserRoleAndStore(CUSTOMER_ID, member.role.id, anotherStoreId).isEmpty());
        assertTrue(userRoleRepository.findByUserAndRole(SUPER_ADMIN_ID, member.role.id).isEmpty());
    }

    @Test
    @TestTransaction
    void should_not_treat_store_owner_as_employee() {
        UUID storeId = TestData.store("ACTIVE").id;
        persistMember("OWNER", storeId);

        assertTrue(userRoleRepository.findEmployeeRoleInStore(CUSTOMER_ID, storeId).isEmpty());
    }

    @Test
    @TestTransaction
    void should_delete_only_roles_of_the_given_user() {
        assertEquals(1, userRoleRepository.deleteByUserId(CUSTOMER_ID));

        assertTrue(userRoleRepository.findByUserId(CUSTOMER_ID).isEmpty());
        assertEquals(1, userRoleRepository.findByUserId(SUPER_ADMIN_ID).size());
    }

    private UserRole persistMember(String roleName, UUID storeId) {
        Role role = Role.find("name", roleName).firstResult();
        UserRole userRole = new UserRole(User.findById(CUSTOMER_ID), role, storeId);
        userRole.persist();
        return userRole;
    }
}
