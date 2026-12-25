package org.hadiroyan.retailhub.service;

import java.time.Duration;
import java.util.UUID;

import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.redis.datasource.keys.ExpireArgs;
import io.quarkus.redis.datasource.keys.KeyCommands;
import io.quarkus.redis.datasource.value.ValueCommands;
import jakarta.enterprise.context.ApplicationScoped;

/** Counts OTP requests, OTP guesses and login attempts in Redis. */
@ApplicationScoped
public class OtpRateLimiter {

    private static final String KEY_PREFIX = "otp:resend:count:";
    private static final String VERIFY_KEY_PREFIX = "otp:verify:count:";
    private static final String LOGIN_KEY_PREFIX = "login:attempt:count:";
    private static final Duration WINDOW = Duration.ofHours(1);

    private final ValueCommands<String, String> valueCommands;
    private final KeyCommands<String> keyCommands;

    public OtpRateLimiter(RedisDataSource redisDataSource) {
        this.valueCommands = redisDataSource.value(String.class);
        this.keyCommands = redisDataSource.key();
    }

    /**
     * Increments the counter for the given user. 
     * Called every time an OTP is actually generated and sent
     */
    public long increment(UUID userId) {
        return incrementKey(KEY_PREFIX + userId, WINDOW);
    }

    /**
     * Counts a verification attempt for one OTP. The key is the token id, so a new
     * OTP starts from zero.
     */
    public long incrementVerifyAttempt(UUID tokenId) {
        return incrementKey(VERIFY_KEY_PREFIX + tokenId, WINDOW);
    }

    /**
     * Counts a login attempt for an email, also when no account has it. The count starts
     * again when the window that began with the first attempt is over.
     */
    public long incrementLoginAttempt(String email, Duration window) {
        return incrementKey(LOGIN_KEY_PREFIX + email, window);
    }

    public void resetLoginAttempts(String email) {
        keyCommands.del(LOGIN_KEY_PREFIX + email);
    }

    private long incrementKey(String key, Duration window) {
        long count = valueCommands.incr(key);
        // Not only at count 1: a key left without an expiry would block the account forever
        keyCommands.expire(key, window, new ExpireArgs().nx());
        return count;
    }

    /**
     * Reads the current count without incrementing it. Used by
     * {@code resendOtp} to check the limit BEFORE generating a new OTP
     */
    public long peek(UUID userId) {
        String value = valueCommands.get(KEY_PREFIX + userId);
        return value == null ? 0 : Long.parseLong(value);
    }

    /**
     * Clears the counter for a user. Mainly useful in tests
     */
    public void reset(UUID userId) {
        keyCommands.del(KEY_PREFIX + userId);
    }
}
