package org.hadiroyan.retailhub.service;

import java.time.Instant;
import java.util.UUID;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.jwt.JsonWebToken;

import io.quarkus.redis.datasource.RedisDataSource;
import io.quarkus.redis.datasource.value.ValueCommands;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * A JWT stays valid until it expires, so ended sessions are remembered in Redis for that long.
 */
@ApplicationScoped
public class TokenRevocationService {

    private static final String TOKEN_KEY_PREFIX = "jwt:revoked:";
    private static final String USER_KEY_PREFIX = "jwt:revoked-until:";

    private final ValueCommands<String, String> valueCommands;
    private final long tokenLifespan;

    public TokenRevocationService(RedisDataSource redisDataSource,
            @ConfigProperty(name = "smallrye.jwt.new-token.lifespan") long tokenLifespan) {
        this.valueCommands = redisDataSource.value(String.class);
        this.tokenLifespan = tokenLifespan;
    }

    /** Ends one session. */
    public void revoke(JsonWebToken token) {
        long secondsLeft = token.getExpirationTime() - Instant.now().getEpochSecond();
        if (secondsLeft > 0) {
            valueCommands.setex(TOKEN_KEY_PREFIX + token.getTokenID(), secondsLeft, "1");
        }
    }

    /** Ends every session the user has at this moment. */
    public void revokeAll(UUID userId) {
        valueCommands.setex(USER_KEY_PREFIX + userId, tokenLifespan, String.valueOf(Instant.now().getEpochSecond()));
    }

    public boolean isRevoked(JsonWebToken token) {
        if (valueCommands.get(TOKEN_KEY_PREFIX + token.getTokenID()) != null) {
            return true;
        }
        String revokedUntil = valueCommands.get(USER_KEY_PREFIX + token.getSubject());
        return revokedUntil != null && token.getIssuedAtTime() <= Long.parseLong(revokedUntil);
    }
}
