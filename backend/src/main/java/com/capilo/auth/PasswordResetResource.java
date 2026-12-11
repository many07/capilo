package com.capilo.auth;

import com.capilo.common.ApiExceptions;
import com.capilo.common.PlatformClock;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.Mailer;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/** Password reset by email link (RF-36, research §8). */
@Path("/auth/password-reset")
public class PasswordResetResource {

    private static final Logger LOG = Logger.getLogger(PasswordResetResource.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String GENERIC_MESSAGE =
            "Si el correo está registrado, te enviamos un enlace para crear una contraseña nueva. Revisa tu bandeja de entrada.";

    public record ResetRequest(String email) {
    }

    public record ConfirmRequest(String token, String newPassword) {
    }

    public record Message(String message) {
    }

    @Inject
    Mailer mailer;

    @ConfigProperty(name = "capilo.public-url")
    String publicUrl;

    @ConfigProperty(name = "quarkus.mailer.mock", defaultValue = "false")
    boolean mockMailer;

    /** Always answers the same, whether or not the account exists (CA-43). */
    @POST
    @Transactional
    public Response request(ResetRequest request) {
        Optional<AppUser> user = request == null ? Optional.empty() : AppUser.findByEmail(request.email());
        // Unconfirmed accounts get no link, with the same generic answer (spec 002, RF-03)
        user.filter(u -> u.emailVerified).ifPresent(this::sendLink);
        return Response.accepted(new Message(GENERIC_MESSAGE)).build();
    }

    @POST
    @Path("confirm")
    @Transactional
    public Response confirm(ConfirmRequest request) {
        String token = request == null ? null : request.token();
        Credentials.requirePassword("newPassword", request == null ? null : request.newPassword());
        LocalDateTime now = PlatformClock.now();
        PasswordResetToken reset = token == null ? null
                : PasswordResetToken.<PasswordResetToken>find("tokenHash", sha256(token)).firstResult();
        if (reset == null || reset.usedAt != null || !reset.expiresAt.isAfter(now)) {
            throw ApiExceptions.invalid("token", "El enlace venció o ya se usó. Pide uno nuevo.");
        }
        AppUser user = AppUser.findById(reset.userId);
        user.passwordHash = BcryptUtil.bcryptHash(request.newPassword());
        reset.usedAt = now;
        return Response.noContent().build();
    }

    private void sendLink(AppUser user) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        PasswordResetToken reset = new PasswordResetToken();
        reset.userId = user.id;
        reset.tokenHash = sha256(token);
        reset.expiresAt = PlatformClock.now().plusHours(1);
        reset.persist();

        String link = publicUrl + "/nueva-contrasena?token=" + token;
        mailer.send(Mail.withText(user.email, "Capilo: crea una contraseña nueva",
                "Hola:\n\nRecibimos una solicitud para cambiar la contraseña de tu cuenta de Capilo.\n"
                        + "Abre este enlace para crear una contraseña nueva (vence en 1 hora y sirve una sola vez):\n\n"
                        + link + "\n\nSi no fuiste tú, ignora este correo.\n"));
        if (mockMailer) {
            LOG.infof("[correo simulado] Enlace para %s: %s", user.email, link);
        }
    }

    static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
