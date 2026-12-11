package com.capilo.auth;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Runs on every authentication: the login itself and every request carrying the session cookie.
 * A blocked (or deleted) account fails authentication with 401, so blocking takes effect from the
 * next request even with an open session (RF-33, CA-37, research §3). Also exposes the user id.
 */
@ApplicationScoped
public class BlockedAccountAugmentor implements SecurityIdentityAugmentor {

    public static final String USER_ID = "capilo.userId";

    @Inject
    UserLookup userLookup;

    @Override
    public Uni<SecurityIdentity> augment(SecurityIdentity identity, AuthenticationRequestContext context) {
        if (identity.isAnonymous()) {
            return Uni.createFrom().item(identity);
        }
        return context.runBlocking(() -> {
            Long userId = userLookup.activeUserId(identity.getPrincipal().getName());
            if (userId == null) {
                throw new AuthenticationFailedException("Account blocked or missing");
            }
            return QuarkusSecurityIdentity.builder(identity).addAttribute(USER_ID, userId).build();
        });
    }
}
