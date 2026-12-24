package org.hadiroyan.retailhub.config;

import org.eclipse.microprofile.jwt.JsonWebToken;
import org.hadiroyan.retailhub.service.TokenRevocationService;

import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Treats a revoked token as no token: public pages and login still work with the old cookie,
 * everything else answers 401.
 */
@ApplicationScoped
public class RevokedTokenAugmentor implements SecurityIdentityAugmentor {

    @Inject
    TokenRevocationService tokenRevocationService;

    @Override
    public Uni<SecurityIdentity> augment(SecurityIdentity identity, AuthenticationRequestContext context) {
        if (!(identity.getPrincipal() instanceof JsonWebToken token)) {
            return Uni.createFrom().item(identity);
        }
        return context.runBlocking(() -> tokenRevocationService.isRevoked(token)
                ? QuarkusSecurityIdentity.builder().setAnonymous(true).build()
                : identity);
    }
}
