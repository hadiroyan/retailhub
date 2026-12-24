package org.hadiroyan.retailhub.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;

import org.hadiroyan.retailhub.dto.response.EmployeeResponse;
import org.hadiroyan.retailhub.model.Role;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.model.UserRole;
import org.junit.jupiter.api.Test;

class EmployeeMapperTest {

    EmployeeMapper mapper = new EmployeeMapper();

    @Test
    void should_map_employee_with_role() {
        User user = new User("staff@mail.com", "hashed-password", "Staff One");
        user.id = UUID.randomUUID();
        Role role = new Role();
        role.name = "STAFF";
        user.userRoles.add(new UserRole(user, role, UUID.randomUUID()));

        EmployeeResponse response = mapper.toResponse(user);

        assertEquals(user.id, response.id);
        assertEquals("Staff One", response.fullName);
        assertEquals("staff@mail.com", response.email);
        assertEquals("STAFF", response.role);
    }

    @Test
    void should_return_null_role_when_user_has_no_role() {
        User user = new User("staff@mail.com", "hashed-password", "Staff One");

        assertNull(mapper.toResponse(user).role);
    }
}
