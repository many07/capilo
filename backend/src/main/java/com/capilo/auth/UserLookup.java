package com.capilo.auth;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;

/** Database lookups usable from security code that runs outside a request context. */
@ApplicationScoped
public class UserLookup {

    /** What the identity provider needs from an account; the hash never leaves the server. */
    public record LoginAccount(String phone, String passwordHash, String role) {
    }

    /**
     * Returns the user id when the account exists, is not blocked and has confirmed its phone
     * (spec 003, research §2); otherwise null, which makes authentication fail with 401.
     */
    @ActivateRequestContext
    public Long activeUserId(String phone) {
        return AppUser.findByPhone(phone)
                .filter(user -> !user.blocked && user.phoneVerified)
                .map(user -> user.id)
                .orElse(null);
    }

    /**
     * Finds the account for a phone or a username, active or not (spec 004, research §1). Pending
     * and blocked accounts are returned too: BlockedAccountAugmentor rejects them afterwards.
     */
    @ActivateRequestContext
    public LoginAccount byLogin(String login) {
        return AppUser.findByLogin(login)
                .map(user -> new LoginAccount(user.phone, user.passwordHash, user.role))
                .orElse(null);
    }

    /** Same as {@link #byLogin}, for the phone stored in the session cookie. */
    @ActivateRequestContext
    public LoginAccount byPhone(String phone) {
        return AppUser.findByPhone(phone)
                .map(user -> new LoginAccount(user.phone, user.passwordHash, user.role))
                .orElse(null);
    }
}
