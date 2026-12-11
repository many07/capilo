package com.capilo.business;

import com.capilo.auth.AppUser;
import com.capilo.auth.BlockedAccountAugmentor;
import com.capilo.common.ApiExceptions;
import io.quarkus.security.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;

/**
 * Checks, against the database on every call, that the caller is a manager with current access
 * to the business (RF-27, RN-02). Blocked accounts never get here (BlockedAccountAugmentor).
 */
@RequestScoped
public class BusinessAccessGuard {

    @Inject
    SecurityIdentity identity;

    public Long currentUserId() {
        if (identity.isAnonymous()) {
            throw new UnauthorizedException();
        }
        return identity.getAttribute(BlockedAccountAugmentor.USER_ID);
    }

    /** Returns the business when the caller may manage it; otherwise 401 or 403. */
    public Business requireAccess(Long businessId) {
        Long userId = currentUserId();
        if (!identity.hasRole(AppUser.ROLE_MANAGER) || !BusinessAccess.exists(businessId, userId)) {
            throw new ApiExceptions.AccessDenied();
        }
        Business business = Business.findById(businessId);
        if (business == null) {
            throw new ApiExceptions.AccessDenied();
        }
        return business;
    }
}
