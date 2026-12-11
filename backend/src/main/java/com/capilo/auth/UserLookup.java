package com.capilo.auth;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;

/** Database lookup usable from security code that runs outside a request context. */
@ApplicationScoped
public class UserLookup {

    /**
     * Returns the user id when the account exists, is not blocked and has confirmed its email
     * (spec 002, research §1); otherwise null, which makes authentication fail with 401.
     */
    @ActivateRequestContext
    public Long activeUserId(String email) {
        return AppUser.findByEmail(email)
                .filter(user -> !user.blocked && user.emailVerified)
                .map(user -> user.id)
                .orElse(null);
    }
}
