package com.capilo.auth;

import com.capilo.auth.VerificationCode.Purpose;
import com.capilo.common.ApiExceptions;
import io.quarkus.security.Authenticated;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;

/** Optional email validation from "Mi perfil" (spec 003, US4, RF-11). It never blocks anything. */
@Path("/me/email-verification")
@Authenticated
public class EmailVerificationResource {

    public record ConfirmRequest(String code) {
    }

    public record Message(String message) {
    }

    @Inject
    SecurityIdentity identity;

    @Inject
    VerificationCodeService codes;

    /** Sends an EMAIL code: 409 if already validated, 429 within 60 seconds of the previous one. */
    @POST
    @Transactional
    public Response send() {
        AppUser user = currentUser();
        if (user.emailVerified) {
            throw ApiExceptions.rule("Tu correo ya está validado.");
        }
        if (!codes.canResend(user, Purpose.EMAIL)) {
            throw new ApiExceptions.TooSoon("Espera un momento antes de pedir otro código.");
        }
        codes.issue(user, Purpose.EMAIL, false);
        return Response.accepted(new Message("Te enviamos un código a " + user.email + ".")).build();
    }

    @POST
    @Path("confirm")
    @Transactional(dontRollbackOn = ApiExceptions.InvalidInput.class)
    public Response confirm(ConfirmRequest request) {
        AppUser user = currentUser();
        codes.check(user.emailVerified ? null : user, Purpose.EMAIL, request == null ? null : request.code());
        user.emailVerified = true;
        return Response.noContent().build();
    }

    private AppUser currentUser() {
        Long userId = identity.getAttribute(BlockedAccountAugmentor.USER_ID);
        return AppUser.findById(userId);
    }
}
