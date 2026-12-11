package com.capilo.auth;

import com.capilo.business.Business;
import com.capilo.business.BusinessAccess;
import com.capilo.common.ApiExceptions;
import com.capilo.common.PlatformClock;
import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;

/** Confirms the registration code and tells the login page about pending accounts (spec 002). */
@Path("/auth/verification")
public class EmailVerificationResource {

    static final String WRONG_FORMAT = "El código debe tener 6 dígitos.";
    static final String WRONG_CODE = "El código no es correcto.";
    static final String EXPIRED = "El código venció. Pide uno nuevo.";
    static final String TOO_MANY_ATTEMPTS = "Superaste los intentos permitidos. Pide un código nuevo.";

    public record ConfirmRequest(String email, String code) {
    }

    public record StatusRequest(String email, String password) {
    }

    public record StatusResponse(boolean pending) {
    }

    public record ResendRequest(String email) {
    }

    public record Message(String message) {
    }

    static final String RESEND_MESSAGE = "Si hay una cuenta pendiente con ese correo, te enviamos un código nuevo.";

    @Inject
    EmailVerificationService verification;

    /**
     * Implements data-model.md → Reglas derivadas → Confirmar. The code row is locked so parallel
     * attempts are counted one by one (research §4). Unknown emails get the same "wrong code"
     * answer, so the endpoint does not reveal which emails have an account.
     */
    @POST
    @Path("confirm")
    @Transactional(dontRollbackOn = ApiExceptions.InvalidInput.class)
    public Response confirm(ConfirmRequest request) {
        String code = normalize(request == null ? null : request.code());
        if (code.length() != 6 || !code.chars().allMatch(Character::isDigit)) {
            throw ApiExceptions.invalid("code", WRONG_FORMAT);
        }
        AppUser user = AppUser.findByEmail(request.email()).filter(u -> !u.emailVerified).orElse(null);
        EmailVerificationCode stored = user == null ? null
                : EmailVerificationCode.latestNotVoidedForUpdate(user.id).orElse(null);
        if (stored == null || stored.usedAt != null) {
            throw ApiExceptions.invalid("code", WRONG_CODE);
        }
        if (stored.failedAttempts >= EmailVerificationCode.MAX_FAILED_ATTEMPTS) {
            throw ApiExceptions.invalid("code", TOO_MANY_ATTEMPTS);
        }
        LocalDateTime now = PlatformClock.now();
        if (!stored.expiresAt.isAfter(now)) {
            throw ApiExceptions.invalid("code", EXPIRED);
        }
        if (!MessageDigest.isEqual(stored.code.getBytes(StandardCharsets.US_ASCII),
                code.getBytes(StandardCharsets.US_ASCII))) {
            stored.failedAttempts++;
            throw ApiExceptions.invalid("code",
                    stored.failedAttempts >= EmailVerificationCode.MAX_FAILED_ATTEMPTS ? TOO_MANY_ATTEMPTS : WRONG_CODE);
        }

        stored.usedAt = now;
        user.emailVerified = true;
        BusinessAccess.<BusinessAccess>find("userId", user.id).stream()
                .map(access -> Business.<Business>findById(access.businessId))
                .filter(business -> business != null)
                .forEach(business -> business.pendingVerification = false);
        return Response.noContent().build();
    }

    /**
     * Lets the login page show "Debes confirmar tu correo" (CA-04). Requires the right password,
     * so it reveals nothing the login itself does not (research §2).
     */
    @POST
    @Path("status")
    @Transactional
    public StatusResponse status(StatusRequest request) {
        AppUser user = request == null ? null : AppUser.findByEmail(request.email()).orElse(null);
        boolean pending = user != null && !user.emailVerified && !user.blocked
                && request.password() != null && BcryptUtil.matches(request.password(), user.passwordHash);
        if (!pending) {
            throw new jakarta.ws.rs.NotAuthorizedException("Bearer");
        }
        return new StatusResponse(true);
    }

    /**
     * Always answers 202 with the same message (research §5). Sends only to a pending account and at
     * most once every 60 seconds; the new code voids the previous one (RF-05, CA-06, CA-07).
     */
    @POST
    @Path("resend")
    @Transactional
    public Response resend(ResendRequest request) {
        AppUser user = request == null ? null : AppUser.findByEmail(request.email()).orElse(null);
        if (user != null && !user.emailVerified && !user.blocked && verification.canResend(user)) {
            verification.sendNewCode(user);
        }
        return Response.accepted(new Message(RESEND_MESSAGE)).build();
    }

    /** Ignores spaces and dashes the person may type (spec 002, Edge Cases). */
    static String normalize(String code) {
        return code == null ? "" : code.replaceAll("[\\s-]", "");
    }
}
