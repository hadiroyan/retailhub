package org.hadiroyan.retailhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;

@QuarkusTest
class OtpRateLimiterTest {

    @Inject
    OtpRateLimiter otpRateLimiter;

    @Inject
    RedisDataSource redis;

    UUID userId = UUID.randomUUID();
    UUID otherUserId = UUID.randomUUID();

    @AfterEach
    void cleanUp() {
        otpRateLimiter.reset(userId);
        otpRateLimiter.reset(otherUserId);
    }

    // increment()
    @Test
    void should_count_each_increment_and_expire_within_one_hour() {
        assertEquals(1, otpRateLimiter.increment(userId));
        assertEquals(2, otpRateLimiter.increment(userId));

        long ttl = redis.key().ttl("otp:resend:count:" + userId);
        assertTrue(ttl > 0 && ttl <= 3600, "counter must expire within one hour, ttl=" + ttl);
    }

    @Test
    void should_not_count_increment_of_another_user() {
        otpRateLimiter.increment(otherUserId);

        assertEquals(1, otpRateLimiter.increment(userId));
    }

    // incrementVerifyAttempt()
    @Test
    void should_count_verify_attempts_per_token_and_expire() {
        UUID tokenId = UUID.randomUUID();

        assertEquals(1, otpRateLimiter.incrementVerifyAttempt(tokenId));
        assertEquals(2, otpRateLimiter.incrementVerifyAttempt(tokenId));
        assertEquals(1, otpRateLimiter.incrementVerifyAttempt(UUID.randomUUID()));

        long ttl = redis.key().ttl("otp:verify:count:" + tokenId);
        assertTrue(ttl > 0 && ttl <= 3600, "counter must expire within one hour, ttl=" + ttl);
    }

    @Test
    void should_not_mix_verify_attempts_with_resend_count() {
        otpRateLimiter.incrementVerifyAttempt(userId);

        assertEquals(0, otpRateLimiter.peek(userId));
    }

    // peek()
    @Test
    void should_read_count_without_changing_it() {
        otpRateLimiter.increment(userId);

        assertEquals(1, otpRateLimiter.peek(userId));
        assertEquals(1, otpRateLimiter.peek(userId));
    }

    @Test
    void should_return_zero_when_user_has_no_counter() {
        assertEquals(0, otpRateLimiter.peek(userId));
    }

    // reset()
    @Test
    void should_clear_counter() {
        otpRateLimiter.increment(userId);

        otpRateLimiter.reset(userId);

        assertEquals(0, otpRateLimiter.peek(userId));
    }

    @Test
    void should_not_clear_counter_of_another_user() {
        otpRateLimiter.increment(otherUserId);

        otpRateLimiter.reset(userId);

        assertEquals(1, otpRateLimiter.peek(otherUserId));
    }
}
