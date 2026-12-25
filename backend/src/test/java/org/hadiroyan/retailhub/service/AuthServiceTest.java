package org.hadiroyan.retailhub.service;

import static org.hadiroyan.retailhub.util.TestConstanst.CUSTOMER_EMAIL;
import static org.hadiroyan.retailhub.util.TestConstanst.CUSTOMER_ID;
import static org.hadiroyan.retailhub.util.TestConstanst.DISABLED_USER_EMAIL;
import static org.hadiroyan.retailhub.util.TestConstanst.SUPER_ADMIN_EMAIL;
import static org.hadiroyan.retailhub.util.TestConstanst.TEST_PASSWORD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hadiroyan.retailhub.util.TestConstanst.OWNER_EMAIL;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.hadiroyan.retailhub.dto.request.LoginRequest;
import org.hadiroyan.retailhub.dto.request.RegisterCustomerRequest;
import org.hadiroyan.retailhub.dto.request.RegisterOwnerRequest;
import org.hadiroyan.retailhub.dto.response.ApiResponse;
import org.hadiroyan.retailhub.dto.response.AuthResponse;
import org.hadiroyan.retailhub.dto.response.UserResponse;
import org.hadiroyan.retailhub.exception.AccountDisabledException;
import org.hadiroyan.retailhub.exception.AccountLockedException;
import org.hadiroyan.retailhub.exception.BadRequestException;
import org.hadiroyan.retailhub.exception.EmailAlreadyExistsException;
import org.hadiroyan.retailhub.exception.InvalidEmailFormatException;
import org.hadiroyan.retailhub.exception.NotFoundException;
import org.hadiroyan.retailhub.exception.UnauthorizedException;
import org.hadiroyan.retailhub.exception.ValidationException;
import org.hadiroyan.retailhub.model.EmailVerificationToken;
import org.hadiroyan.retailhub.model.User;
import org.hadiroyan.retailhub.repository.EmailVerificationTokenRepository;
import org.hadiroyan.retailhub.repository.RoleRepository;
import org.hadiroyan.retailhub.repository.UserRepository;
import org.hadiroyan.retailhub.repository.UserRoleRepository;
import org.junit.jupiter.api.Test;

import io.quarkiverse.mailpit.test.InjectMailbox;
import io.quarkiverse.mailpit.test.Mailbox;
import io.quarkiverse.mailpit.test.WithMailbox;
import io.quarkiverse.mailpit.test.model.Message;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.hadiroyan.retailhub.dto.request.ChangePasswordRequest;
import org.hadiroyan.retailhub.dto.request.UpdateProfileRequest;

@QuarkusTest
@WithMailbox
public class AuthServiceTest {

    @Inject
    AuthService authService;

    @Inject
    UserRepository userRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    UserRoleRepository userRoleRepository;

    @Inject
    PasswordService passwordService;

    @Inject
    EmailVerificationTokenRepository emailVerificationTokenRepository;

    @Inject
    EntityManager entityManager;

    @Inject
    OtpRateLimiter otpRateLimiter;

    @InjectMailbox
    Mailbox mailbox;

    @Test
    void should_success_login_with_valid_credentials() {

        LoginRequest request = new LoginRequest();
        request.email = SUPER_ADMIN_EMAIL;
        request.password = TEST_PASSWORD;

        ApiResponse<AuthResponse> response = authService.login(request);

        assertNotNull(response);
        assertEquals(200, response.status);
        assertEquals("Login successful", response.message);
        assertNotNull(response.data);
        assertNotNull(response.data.token, "JWT Token should be generated");
        assertNotNull(response.data.user);
        assertEquals(SUPER_ADMIN_EMAIL, response.data.user.email);
        assertTrue(response.data.user.enabled);
    }

    @Test
    void should_failed_login_with_invalid_emails() {
        LoginRequest request = new LoginRequest();
        request.email = "someuseremail@gmail.com";
        request.password = TEST_PASSWORD;

        assertThrows(UnauthorizedException.class, () -> authService.login(request));
    }

    @Test
    void should_failed_login_with_invalid_password() {
        LoginRequest request = new LoginRequest();
        request.email = SUPER_ADMIN_EMAIL;
        request.password = "ADMIN123";

        assertThrows(UnauthorizedException.class, () -> authService.login(request));
    }

    @Test
    void should_failed_login_for_disabled_account() {
        LoginRequest request = new LoginRequest();
        request.email = DISABLED_USER_EMAIL;
        request.password = TEST_PASSWORD;

        assertThrows(AccountDisabledException.class, () -> authService.login(request));

        otpRateLimiter.resetLoginAttempts(DISABLED_USER_EMAIL);
    }

    @Test
    void should_lock_only_the_guessed_account_after_ten_failed_logins() {
        failLogin(OWNER_EMAIL, 10);

        assertThrows(AccountLockedException.class, () -> authService.login(loginRequest(OWNER_EMAIL, TEST_PASSWORD)));
        assertNotNull(authService.login(loginRequest(CUSTOMER_EMAIL, TEST_PASSWORD)).data.token);

        otpRateLimiter.resetLoginAttempts(OWNER_EMAIL);
        assertNotNull(authService.login(loginRequest(OWNER_EMAIL, TEST_PASSWORD)).data.token);
    }

    @Test
    void should_start_counting_again_after_a_successful_login() {
        failLogin(OWNER_EMAIL, 9);
        authService.login(loginRequest(OWNER_EMAIL, TEST_PASSWORD));
        failLogin(OWNER_EMAIL, 9);

        assertNotNull(authService.login(loginRequest(OWNER_EMAIL, TEST_PASSWORD)).data.token);
    }

    @Test
    void should_lock_an_unknown_email_too_but_not_after_it_registers() {
        String email = "lockedbefore@test.com";
        failLogin(email, 10);
        assertThrows(AccountLockedException.class, () -> authService.login(loginRequest(email, TEST_PASSWORD)));

        registerTestCustomer(email);

        assertNotNull(authService.login(loginRequest(email, TEST_PASSWORD)).data.token);
        cleanupUser(email);
    }

    private void failLogin(String email, int times) {
        for (int i = 0; i < times; i++) {
            UnauthorizedException error = assertThrows(UnauthorizedException.class,
                    () -> authService.login(loginRequest(email, "wrongPassword")));
            assertEquals("Invalid email or password", error.getMessage());
        }
    }

    private LoginRequest loginRequest(String email, String password) {
        LoginRequest request = new LoginRequest();
        request.email = email;
        request.password = password;
        return request;
    }

    @Test
    void should_success_register_owner_with_valid_data() {
        String NEW_OWNER_EMAIL = "newowner@test.com";
        String NEW_OWNER_PASS = "newownerpass";
        String NEW_OWNER_NAME = "New Owner";

        RegisterOwnerRequest request = new RegisterOwnerRequest();
        request.email = NEW_OWNER_EMAIL;
        request.password = NEW_OWNER_PASS;
        request.fullName = NEW_OWNER_NAME;

        ApiResponse<UserResponse> response = authService.registerOwner(request);

        assertNotNull(response);
        assertEquals(201, response.status);
        assertEquals("Account created successfully", response.message);
        assertNotNull(response.data);
        assertEquals(NEW_OWNER_EMAIL, response.data.email);
        assertEquals(NEW_OWNER_NAME, response.data.fullName);
        assertTrue(response.data.enabled);

        Optional<User> savedUser = userRepository.findByEmail(NEW_OWNER_EMAIL);
        assertTrue(savedUser.isPresent(), "User should be available in database");
        assertEquals(NEW_OWNER_EMAIL, savedUser.get().email);

        assertNotEquals(NEW_OWNER_PASS, savedUser.get().password);
        assertTrue(passwordService.verify(NEW_OWNER_PASS, savedUser.get().password));

        assertTrue(savedUser.get().userRoles.stream().anyMatch(ur -> ur.role.name.equals("OWNER")));

        cleanupUser(NEW_OWNER_EMAIL);
    }

    @Test
    void should_failed_register_owner_with_existing_email() {
        RegisterOwnerRequest request = new RegisterOwnerRequest();
        request.email = SUPER_ADMIN_EMAIL;
        request.password = TEST_PASSWORD;
        request.fullName = "Test User";

        EmailAlreadyExistsException exception = assertThrows(
                EmailAlreadyExistsException.class,
                () -> authService.registerOwner(request));

        assertTrue(exception.getMessage().contains(SUPER_ADMIN_EMAIL));
    }

    @Test
    void should_failed_register_owner_with_invalid_email_format() {
        RegisterOwnerRequest request = new RegisterOwnerRequest();
        request.email = "invalid-email";
        request.password = "password123";
        request.fullName = "Test User";

        assertThrows(
                InvalidEmailFormatException.class,
                () -> authService.registerOwner(request));
    }

    @Test
    void should_failed_register_owner_with_empty_name() {
        RegisterOwnerRequest request = new RegisterOwnerRequest();
        request.email = "validemail@test.com";
        request.password = "password123";
        request.fullName = "";

        assertThrows(
                ValidationException.class,
                () -> authService.registerOwner(request));
    }

    @Test
    void should_success_register_customer_with_valid_data() {
        String NEW_CUSTOMER_EMAIL = "newcustomer@test.com";
        String NEW_CUSTOMER_PASS = "newcustomerpass";
        String NEW_CUSTOMER_NAME = "New Customer";

        RegisterCustomerRequest request = new RegisterCustomerRequest();
        request.email = NEW_CUSTOMER_EMAIL;
        request.password = NEW_CUSTOMER_PASS;
        request.fullName = NEW_CUSTOMER_NAME;

        ApiResponse<UserResponse> response = authService.registerCustomer(request);

        assertNotNull(response);
        assertEquals(201, response.status);
        assertEquals("Account created successfully", response.message);
        assertNotNull(response.data);
        assertEquals(NEW_CUSTOMER_EMAIL, response.data.email);
        assertEquals(NEW_CUSTOMER_NAME, response.data.fullName);
        assertTrue(response.data.enabled);

        Optional<User> savedUser = userRepository.findByEmail(NEW_CUSTOMER_EMAIL);
        assertTrue(savedUser.isPresent(), "User should be available in database");
        assertEquals(NEW_CUSTOMER_EMAIL, savedUser.get().email);

        assertNotEquals(NEW_CUSTOMER_EMAIL, savedUser.get().password);
        assertTrue(passwordService.verify(NEW_CUSTOMER_PASS, savedUser.get().password));

        assertTrue(savedUser.get().userRoles.stream().anyMatch(ur -> ur.role.name.equals("CUSTOMER")));

        cleanupUser(NEW_CUSTOMER_EMAIL);
    }

    @Test
    void should_trim_from_fullname() {

        RegisterOwnerRequest request = new RegisterOwnerRequest();
        request.email = "trimtest@test.com";
        request.password = "password123";
        request.fullName = "  My User Test  "; // Whitespace

        ApiResponse<UserResponse> response = authService.registerOwner(request);

        assertEquals("My User Test", response.data.fullName); // Trimmed

        cleanupUser("trimtest@test.com");
    }

    @Test
    void should_get_current_user_successfully() {
        UserResponse response = authService.getCurrentUser(SUPER_ADMIN_EMAIL);

        assertNotNull(response);
        assertEquals(SUPER_ADMIN_EMAIL, response.email);
        assertTrue(response.enabled);
        assertNotNull(response.roles);
        assertTrue(response.roles.contains("SUPER_ADMIN"));
    }

    @Test
    void should_fail_get_current_user_for_nonexistent_email() {
        String email = "nonexistent@test.com";

        assertThrows(NotFoundException.class, () -> authService.getCurrentUser(email));
    }

    @Test
    void should_generate_token_for_user() {
        User user = userRepository.findByEmailWithRolesAndPrivileges(SUPER_ADMIN_EMAIL)
                .orElseThrow();

        String token = authService.generateTokenForUser(user);

        assertNotNull(token);
        assertFalse(token.isEmpty());
        assertEquals(3, token.split("\\.").length, "JWT should have 3 parts");
    }

    // OTP — verifyOtp
    @Test
    void should_success_verify_otp_with_valid_otp() {
        String email = CUSTOMER_EMAIL;
        User user = userRepository.findByEmail(email).orElseThrow();

        // generate OTP manually because the registration flow does not yet include OTP
        authService.generateAndSendOtp(user);

        EmailVerificationToken token = emailVerificationTokenRepository
                .findLatestActiveByUserId(user.id)
                .orElseThrow();

        authService.verifyOtp(email, token.otp);

        entityManager.clear();

        assertTrue(userRepository.findByEmail(email).orElseThrow().emailVerified);

        // reset user state and token
        resetVerifiedState(user.id, user.email);
    }

    @Test
    void should_fail_verify_otp_with_wrong_otp() {
        String email = CUSTOMER_EMAIL;
        User user = userRepository.findByEmail(email).orElseThrow();

        authService.generateAndSendOtp(user);

        assertThrows(BadRequestException.class,
                () -> authService.verifyOtp(email, "000000"));

        resetVerifiedState(user.id, user.email);
    }

    @Test
    void should_accept_valid_otp_on_the_last_allowed_attempt() {
        User user = userRepository.findByEmail(CUSTOMER_EMAIL).orElseThrow();
        authService.generateAndSendOtp(user);
        String otp = activeOtp(user);

        guessWrongOtp(4);
        authService.verifyOtp(CUSTOMER_EMAIL, otp);

        entityManager.clear();
        assertTrue(userRepository.findByEmail(CUSTOMER_EMAIL).orElseThrow().emailVerified);

        resetVerifiedState(user.id, user.email);
    }

    @Test
    void should_reject_valid_otp_after_too_many_wrong_attempts_until_a_new_one_is_sent() {
        User user = userRepository.findByEmail(CUSTOMER_EMAIL).orElseThrow();
        authService.generateAndSendOtp(user);
        String otp = activeOtp(user);

        guessWrongOtp(5);
        assertThrows(BadRequestException.class, () -> authService.verifyOtp(CUSTOMER_EMAIL, otp));

        entityManager.clear();
        assertFalse(userRepository.findByEmail(CUSTOMER_EMAIL).orElseThrow().emailVerified);

        authService.resendOtp(CUSTOMER_EMAIL);
        authService.verifyOtp(CUSTOMER_EMAIL, activeOtp(user));

        entityManager.clear();
        assertTrue(userRepository.findByEmail(CUSTOMER_EMAIL).orElseThrow().emailVerified);

        resetVerifiedState(user.id, user.email);
    }

    private List<Message> otpEmails() {
        return mailbox.find("to:" + CUSTOMER_EMAIL, 0, 10);
    }

    private String activeOtp(User user) {
        return emailVerificationTokenRepository.findLatestActiveByUserId(user.id).orElseThrow().otp;
    }

    private void guessWrongOtp(int times) {
        for (int i = 0; i < times; i++) {
            assertThrows(BadRequestException.class, () -> authService.verifyOtp(CUSTOMER_EMAIL, "000000"));
        }
    }

    @Test
    void should_fail_verify_otp_when_already_verified() {
        String email = CUSTOMER_EMAIL;

        setEmailVerified(CUSTOMER_EMAIL, true);

        authService.generateAndSendOtp(
                userRepository.findByEmail(email).orElseThrow());

        EmailVerificationToken token = emailVerificationTokenRepository
                .findLatestActiveByUserId(CUSTOMER_ID)
                .orElseThrow();

        assertThrows(BadRequestException.class,
                () -> authService.verifyOtp(email, token.otp));

        resetVerifiedState(CUSTOMER_ID, email);
    }

    @Test
    void should_fail_verify_otp_when_no_active_token() {
        String email = CUSTOMER_EMAIL;
        // does not generate an OTP at all

        assertThrows(BadRequestException.class,
                () -> authService.verifyOtp(email, "123456"));
    }

    @Test
    void should_success_resend_otp() {
        String email = CUSTOMER_EMAIL;
        User user = userRepository.findByEmail(email).orElseThrow();

        authService.generateAndSendOtp(user);

        String firstOtp = emailVerificationTokenRepository
                .findLatestActiveByUserId(user.id)
                .orElseThrow().otp;

        authService.resendOtp(email);

        String newOtp = emailVerificationTokenRepository
                .findLatestActiveByUserId(user.id)
                .orElseThrow().otp;

        assertNotEquals(firstOtp, newOtp);

        resetVerifiedState(user.id, user.email);
    }

    @Test
    void should_fail_resend_otp_when_already_verified() {
        String email = CUSTOMER_EMAIL;
        setEmailVerified(email, true);

        assertThrows(BadRequestException.class,
                () -> authService.resendOtp(email));

        resetVerifiedState(CUSTOMER_ID, email);
    }

    @Test
    void should_fail_resend_otp_when_rate_limit_exceeded() {
        String email = CUSTOMER_EMAIL;
        User user = userRepository.findByEmail(email).orElseThrow();

        // Generate 5 OTPs — use `generateAndSendOtp` directly, not `resendOtp`
        // to avoid hitting the rate limit midway
        for (int i = 0; i < 5; i++) {
            authService.generateAndSendOtp(user);
        }

        // The 6th request via resendOTP must hit the rate limit
        assertThrows(BadRequestException.class,
                () -> authService.resendOtp(email));

        resetVerifiedState(user.id, user.email);
    }

    @Transactional
    public void setEmailVerified(String email, boolean verified) {
        User user = userRepository.findByEmail(email).orElseThrow();
        user.emailVerified = verified;
    }

    @Transactional
    public void resetVerifiedState(UUID userId, String email) {
        // Set “emailVerified” to false
        User user = userRepository.findByEmail(email).orElseThrow();
        user.emailVerified = false;
        // Delete all tokens
        emailVerificationTokenRepository.delete("user.id", userId);
        otpRateLimiter.reset(userId);
    }

    @Transactional
    public void cleanupUser(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            emailVerificationTokenRepository.delete("user.id", user.id);
            userRepository.delete(user);
        });
    }

    @Test
    void should_failed_register_customer_with_existing_email() {
        RegisterCustomerRequest request = new RegisterCustomerRequest();
        request.email = SUPER_ADMIN_EMAIL;
        request.password = TEST_PASSWORD;
        request.fullName = "Another Name";

        assertThrows(EmailAlreadyExistsException.class, () -> authService.registerCustomer(request));

        entityManager.clear();
        assertEquals("Test Super Admin", userRepository.findByEmail(SUPER_ADMIN_EMAIL).orElseThrow().fullName);
    }

    @Test
    void should_failed_register_customer_with_weak_password() {
        RegisterCustomerRequest request = new RegisterCustomerRequest();
        request.email = "weakpass@test.com";
        request.password = "short";
        request.fullName = "Weak Password";

        assertThrows(RuntimeException.class, () -> authService.registerCustomer(request));

        assertFalse(userRepository.existsByEmail("weakpass@test.com"));
    }

    @Test
    void should_fail_generate_token_for_user_without_id() {
        User user = new User("noid@test.com", "hashed", "No Id");

        assertThrows(RuntimeException.class, () -> authService.generateTokenForUser(user));
    }

    // OTP — generateAndSendOtp
    @Test
    void should_generate_active_six_digit_otp_and_count_it() {
        User user = userRepository.findByEmail(CUSTOMER_EMAIL).orElseThrow();
        otpRateLimiter.reset(user.id);

        authService.generateAndSendOtp(user);

        EmailVerificationToken token = emailVerificationTokenRepository
                .findLatestActiveByUserId(user.id).orElseThrow();
        assertTrue(token.otp.matches("\\d{6}"));
        assertFalse(token.used);
        assertEquals(1, otpRateLimiter.peek(user.id));

        resetVerifiedState(user.id, user.email);
    }

    @Test
    void should_not_generate_otp_for_unsaved_user() {
        User user = new User("unsaved@test.com", "hashed", "Unsaved User");
        user.id = UUID.randomUUID();

        assertThrows(RuntimeException.class, () -> authService.generateAndSendOtp(user));

        assertTrue(emailVerificationTokenRepository.findLatestActiveByUserId(user.id).isEmpty());
        otpRateLimiter.reset(user.id);
    }

    @Test
    void should_send_otp_email_only_after_commit() {
        User user = userRepository.findByEmail(CUSTOMER_EMAIL).orElseThrow();
        mailbox.clear();

        QuarkusTransaction.requiringNew().run(() -> {
            authService.generateAndSendOtp(user);
            assertEquals(0, otpEmails().size());
        });

        assertEquals(1, otpEmails().size());
        assertTrue(mailbox.findFirst("to:" + CUSTOMER_EMAIL).getText().contains(activeOtp(user)));

        resetVerifiedState(user.id, user.email);
    }

    @Test
    void should_not_send_otp_email_when_the_transaction_rolls_back() {
        User user = userRepository.findByEmail(CUSTOMER_EMAIL).orElseThrow();
        mailbox.clear();

        assertThrows(IllegalStateException.class, () -> QuarkusTransaction.requiringNew().run(() -> {
            authService.generateAndSendOtp(user);
            throw new IllegalStateException("rollback");
        }));

        assertEquals(0, otpEmails().size());
        assertTrue(emailVerificationTokenRepository.findLatestActiveByUserId(user.id).isEmpty());

        resetVerifiedState(user.id, user.email);
    }

    // updateProfile
    @Test
    void should_update_profile_successfully() {
        registerTestCustomer("profile@test.com");
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.fullName = "Changed Name";
        request.phone = "08123456789";
        request.address = "Jl. Sudirman No. 1";

        UserResponse response = authService.updateProfile("profile@test.com", request);

        assertEquals("Changed Name", response.fullName);
        entityManager.clear();
        User saved = userRepository.findByEmail("profile@test.com").orElseThrow();
        assertEquals("Changed Name", saved.fullName);
        assertEquals("08123456789", saved.phone);
        assertEquals("Jl. Sudirman No. 1", saved.address);

        cleanupUser("profile@test.com");
    }

    @Test
    void should_fail_update_profile_for_nonexistent_email() {
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.fullName = "Changed Name";

        assertThrows(NotFoundException.class,
                () -> authService.updateProfile("nonexistent@test.com", request));

        assertFalse(userRepository.existsByEmail("nonexistent@test.com"));
    }

    // changePassword
    @Test
    void should_change_password_successfully() {
        registerTestCustomer("changepass@test.com");

        authService.changePassword("changepass@test.com",
                changePasswordRequest(TEST_PASSWORD, "newPassword456", "newPassword456"));

        assertPassword("changepass@test.com", "newPassword456");
        LoginRequest oldLogin = new LoginRequest();
        oldLogin.email = "changepass@test.com";
        oldLogin.password = TEST_PASSWORD;
        assertThrows(UnauthorizedException.class, () -> authService.login(oldLogin));

        cleanupUser("changepass@test.com");
    }

    @Test
    void should_fail_change_password_with_wrong_current_password() {
        assertThrows(BadRequestException.class, () -> authService.changePassword(OWNER_EMAIL,
                changePasswordRequest("wrongPassword", "newPassword456", "newPassword456")));

        assertPassword(OWNER_EMAIL, TEST_PASSWORD);
    }

    @Test
    void should_fail_change_password_when_confirmation_does_not_match() {
        assertThrows(BadRequestException.class, () -> authService.changePassword(OWNER_EMAIL,
                changePasswordRequest(TEST_PASSWORD, "newPassword456", "different789")));

        assertPassword(OWNER_EMAIL, TEST_PASSWORD);
    }

    @Test
    void should_fail_change_password_when_new_password_is_the_same() {
        assertThrows(BadRequestException.class, () -> authService.changePassword(OWNER_EMAIL,
                changePasswordRequest(TEST_PASSWORD, TEST_PASSWORD, TEST_PASSWORD)));

        assertPassword(OWNER_EMAIL, TEST_PASSWORD);
    }

    @Test
    void should_fail_change_password_when_new_password_is_longer_than_bcrypt_reads() {
        String tooLong = "a".repeat(73);

        assertThrows(ValidationException.class, () -> authService.changePassword(OWNER_EMAIL,
                changePasswordRequest(TEST_PASSWORD, tooLong, tooLong)));

        assertPassword(OWNER_EMAIL, TEST_PASSWORD);
    }

    private void registerTestCustomer(String email) {
        RegisterCustomerRequest request = new RegisterCustomerRequest();
        request.email = email;
        request.password = TEST_PASSWORD;
        request.fullName = "Test Customer";
        authService.registerCustomer(request);
    }

    private ChangePasswordRequest changePasswordRequest(String current, String newPassword, String confirm) {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.currentPassword = current;
        request.newPassword = newPassword;
        request.confirmPassword = confirm;
        return request;
    }

    private void assertPassword(String email, String expected) {
        entityManager.clear();
        assertTrue(passwordService.verify(expected, userRepository.findByEmail(email).orElseThrow().password));
    }
}
