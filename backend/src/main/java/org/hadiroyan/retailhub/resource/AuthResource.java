package org.hadiroyan.retailhub.resource;

import java.util.UUID;

import org.eclipse.microprofile.jwt.JsonWebToken;
import org.hadiroyan.retailhub.dto.request.ChangePasswordRequest;
import org.hadiroyan.retailhub.dto.request.DeleteAccountRequest;
import org.hadiroyan.retailhub.dto.request.LoginRequest;
import org.hadiroyan.retailhub.dto.request.RegisterCustomerRequest;
import org.hadiroyan.retailhub.dto.request.RegisterOwnerRequest;
import org.hadiroyan.retailhub.dto.request.UpdateProfileRequest;
import org.hadiroyan.retailhub.dto.request.VerifyOtpRequest;
import org.hadiroyan.retailhub.dto.response.ApiResponse;
import org.hadiroyan.retailhub.dto.response.AuthResponse;
import org.hadiroyan.retailhub.dto.response.UserResponse;
import org.hadiroyan.retailhub.service.AuthService;
import org.hadiroyan.retailhub.service.TokenRevocationService;
import org.hadiroyan.retailhub.utils.CookieUtil;
import org.hadiroyan.retailhub.utils.CurrentUserUtil;
import org.jboss.logging.Logger;

import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.NewCookie;
import jakarta.ws.rs.core.Response;

@Path("/api/auth")
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    private static final Logger LOG = Logger.getLogger(AuthResource.class);

    @Inject
    AuthService authService;

    @Inject
    TokenRevocationService tokenRevocationService;

    @Inject
    CookieUtil cookieUtil;

    @Inject
    JsonWebToken jwt;

    @Inject
    CurrentUserUtil currentUser;

    @POST
    @Path("/login")
    @PermitAll
    @Consumes(MediaType.APPLICATION_JSON)
    public Response login(@Valid LoginRequest request) {
        LOG.debugf("action=LOGIN_REQUEST email=%s", request.email);

        ApiResponse<AuthResponse> response = authService.login(request);
        NewCookie cookie = cookieUtil.createJwtCookie(response.data.token);

        LOG.infof("action=LOGIN_RESPONSE email=%s", request.email);

        return Response.ok(response)
                .cookie(cookie)
                .build();
    }

    @POST
    @Path("/register-customer")
    @PermitAll
    @Consumes(MediaType.APPLICATION_JSON)
    public Response registerCustomer(@Valid RegisterCustomerRequest request) {
        LOG.debugf("action=REGISTER_CUSTOMER_REQUEST email=%s", request.email);

        ApiResponse<UserResponse> response = authService.registerCustomer(request);

        // Auto-login
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.email = response.data.email;
        loginRequest.password = request.password;

        ApiResponse<AuthResponse> loginResponse = authService.login(loginRequest);

        ApiResponse<AuthResponse> registrationResponse = new ApiResponse<>();
        registrationResponse.status = 201;
        registrationResponse.message = "Account created successfully. You are now logged in.";
        registrationResponse.data = loginResponse.data;
        NewCookie cookie = cookieUtil.createJwtCookie(loginResponse.data.token);

        LOG.infof("action=REGISTER_CUSTOMER_RESPONSE email=%s", request.email);
        return Response.status(Response.Status.CREATED)
                .entity(registrationResponse)
                .cookie(cookie)
                .build();
    }

    @POST
    @Path("/register-owner")
    @PermitAll
    @Consumes(MediaType.APPLICATION_JSON)
    public Response registerOwner(@Valid RegisterOwnerRequest request) {
        LOG.debugf("action=REGISTER_OWNER_REQUEST email=%s", request.email);

        ApiResponse<UserResponse> response = authService.registerOwner(request);

        // Auto-login
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.email = response.data.email;
        loginRequest.password = request.password;

        ApiResponse<AuthResponse> loginResponse = authService.login(loginRequest);

        ApiResponse<AuthResponse> registrationResponse = new ApiResponse<>();
        registrationResponse.status = 201;
        registrationResponse.message = "Account created successfully. You are now logged in.";
        registrationResponse.data = loginResponse.data;
        NewCookie cookie = cookieUtil.createJwtCookie(loginResponse.data.token);

        LOG.infof("action=REGISTER_OWNER_RESPONSE email=%s", request.email);
        return Response.status(Response.Status.CREATED)
                .entity(registrationResponse)
                .cookie(cookie)
                .build();
    }

    @GET
    @Path("/me")
    @RolesAllowed({ "SUPER_ADMIN", "OWNER", "ADMIN", "MANAGER", "STAFF", "CUSTOMER" })
    @Consumes(MediaType.APPLICATION_JSON)
    public Response getCurrentUser() {
        // Get email from JWT token's upn claim (principal name)
        String email = jwt.getName();
        LOG.debugf("action=GET_CURRENT_USER_REQUEST email=%s", email);

        UserResponse userResponse = authService.getCurrentUser(email);

        LOG.infof("action=GET_CURRENT_USER_RESPONSE email=%s userId=%s",
                email, userResponse.id);

        return Response.ok(ApiResponse.success(
                "Current user retrieved successfully",
                userResponse)).build();
    }

    @PUT
    @Path("/me")
    @RolesAllowed({ "SUPER_ADMIN", "OWNER", "ADMIN", "MANAGER", "STAFF", "CUSTOMER" })
    @Consumes(MediaType.APPLICATION_JSON)
    public Response updateProfile(@Valid UpdateProfileRequest request) {
        String email = jwt.getName();
        LOG.debugf("action=UPDATE_PROFILE_REQUEST email=%s", email);

        UserResponse userResponse = authService.updateProfile(email, request);

        LOG.infof("action=UPDATE_PROFILE_RESPONSE email=%s userId=%s",
                email, userResponse.id);

        return Response.ok(ApiResponse.success(
                "Profile updated successfully",
                userResponse)).build();
    }

    @POST
    @Path("/change-password")
    @RolesAllowed({ "SUPER_ADMIN", "OWNER", "ADMIN", "MANAGER", "STAFF", "CUSTOMER" })
    @Consumes(MediaType.APPLICATION_JSON)
    public Response changePassword(@Valid ChangePasswordRequest request) {
        String email = jwt.getName();
        LOG.debugf("action=CHANGE_PASSWORD_REQUEST email=%s", email);

        authService.changePassword(email, request);

        // Clear JWT cookie — force logout
        var logoutCookie = cookieUtil.createLogoutCookie();

        LOG.infof("action=CHANGE_PASSWORD_RESPONSE email=%s", email);

        return Response.ok(ApiResponse.success("Password changed successfully. Please login again."))
                .cookie(logoutCookie)
                .build();
    }

    @DELETE
    @Path("/me")
    @RolesAllowed({ "OWNER", "ADMIN", "MANAGER", "STAFF", "CUSTOMER" })
    @Consumes(MediaType.APPLICATION_JSON)
    public Response deleteAccount(@Valid DeleteAccountRequest request) {
        UUID userId = currentUser.getUserId();
        LOG.debugf("action=DELETE_ACCOUNT_REQUEST userId=%s", userId);

        authService.deleteAccount(userId, request);

        LOG.infof("action=DELETE_ACCOUNT_RESPONSE userId=%s", userId);

        return Response.ok(ApiResponse.success("Account deleted successfully"))
                .cookie(cookieUtil.createLogoutCookie())
                .build();
    }

    @POST
    @Path("/logout")
    @PermitAll
    public Response logout() {
        LOG.debug("action=LOGOUT_REQUEST");

        if (!currentUser.isAnonymous()) {
            tokenRevocationService.revoke(jwt);
        }

        var logoutCookie = cookieUtil.createLogoutCookie();

        LOG.info("action=LOGOUT_RESPONSE");

        return Response.ok(ApiResponse.success("Logout successful"))
                .cookie(logoutCookie)
                .build();
    }

    @POST
    @Path("/verify-email")
    @RolesAllowed({ "OWNER", "CUSTOMER", "ADMIN", "MANAGER", "STAFF" })
    public Response verifyEmail(@Valid VerifyOtpRequest request) {
        String email = currentUser.getEmail();
        LOG.debugf("action=VERIFY_EMAIL_REQUEST email=%s", email);

        authService.verifyOtp(email, request.otp);

        LOG.infof("action=VERIFY_EMAIL_RESPONSE email=%s", email);

        return Response.ok(ApiResponse.success("Email verified successfully")).build();
    }

    @POST
    @Path("/resend-otp")
    @RolesAllowed({ "OWNER", "CUSTOMER", "ADMIN", "MANAGER", "STAFF" })
    public Response resendOtp() {
        String email = currentUser.getEmail();
        LOG.debugf("action=RESEND_OTP_REQUEST email=%s", email);

        authService.resendOtp(email);

        LOG.infof("action=RESEND_OTP_RESPONSE email=%s", email);

        return Response.ok(ApiResponse.success("OTP sent successfully")).build();
    }
}
