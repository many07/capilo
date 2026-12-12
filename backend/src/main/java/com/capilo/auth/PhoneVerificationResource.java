package com.capilo.auth;

import com.capilo.auth.VerificationCode.Purpose;
import com.capilo.common.ApiExceptions;
import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;

/** Confirms the phone of a new account, resends its code and tells the login page about pending accounts. */
@Path("/auth/verification")
public class PhoneVerificationResource {

    static final String RESEND_MESSAGE =
            "Si hay una cuenta pendiente con ese teléfono, te enviamos un código nuevo por SMS.";

    public record ConfirmRequest(String phone, String code) {
    }

    public record PhoneRequest(String phone) {
    }

    public record StatusRequest(String login, String password) {
    }

    public record StatusResponse(boolean pending, String phone) {
    }

    public record Message(String message) {
    }

    @Inject
    VerificationCodeService codes;

    /**
     * Activates the account (RF-04). Unknown phones get the same "wrong code" answer. Enforces
     * research §5: if an active account already has this email or document the answer is 409;
     * otherwise other pending accounts with the same email or document are removed. The username
     * needs no check: no other account can have it (spec 004, research §3).
     */
    @POST
    @Path("confirm")
    @Transactional(dontRollbackOn = ApiExceptions.InvalidInput.class)
    public Response confirm(ConfirmRequest request) {
        AppUser user = request == null ? null
                : AppUser.findByPhone(request.phone()).filter(u -> !u.phoneVerified).orElse(null);
        codes.check(user, Purpose.PHONE, request == null ? null : request.code());

        if (AppUser.count("email = ?1 and phoneVerified = true", user.email) > 0) {
            throw ApiExceptions.taken("email", "Ya existe una cuenta con ese correo.");
        }
        if (AppUser.count("documentType = ?1 and documentNumber = ?2 and phoneVerified = true",
                user.documentType, user.documentNumber) > 0) {
            throw ApiExceptions.taken("documentNumber", "Ya existe una cuenta con ese documento.");
        }
        AppUser.delete("phoneVerified = false and id <> ?1 and (email = ?2 or "
                        + "(documentType = ?3 and documentNumber = ?4))",
                user.id, user.email, user.documentType, user.documentNumber);
        user.phoneVerified = true;
        return Response.noContent().build();
    }

    /** Always 202 with the same message; sends by SMS only to a pending account, at most every 60 s. */
    @POST
    @Path("resend")
    @Transactional
    public Response resend(PhoneRequest request) {
        AppUser user = request == null ? null : AppUser.findByPhone(request.phone()).orElse(null);
        if (user != null && !user.phoneVerified && !user.blocked && codes.canResend(user, Purpose.PHONE)) {
            codes.issue(user, Purpose.PHONE, true);
        }
        return Response.accepted(new Message(RESEND_MESSAGE)).build();
    }

    /**
     * Lets the login page show "Debes confirmar tu teléfono" (spec 004, CA-14). Accepts the phone or
     * the username and returns the phone the code goes to. Requires the right password, so it
     * reveals nothing the person does not already know (research §6).
     */
    @POST
    @Path("status")
    @Transactional
    public StatusResponse status(StatusRequest request) {
        AppUser user = request == null ? null : AppUser.findByLogin(request.login()).orElse(null);
        boolean pending = user != null && !user.phoneVerified && !user.blocked
                && request.password() != null && BcryptUtil.matches(request.password(), user.passwordHash);
        if (!pending) {
            throw new NotAuthorizedException("Bearer");
        }
        return new StatusResponse(true, user.phone);
    }
}
