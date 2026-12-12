package com.capilo.auth;

import com.capilo.auth.VerificationCode.Purpose;
import com.capilo.common.ApiExceptions;
import com.capilo.common.PlatformClock;
import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;
import java.time.LocalDateTime;

/** Password reset with a code sent to the phone (spec 003, RF-12, research §4). */
@Path("/auth/password-reset")
public class PasswordResetResource {

    static final String GENERIC_MESSAGE = "Si hay una cuenta con ese teléfono, te enviamos un código.";

    public record ResetRequest(String phone) {
    }

    public record ConfirmRequest(String phone, String code, String newPassword) {
    }

    public record Message(String message) {
    }

    @Inject
    VerificationCodeService codes;

    /**
     * Always answers the same, whether or not the account exists. Sends a code only to active,
     * unblocked accounts, at most every 60 seconds: the first by WhatsApp, a new one while the
     * previous is still valid by SMS (research §1).
     */
    @POST
    @Transactional
    public Response request(ResetRequest request) {
        AppUser user = request == null ? null : AppUser.findByPhone(request.phone()).orElse(null);
        if (user != null && user.phoneVerified && !user.blocked && codes.canResend(user, Purpose.PASSWORD_RESET)) {
            LocalDateTime now = PlatformClock.now();
            boolean resend = VerificationCode.latestNotVoided(user.id, Purpose.PASSWORD_RESET)
                    .filter(c -> c.usedAt == null && c.expiresAt.isAfter(now))
                    .isPresent();
            codes.issue(user, Purpose.PASSWORD_RESET, resend);
        }
        return Response.accepted(new Message(GENERIC_MESSAGE)).build();
    }

    @POST
    @Path("confirm")
    @Transactional(dontRollbackOn = ApiExceptions.InvalidInput.class)
    public Response confirm(ConfirmRequest request) {
        Credentials.requirePassword("newPassword", request == null ? null : request.newPassword());
        AppUser user = AppUser.findByPhone(request.phone())
                .filter(u -> u.phoneVerified && !u.blocked)
                .orElse(null);
        codes.check(user, Purpose.PASSWORD_RESET, request.code());
        user.passwordHash = BcryptUtil.bcryptHash(request.newPassword());
        VerificationCode.update("voidedAt = ?1 where userId = ?2 and purpose = ?3 and voidedAt is null",
                PlatformClock.now(), user.id, Purpose.PASSWORD_RESET);
        return Response.noContent().build();
    }
}
