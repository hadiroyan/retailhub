package org.hadiroyan.retailhub.utils;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.quarkus.test.security.jwt.Claim;
import io.quarkus.test.security.jwt.JwtSecurity;
import jakarta.inject.Inject;
import org.hadiroyan.retailhub.exception.UnauthorizedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hadiroyan.retailhub.model.Role;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.model.UserRole;
import org.hadiroyan.retailhub.service.JwtTokenService;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.jwt.auth.principal.JWTParser;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
@DisplayName("CurrentUserUtil Test")
class CurrentUserUtilTest {

    @Inject
    CurrentUserUtil currentUser;

    static final String USER_ID_STR = "11111111-1111-1111-1111-111111111111";
    static final UUID USER_ID = UUID.fromString(USER_ID_STR);
    static final UUID STORE_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    // =====================================================
    // getUserId()
    // =====================================================

    @Test
    @TestSecurity(user = USER_ID_STR, roles = "OWNER")
    @JwtSecurity(claims = {
            @Claim(key = "sub", value = USER_ID_STR)
    })
    void getUserId_shouldReturnUUID_whenAuthenticated() {
        UUID result = currentUser.getUserId();
        assertEquals(USER_ID, result);
    }

    @Test
    void getUserId_shouldThrowException_whenAnonymous() {
        assertThrows(UnauthorizedException.class, () -> {
            currentUser.getUserId();
        });
    }

    // =====================================================
    // getUserIdOptional()
    // =====================================================

    @Test
    @TestSecurity(user = USER_ID_STR, roles = "OWNER")
    @JwtSecurity(claims = {
            @Claim(key = "sub", value = USER_ID_STR)
    })
    void getUserIdOptional_shouldReturnValue_whenAuthenticated() {
        Optional<UUID> result = currentUser.getUserIdOptional();

        assertTrue(result.isPresent());
        assertEquals(USER_ID, result.get());
    }

    @Test
    void getUserIdOptional_shouldReturnEmpty_whenAnonymous() {
        Optional<UUID> result = currentUser.getUserIdOptional();

        assertTrue(result.isEmpty());
    }

    // =====================================================
    // getEmail()
    // =====================================================

    @Test
    @TestSecurity(user = USER_ID_STR, roles = "OWNER")
    @JwtSecurity(claims = {
            @Claim(key = "upn", value = "owner@example.com")
    })
    void getEmail_shouldReturnEmail_whenAuthenticated() {
        String email = currentUser.getEmail();
        assertEquals("owner@example.com", email);
    }

    // =====================================================
    // getRoles()
    // =====================================================

    @Test
    @TestSecurity(user = USER_ID_STR, roles = { "OWNER", "CUSTOMER" })
    void getRoles_shouldReturnRoles_whenAuthenticated() {
        Set<String> roles = currentUser.getRoles();

        assertTrue(roles.contains("OWNER"));
        assertTrue(roles.contains("CUSTOMER"));
    }

    // =====================================================
    // hasRole()
    // =====================================================

    @Test
    @TestSecurity(user = USER_ID_STR, roles = "OWNER")
    void hasRole_shouldReturnTrue_whenUserHasRole() {
        assertTrue(currentUser.hasRole("OWNER"));
        assertFalse(currentUser.hasRole("SUPER_ADMIN"));
    }

    // =====================================================
    // hasStoreAccess() (simple version)
    // =====================================================

    @Test
    @TestSecurity(user = USER_ID_STR, roles = "SUPER_ADMIN")
    void hasStoreAccess_shouldReturnTrue_forSuperAdmin() {
        assertTrue(currentUser.hasStoreAccess(STORE_ID));
    }

    @Test
    void hasStoreAccess_shouldReturnFalse_forAnonymous() {
        assertFalse(currentUser.hasStoreAccess(STORE_ID));
    }

    // =====================================================
    // getEmail(), getRoles(), isAnonymous(), hasRole()
    // =====================================================

    @Test
    void getEmail_shouldThrowException_whenAnonymous() {
        assertThrows(UnauthorizedException.class, () -> currentUser.getEmail());
    }

    @Test
    @TestSecurity(user = USER_ID_STR, roles = {})
    void getRoles_shouldThrowException_whenTokenHasNoRoles() {
        assertThrows(UnauthorizedException.class, () -> currentUser.getRoles());
    }

    @Test
    void getRoles_shouldReturnEmpty_whenAnonymous() {
        assertTrue(currentUser.getRoles().isEmpty());
    }

    @Test
    void isAnonymous_shouldReturnTrue_whenNoUser() {
        assertTrue(currentUser.isAnonymous());
        assertFalse(currentUser.hasRole("OWNER"));
    }

    @Test
    @TestSecurity(user = USER_ID_STR, roles = "OWNER")
    void isAnonymous_shouldReturnFalse_whenAuthenticated() {
        assertFalse(currentUser.isAnonymous());
    }

    // =====================================================
    // Store claims, read from a real signed token
    // =====================================================

    @Inject
    JwtTokenService jwtTokenService;

    @Inject
    JWTParser jwtParser;

    @Test
    void storeClaims_shouldGiveNoAccess_whenOwnerHasNoStore() throws Exception {
        CurrentUserUtil owner = userWithToken("OWNER");

        assertTrue(owner.getOwnerStoreIds().isEmpty());
        assertFalse(owner.ownsStore(STORE_ID));
        assertFalse(owner.hasStoreAccess(STORE_ID));
    }

    @Test
    void storeClaims_shouldGiveNoAccess_whenEmployeeHasNoStore() throws Exception {
        CurrentUserUtil staff = userWithToken("STAFF");

        assertTrue(staff.getAssignedStoreId().isEmpty());
        assertFalse(staff.isAssignedToStore(STORE_ID));
        assertFalse(staff.hasStoreAccess(STORE_ID));
    }

    private CurrentUserUtil userWithToken(String roleName) throws Exception {
        Role role = new Role();
        role.name = roleName;
        User user = new User("member@test.com", "hashed", "Member");
        user.id = USER_ID;
        user.userRoles.add(new UserRole(user, role));

        CurrentUserUtil util = new CurrentUserUtil();
        util.jwt = jwtParser.parse(jwtTokenService.generateToken(user));
        util.identity = QuarkusSecurityIdentity.builder().setPrincipal(util.jwt).addRole(roleName).build();
        return util;
    }
}
