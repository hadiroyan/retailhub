package org.hadiroyan.retailhub.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.ws.rs.core.NewCookie;

class CookieUtilTest {

    CookieUtil cookieUtil;

    @BeforeEach
    void setUp() {
        cookieUtil = new CookieUtil();
        cookieUtil.cookieName = "jwt";
        cookieUtil.cookiePath = "/";
        cookieUtil.cookieDomain = "example.com";
        cookieUtil.httpOnly = true;
        cookieUtil.secure = true;
        cookieUtil.sameSite = "lax";
        cookieUtil.maxAge = 3600;
    }

    // createJwtCookie()
    @Test
    void should_create_jwt_cookie_from_configuration() {
        NewCookie cookie = cookieUtil.createJwtCookie("token-value");

        assertEquals("jwt", cookie.getName());
        assertEquals("token-value", cookie.getValue());
        assertEquals("/", cookie.getPath());
        assertEquals("example.com", cookie.getDomain());
        assertEquals(3600, cookie.getMaxAge());
        assertEquals(NewCookie.SameSite.LAX, cookie.getSameSite());
        assertTrue(cookie.isHttpOnly());
        assertTrue(cookie.isSecure());
    }

    @Test
    void should_fall_back_to_strict_when_same_site_is_unknown() {
        cookieUtil.sameSite = "invalid";

        assertEquals(NewCookie.SameSite.STRICT, cookieUtil.createJwtCookie("token-value").getSameSite());
    }

    // createLogoutCookie()
    @Test
    void should_create_expired_logout_cookie() {
        NewCookie cookie = cookieUtil.createLogoutCookie();

        assertEquals("jwt", cookie.getName());
        assertEquals(0, cookie.getMaxAge());
        assertTrue(cookie.isHttpOnly());
        assertTrue(cookie.isSecure());
    }

    @Test
    void should_not_keep_token_in_logout_cookie() {
        cookieUtil.createJwtCookie("token-value");

        assertEquals("", cookieUtil.createLogoutCookie().getValue());
    }

    // getCookieName()
    @Test
    void should_return_configured_cookie_name() {
        assertEquals("jwt", cookieUtil.getCookieName());
    }

    @Test
    void should_not_return_hardcoded_cookie_name() {
        cookieUtil.cookieName = "session";

        assertNotEquals("jwt", cookieUtil.getCookieName());
        assertEquals("session", cookieUtil.createJwtCookie("token-value").getName());
    }
}
