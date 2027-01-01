package org.hadiroyan.retailhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.request.CreateEmployeeRequest;
import org.hadiroyan.retailhub.dto.request.UpdateEmployeeRoleRequest;
import org.hadiroyan.retailhub.dto.response.EmployeeResponse;
import org.hadiroyan.retailhub.dto.response.PagedResponse;
import org.hadiroyan.retailhub.exception.EmailAlreadyExistsException;
import org.hadiroyan.retailhub.exception.ForbiddenException;
import org.hadiroyan.retailhub.model.Role;
import org.hadiroyan.retailhub.model.Store;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.model.UserRole;
import org.hadiroyan.retailhub.repository.RoleRepository;
import org.hadiroyan.retailhub.repository.StoreRepository;
import org.hadiroyan.retailhub.repository.UserRepository;
import org.hadiroyan.retailhub.repository.UserRoleRepository;
import org.junit.jupiter.api.Test;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.hadiroyan.retailhub.exception.NotFoundException;

@QuarkusTest
public class EmployeeServiceTest {

    @InjectMock
    UserRepository userRepository;

    @InjectMock
    RoleRepository roleRepository;

    @InjectMock
    UserRoleRepository userRoleRepository;

    @InjectMock
    StoreRepository storeRepository;

    @InjectMock
    PasswordService passwordService;

    @Inject
    EmployeeService employeeService;

    @Test
    void should_create_employee_successfully() {
        UUID userId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        CreateEmployeeRequest request = new CreateEmployeeRequest();
        request.email = "test@mail.com";
        request.fullName = "Test User";
        request.password = "Password123!";
        request.role = "ADMIN";

        // mock
        Store store = new Store();
        store.id = storeId;

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(store));

        when(userRoleRepository.userHasAnyRoleInStore(userId, Set.of("OWNER", "ADMIN"), storeId))
                .thenReturn(true);

        when(userRoleRepository.userHasRoleInStore(userId, "OWNER", storeId))
                .thenReturn(true);

        when(userRepository.findByEmail("test@mail.com"))
                .thenReturn(Optional.empty());

        when(passwordService.hash(anyString()))
                .thenReturn("hashed-password");

        Role role = new Role();
        role.name = "ADMIN";

        when(roleRepository.findByName("ADMIN"))
                .thenReturn(Optional.of(role));

        // execute
        EmployeeResponse response = employeeService.createEmployee(
                request, userId, storeId, Set.of("OWNER"));

        // verify
        assertNotNull(response);
        verify(userRepository).persist(any(User.class));
        verify(userRoleRepository).persist(any(UserRole.class));
    }

    @Test
    void should_throw_exception_when_email_exists() {
        UUID userId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        CreateEmployeeRequest request = new CreateEmployeeRequest();
        request.email = "test@mail.com";
        request.fullName = "Test User";
        request.password = "Password123!";
        request.role = "ADMIN";

        Store store = new Store();
        store.id = storeId;

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(store));

        when(userRoleRepository.userHasAnyRoleInStore(any(), any(), any()))
                .thenReturn(true);

        when(userRoleRepository.userHasRoleInStore(any(), eq("OWNER"), any()))
                .thenReturn(true);

        User existing = new User("test@mail.com", "old-hash", "Old Name");
        existing.id = UUID.randomUUID();
        when(userRepository.findByEmail("test@mail.com"))
                .thenReturn(Optional.of(existing));
        when(userRoleRepository.findByUserId(existing.id))
                .thenReturn(List.of(new UserRole()));

        assertThrows(EmailAlreadyExistsException.class,
                () -> employeeService.createEmployee(request, userId, storeId, Set.of("OWNER")));

        verify(userRepository, never()).persist(any(User.class));
        verify(userRoleRepository, never()).persist(any(UserRole.class));
        assertEquals("old-hash", existing.password);
    }

    @Test
    void should_throw_forbidden_when_user_no_permission() {
        UUID userId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        CreateEmployeeRequest request = new CreateEmployeeRequest();
        request.email = "test@mail.com";
        request.fullName = "Test User";
        request.password = "Password123!";
        request.role = "ADMIN";

        Store store = new Store();
        store.id = storeId;

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(store));

        when(userRoleRepository.userHasAnyRoleInStore(userId, Set.of("OWNER", "ADMIN"), storeId))
                .thenReturn(false);

        assertThrows(ForbiddenException.class,
                () -> employeeService.createEmployee(request, userId, storeId, Set.of("STAFF")));

        verify(userRepository, never()).persist(any(User.class));
    }

    @Test
    void should_return_employee_list() {
        UUID userId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        Store store = new Store();
        store.id = storeId;

        when(storeRepository.findByIdOptional(storeId))
                .thenReturn(Optional.of(store));

        when(userRoleRepository.userHasAnyRoleInStore(userId, Set.of("OWNER", "ADMIN", "MANAGER"), storeId))
                .thenReturn(true);

        User user = new User();
        user.email = "test@mail.com";

        when(userRepository.findEmployeesByStore(storeId, 0, 10))
                .thenReturn(List.of(user));

        when(userRepository.countEmployeesByStore(storeId))
                .thenReturn(1L);

        PagedResponse<EmployeeResponse> result = employeeService.listEmployees(userId, storeId, 0, 10);

        assertEquals(1, result.totalElements);
    }

    @Test
    void should_update_employee_role_successfully() {
        UUID requesterId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        UpdateEmployeeRoleRequest request = new UpdateEmployeeRoleRequest();
        request.role = "MANAGER";

        Store store = new Store();
        store.id = storeId;

        Role role = new Role();
        role.name = "MANAGER";

        User user = new User();
        user.id = targetUserId;
        user.userRoles = new HashSet<>();

        UserRole userRole = new UserRole();
        userRole.user = user;
        userRole.role = role;

        user.userRoles.add(userRole);

        // mock
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(store));
        when(userRoleRepository.userHasAnyRoleInStore(requesterId, Set.of("OWNER", "ADMIN"), storeId))
                .thenReturn(true);
        when(userRoleRepository.userHasRoleInStore(requesterId, "OWNER", storeId))
                .thenReturn(true);
        when(roleRepository.findByName("MANAGER")).thenReturn(Optional.of(role));
        when(userRoleRepository.userHasRoleInStore(targetUserId, "OWNER", storeId))
                .thenReturn(false);
        when(userRoleRepository.findEmployeeRoleInStore(targetUserId, storeId))
                .thenReturn(Optional.of(userRole));

        // execute
        EmployeeResponse response = employeeService.updateEmployeeRole(
                requesterId, storeId, targetUserId, request);

        // verify
        assertNotNull(response);
        assertEquals(targetUserId, response.id);
        assertEquals("MANAGER", userRole.role.name);
    }

    @Test
    void should_delete_employee_successfully() {
        UUID requesterId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        Store store = new Store();
        store.id = storeId;

        UserRole userRole = employeeRole("STAFF");

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(store));
        when(userRoleRepository.userHasAnyRoleInStore(requesterId, Set.of("OWNER", "ADMIN"), storeId))
                .thenReturn(true);
        when(userRoleRepository.findEmployeeRoleInStore(targetUserId, storeId))
                .thenReturn(Optional.of(userRole));
        when(userRoleRepository.userHasRoleInStore(targetUserId, "OWNER", storeId))
                .thenReturn(false);

        // execute
        employeeService.deleteEmployee(requesterId, targetUserId, storeId);

        // verify
        verify(userRoleRepository).delete(userRole);
    }

    @Test
    void should_throw_forbidden_when_admin_assigns_admin_role() {
        UUID requesterId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        UpdateEmployeeRoleRequest request = new UpdateEmployeeRoleRequest();
        request.role = "ADMIN";

        Store store = new Store();
        store.id = storeId;

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(store));

        // punya akses (ADMIN)
        when(userRoleRepository.userHasAnyRoleInStore(requesterId, Set.of("OWNER", "ADMIN"), storeId))
                .thenReturn(true);

        // BUKAN OWNER
        when(userRoleRepository.userHasRoleInStore(requesterId, "OWNER", storeId))
                .thenReturn(false);

        // execute + assert
        assertThrows(ForbiddenException.class, () -> {
            employeeService.updateEmployeeRole(
                    requesterId, storeId, targetUserId, request);
        });

        verify(userRoleRepository, never()).findEmployeeRoleInStore(any(), any());
    }

    @Test
    void should_not_list_employees_when_user_has_no_role_in_store() {
        UUID userId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(new Store()));
        when(userRoleRepository.userHasAnyRoleInStore(userId, Set.of("OWNER", "ADMIN", "MANAGER"), storeId))
                .thenReturn(false);

        assertThrows(ForbiddenException.class,
                () -> employeeService.listEmployees(userId, storeId, 0, 10));

        verify(userRepository, never()).findEmployeesByStore(any(), anyInt(), anyInt());
    }

    // Only the OWNER manages an ADMIN
    @Test
    void should_let_owner_remove_and_demote_an_admin() {
        UUID requesterId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UserRole admin = mockAdminInStore(requesterId, storeId, adminId);
        when(userRoleRepository.userHasRoleInStore(requesterId, "OWNER", storeId)).thenReturn(true);

        employeeService.updateEmployeeRole(requesterId, storeId, adminId, roleRequest("STAFF"));
        assertEquals("STAFF", admin.role.name);

        admin.role = employeeRole("ADMIN").role;
        employeeService.deleteEmployee(requesterId, adminId, storeId);
        verify(userRoleRepository).delete(admin);
    }

    @Test
    void should_not_let_admin_remove_or_demote_an_admin() {
        UUID requesterId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();

        // Another ADMIN, and the requester itself
        for (UUID adminId : List.of(UUID.randomUUID(), requesterId)) {
            UserRole admin = mockAdminInStore(requesterId, storeId, adminId);

            assertThrows(ForbiddenException.class, () -> employeeService.updateEmployeeRole(
                    requesterId, storeId, adminId, roleRequest("STAFF")));
            assertThrows(ForbiddenException.class,
                    () -> employeeService.deleteEmployee(requesterId, adminId, storeId));

            assertEquals("ADMIN", admin.role.name);
        }
        verify(userRoleRepository, never()).delete(any(UserRole.class));
    }

    @Test
    void should_let_admin_change_and_remove_a_manager() {
        UUID requesterId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        UUID managerId = UUID.randomUUID();
        UserRole manager = mockAdminInStore(requesterId, storeId, managerId);
        manager.role = employeeRole("MANAGER").role;

        employeeService.updateEmployeeRole(requesterId, storeId, managerId, roleRequest("STAFF"));
        assertEquals("STAFF", manager.role.name);
        employeeService.deleteEmployee(requesterId, managerId, storeId);

        verify(userRoleRepository).delete(manager);
    }

    @Test
    void should_not_let_anyone_remove_or_demote_a_demo_employee() {
        UUID requesterId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        UUID demoId = UUID.randomUUID();
        UserRole demo = mockAdminInStore(requesterId, storeId, demoId);
        demo.user.demo = true;
        when(userRoleRepository.userHasRoleInStore(requesterId, "OWNER", storeId)).thenReturn(true);

        assertThrows(ForbiddenException.class, () -> employeeService.updateEmployeeRole(
                requesterId, storeId, demoId, roleRequest("STAFF")));
        assertThrows(ForbiddenException.class,
                () -> employeeService.deleteEmployee(requesterId, demoId, storeId));

        assertEquals("ADMIN", demo.role.name);
        verify(userRoleRepository, never()).delete(any(UserRole.class));
    }

    // A demo employee is left without a role when the store is deleted
    @Test
    void should_not_hire_a_demo_account_again() {
        UUID requesterId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        mockAdminInStore(requesterId, storeId, UUID.randomUUID());
        User demo = new User("demo@mail.com", "old-hash", "Demo");
        demo.id = UUID.randomUUID();
        demo.demo = true;
        when(userRepository.findByEmail("demo@mail.com")).thenReturn(Optional.of(demo));
        when(userRoleRepository.findByUserId(demo.id)).thenReturn(List.of());

        CreateEmployeeRequest request = new CreateEmployeeRequest();
        request.email = "demo@mail.com";
        request.fullName = "New Name";
        request.password = "Password123!";
        request.role = "STAFF";

        assertThrows(EmailAlreadyExistsException.class,
                () -> employeeService.createEmployee(request, requesterId, storeId, Set.of("ADMIN")));

        assertEquals("old-hash", demo.password);
        assertEquals("Demo", demo.fullName);
        verify(userRoleRepository, never()).persist(any(UserRole.class));
    }

    /** The requester may write in the store, and the target is an ADMIN there. */
    private UserRole mockAdminInStore(UUID requesterId, UUID storeId, UUID targetId) {
        UserRole target = employeeRole("ADMIN");
        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(new Store()));
        when(userRoleRepository.userHasAnyRoleInStore(requesterId, Set.of("OWNER", "ADMIN"), storeId))
                .thenReturn(true);
        when(roleRepository.findByName("STAFF")).thenReturn(Optional.of(employeeRole("STAFF").role));
        when(userRoleRepository.findEmployeeRoleInStore(targetId, storeId)).thenReturn(Optional.of(target));
        return target;
    }

    private UserRole employeeRole(String roleName) {
        UserRole userRole = new UserRole();
        userRole.user = new User();
        userRole.role = new Role();
        userRole.role.name = roleName;
        return userRole;
    }

    private UpdateEmployeeRoleRequest roleRequest(String role) {
        UpdateEmployeeRoleRequest request = new UpdateEmployeeRoleRequest();
        request.role = role;
        return request;
    }

    @Test
    void should_not_delete_owner_from_store() {
        UUID requesterId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(new Store()));
        when(userRoleRepository.userHasAnyRoleInStore(requesterId, Set.of("OWNER", "ADMIN"), storeId))
                .thenReturn(true);
        when(userRoleRepository.userHasRoleInStore(targetUserId, "OWNER", storeId)).thenReturn(true);

        assertThrows(ForbiddenException.class,
                () -> employeeService.deleteEmployee(requesterId, targetUserId, storeId));

        verify(userRoleRepository, never()).delete(any(UserRole.class));
    }

    @Test
    void should_not_delete_employee_of_another_store() {
        UUID requesterId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();

        when(storeRepository.findByIdOptional(storeId)).thenReturn(Optional.of(new Store()));
        when(userRoleRepository.userHasAnyRoleInStore(requesterId, Set.of("OWNER", "ADMIN"), storeId))
                .thenReturn(true);
        when(userRoleRepository.findEmployeeRoleInStore(targetUserId, storeId)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> employeeService.deleteEmployee(requesterId, targetUserId, storeId));

        verify(userRoleRepository, never()).delete(any(UserRole.class));
    }
}
