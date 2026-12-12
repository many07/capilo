package com.capilo.auth;

import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.IdentityProvider;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TrustedAuthenticationRequest;
import io.quarkus.security.identity.request.UsernamePasswordAuthenticationRequest;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Login with the phone or the username (spec 004, RF-06, research §1). The principal is always the
 * phone, so BlockedAccountAugmentor keeps rejecting blocked and pending accounts on every request.
 */
public final class AccountIdentityProvider {

    private AccountIdentityProvider() {
    }

    static SecurityIdentity identity(UserLookup.LoginAccount account) {
        return QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal(account.phone()))
                .addRole(account.role())
                .build();
    }

    /** The login form: "Teléfono o usuario" plus the password. */
    @ApplicationScoped
    public static class Login implements IdentityProvider<UsernamePasswordAuthenticationRequest> {

        @Inject
        UserLookup lookup;

        @Override
        public Class<UsernamePasswordAuthenticationRequest> getRequestType() {
            return UsernamePasswordAuthenticationRequest.class;
        }

        @Override
        public Uni<SecurityIdentity> authenticate(UsernamePasswordAuthenticationRequest request,
                                                  AuthenticationRequestContext context) {
            return context.runBlocking(() -> {
                UserLookup.LoginAccount account = lookup.byLogin(request.getUsername());
                char[] password = request.getPassword().getPassword();
                if (account == null || !BcryptUtil.matches(new String(password), account.passwordHash())) {
                    throw new AuthenticationFailedException();
                }
                return identity(account);
            });
        }
    }

    /** Every later request: the session cookie carries the phone. */
    @ApplicationScoped
    public static class Session implements IdentityProvider<TrustedAuthenticationRequest> {

        @Inject
        UserLookup lookup;

        @Override
        public Class<TrustedAuthenticationRequest> getRequestType() {
            return TrustedAuthenticationRequest.class;
        }

        @Override
        public Uni<SecurityIdentity> authenticate(TrustedAuthenticationRequest request,
                                                  AuthenticationRequestContext context) {
            return context.runBlocking(() -> {
                UserLookup.LoginAccount account = lookup.byPhone(request.getPrincipal());
                if (account == null) {
                    throw new AuthenticationFailedException();
                }
                return identity(account);
            });
        }
    }
}
