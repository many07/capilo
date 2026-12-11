package com.capilo.auth;

import com.capilo.common.ApiExceptions;
import com.capilo.common.PlatformClock;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.Mailer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/** Generates, stores and emails registration codes (spec 002, research §3, §5, §9). */
@ApplicationScoped
public class EmailVerificationService {

    public static final Duration CODE_VALIDITY = Duration.ofMinutes(15);
    public static final Duration RESEND_WAIT = Duration.ofSeconds(60);

    private static final Logger LOG = Logger.getLogger(EmailVerificationService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    @Inject
    Mailer mailer;

    @ConfigProperty(name = "quarkus.mailer.mock", defaultValue = "false")
    boolean mockMailer;

    static String generateCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    /** True when no code was sent yet or the last one was sent at least 60 seconds ago. */
    public boolean canResend(AppUser user) {
        LocalDateTime now = PlatformClock.now();
        return EmailVerificationCode.latestNotVoided(user.id)
                .map(last -> !last.sentAt.plus(RESEND_WAIT).isAfter(now))
                .orElse(true);
    }

    /**
     * Voids the previous codes of the account, stores a new one and emails it. Must run inside the
     * caller's transaction: if the email cannot be sent everything is rolled back.
     */
    public void sendNewCode(AppUser user) {
        LocalDateTime now = PlatformClock.now();
        EmailVerificationCode.update("voidedAt = ?1 where userId = ?2 and voidedAt is null", now, user.id);

        EmailVerificationCode code = new EmailVerificationCode();
        code.userId = user.id;
        code.code = generateCode();
        code.sentAt = now;
        code.expiresAt = now.plus(CODE_VALIDITY);
        code.persist();

        try {
            mailer.send(Mail.withText(user.email, "Capilo: tu código de verificación",
                    "Hola:\n\nTu código para activar tu cuenta de Capilo es: " + code.code + "\n\n"
                            + "Vence en 15 minutos. Si no creaste una cuenta, ignora este correo.\n"));
        } catch (RuntimeException e) {
            LOG.errorf(e, "Could not send the verification code to %s", user.email);
            throw new ApiExceptions.Unavailable("No pudimos enviar el código. Intenta de nuevo.");
        }
        if (mockMailer) {
            LOG.infof("[correo simulado] Código para %s: %s", user.email, code.code);
        }
    }
}
