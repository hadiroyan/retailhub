package org.hadiroyan.retailhub.repository;

import static org.hadiroyan.retailhub.util.TestConstanst.CUSTOMER_ID;
import static org.hadiroyan.retailhub.util.TestConstanst.OWNER_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.UUID;

import org.hadiroyan.retailhub.model.EmailVerificationToken;
import org.hadiroyan.retailhub.model.User;
import org.junit.jupiter.api.Test;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

@QuarkusTest
class EmailVerificationTokenRepositoryTest {

    @Inject
    EmailVerificationTokenRepository tokenRepository;

    // findLatestActiveByUserId()
    @Test
    @TestTransaction
    void should_find_latest_active_token() {
        persistToken(CUSTOMER_ID, "111111", LocalDateTime.now().minusMinutes(2), 10, false);
        persistToken(CUSTOMER_ID, "222222", LocalDateTime.now(), 10, false);

        assertEquals("222222", tokenRepository.findLatestActiveByUserId(CUSTOMER_ID).orElseThrow().otp);
    }

    @Test
    @TestTransaction
    void should_not_find_used_or_expired_token() {
        persistToken(CUSTOMER_ID, "111111", LocalDateTime.now(), 10, true);
        persistToken(CUSTOMER_ID, "222222", LocalDateTime.now().minusMinutes(20), -10, false);

        assertTrue(tokenRepository.findLatestActiveByUserId(CUSTOMER_ID).isEmpty());
    }

    // invalidateAllByUserId()
    @Test
    @TestTransaction
    void should_invalidate_all_tokens_of_user() {
        persistToken(CUSTOMER_ID, "111111", LocalDateTime.now(), 10, false);
        persistToken(CUSTOMER_ID, "222222", LocalDateTime.now(), 10, false);

        tokenRepository.invalidateAllByUserId(CUSTOMER_ID);

        assertTrue(tokenRepository.findLatestActiveByUserId(CUSTOMER_ID).isEmpty());
        assertEquals(2, tokenRepository.count("user.id = ?1 AND used = true", CUSTOMER_ID));
    }

    @Test
    @TestTransaction
    void should_not_invalidate_tokens_of_another_user() {
        persistToken(OWNER_ID, "333333", LocalDateTime.now(), 10, false);

        tokenRepository.invalidateAllByUserId(CUSTOMER_ID);

        assertEquals("333333", tokenRepository.findLatestActiveByUserId(OWNER_ID).orElseThrow().otp);
    }

    private void persistToken(UUID userId, String otp, LocalDateTime createdAt, int expiresInMinutes, boolean used) {
        EmailVerificationToken token = new EmailVerificationToken();
        token.user = User.findById(userId);
        token.otp = otp;
        token.createdAt = createdAt;
        token.expiresAt = LocalDateTime.now().plusMinutes(expiresInMinutes);
        token.used = used;
        token.persist();
    }
}
