package com.capilo.auth;

import com.capilo.auth.VerificationCode.Channel;
import com.capilo.auth.VerificationCode.Purpose;
import com.capilo.common.ApiExceptions;
import com.capilo.common.PhoneMessenger;
import com.capilo.common.PlatformClock;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.Mailer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/**
 * Generates, stores, sends and checks 6-digit codes for the three purposes (spec 003, research §3).
 * The rules are those of spec 002, applied per account and purpose: 15 minutes, single use,
 * 5 failed attempts, one new code every 60 seconds and the new one voids the previous ones.
 */
@ApplicationScoped
public class VerificationCodeService {

    public static final Duration CODE_VALIDITY = Duration.ofMinutes(15);
    public static final Duration RESEND_WAIT = Duration.ofSeconds(60);

    static final String WRONG_FORMAT = "El código debe tener 6 dígitos.";
    static final String WRONG_CODE = "El código no es correcto.";
    static final String EXPIRED = "El código venció. Pide uno nuevo.";
    static final String TOO_MANY_ATTEMPTS = "Superaste los intentos permitidos. Pide un código nuevo.";

    private static final Logger LOG = Logger.getLogger(VerificationCodeService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    @Inject
    PhoneMessenger phoneMessenger;

    @Inject
    Mailer mailer;

    @ConfigProperty(name = "quarkus.mailer.mock", defaultValue = "false")
    boolean mockMailer;

    static String generateCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    /** True when no code of that purpose was sent yet, or the last one was sent at least 60 seconds ago. */
    public boolean canResend(AppUser user, Purpose purpose) {
        LocalDateTime now = PlatformClock.now();
        return VerificationCode.latestNotVoided(user.id, purpose)
                .map(last -> !last.sentAt.plus(RESEND_WAIT).isAfter(now))
                .orElse(true);
    }

    /**
     * Voids the previous codes of that purpose, stores a new one and sends it. Phone codes go by
     * WhatsApp (SMS on failure), or straight by SMS when {@code resend}; email codes by email. Must
     * run inside the caller's transaction: if the code cannot be sent, everything is rolled back.
     */
    public Channel issue(AppUser user, Purpose purpose, boolean resend) {
        LocalDateTime now = PlatformClock.now();
        VerificationCode.update("voidedAt = ?1 where userId = ?2 and purpose = ?3 and voidedAt is null",
                now, user.id, purpose);

        VerificationCode code = new VerificationCode();
        code.userId = user.id;
        code.purpose = purpose;
        code.code = generateCode();
        code.sentAt = now;
        code.expiresAt = now.plus(CODE_VALIDITY);
        code.channel = purpose == Purpose.EMAIL
                ? sendByEmail(user, code.code)
                : Channel.valueOf(phoneMessenger.send(user.phone, code.code, resend).name());
        code.persist();
        return code.channel;
    }

    /**
     * Checks a code typed by the person (spec 002 algorithm). The row is locked so parallel attempts
     * are counted one by one. {@code user} may be null (unknown phone): the answer is then the same
     * "wrong code", so the endpoint reveals nothing. The caller's transaction must not roll back on
     * {@link ApiExceptions.InvalidInput}, so failed attempts are saved.
     */
    public void check(AppUser user, Purpose purpose, String typedCode) {
        String code = typedCode == null ? "" : typedCode.replaceAll("[\\s-]", "");
        if (code.length() != 6 || !code.chars().allMatch(Character::isDigit)) {
            throw ApiExceptions.invalid("code", WRONG_FORMAT);
        }
        VerificationCode stored = user == null ? null
                : VerificationCode.latestNotVoidedForUpdate(user.id, purpose).orElse(null);
        if (stored == null || stored.usedAt != null) {
            throw ApiExceptions.invalid("code", WRONG_CODE);
        }
        if (stored.failedAttempts >= VerificationCode.MAX_FAILED_ATTEMPTS) {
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
                    stored.failedAttempts >= VerificationCode.MAX_FAILED_ATTEMPTS ? TOO_MANY_ATTEMPTS : WRONG_CODE);
        }
        stored.usedAt = now;
    }

    private Channel sendByEmail(AppUser user, String code) {
        try {
            mailer.send(Mail.withText(user.email, "Capilo: valida tu correo",
                    "Hola:\n\nTu código para validar tu correo en Capilo es: " + code + "\n\n"
                            + "Vence en 15 minutos. Si no lo pediste, ignora este correo.\n"));
        } catch (RuntimeException e) {
            LOG.errorf(e, "Could not send the email code to %s", user.email);
            throw new ApiExceptions.Unavailable("No pudimos enviar el código. Intenta de nuevo.");
        }
        if (mockMailer) {
            LOG.infof("[correo simulado] Código para %s: %s", user.email, code);
        }
        return Channel.EMAIL;
    }
}
