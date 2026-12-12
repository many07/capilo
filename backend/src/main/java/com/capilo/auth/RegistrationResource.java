package com.capilo.auth;

import com.capilo.auth.VerificationCode.Channel;
import com.capilo.auth.VerificationCode.Purpose;
import com.capilo.common.ApiExceptions;
import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;

/**
 * Account registration (spec 003, RF-01 to RF-04, RF-07): creates only the account, pending until
 * the code sent to the phone is confirmed. No business is created here.
 */
@Path("/auth/register")
public class RegistrationResource {

    public record RegisterRequest(String username, String fullName, String phone, String email, String documentType,
                                  String documentNumber, String password) {
    }

    public record RegisterResponse(String phone, Channel channel, boolean pending) {
    }

    @Inject
    VerificationCodeService codes;

    @POST
    @Transactional
    public Response register(RegisterRequest request) {
        if (request == null) {
            throw ApiExceptions.invalid("fullName", "Escribe tu nombre completo.");
        }
        String username = Credentials.requireUsername(request.username());
        String fullName = Credentials.requireFullName(request.fullName());
        String phone = Credentials.requirePhone(request.phone());
        String email = Credentials.requireEmail(request.email());
        AppUser.DocumentType documentType = Credentials.requireDocumentType(request.documentType());
        String documentNumber = Credentials.requireDocument(documentType, request.documentNumber());
        Credentials.requirePassword("password", request.password());

        AppUser account = AppUser.<AppUser>find("phone", phone).firstResult();
        if (account != null && account.phoneVerified) {
            throw ApiExceptions.taken("phone", "Ya existe una cuenta con ese teléfono.");
        }
        if (AppUser.count("email = ?1 and phoneVerified = true", email) > 0) {
            throw ApiExceptions.taken("email", "Ya existe una cuenta con ese correo.");
        }
        if (AppUser.count("documentType = ?1 and documentNumber = ?2 and phoneVerified = true",
                documentType, documentNumber) > 0) {
            throw ApiExceptions.taken("documentNumber", "Ya existe una cuenta con ese documento.");
        }
        // Unique among all accounts, active or pending; the pending account being replaced does not count
        Long ownId = account == null ? null : account.id;
        if (AppUser.findByUsername(username).filter(other -> !other.id.equals(ownId)).isPresent()) {
            throw ApiExceptions.taken("username", Credentials.USERNAME_TAKEN);
        }

        boolean again = account != null;
        if (!again) {
            account = new AppUser();
            account.phone = phone;
            account.role = AppUser.ROLE_MANAGER;
        }
        // Re-registering a pending phone: the newest data wins (RF-07)
        account.username = username;
        account.fullName = fullName;
        account.email = email;
        account.documentType = documentType;
        account.documentNumber = documentNumber;
        account.passwordHash = BcryptUtil.bcryptHash(request.password());
        account.persist();

        Channel channel;
        if (!again) {
            channel = codes.issue(account, Purpose.PHONE, false);
        } else if (codes.canResend(account, Purpose.PHONE)) {
            channel = codes.issue(account, Purpose.PHONE, true);
        } else {
            channel = VerificationCode.latestNotVoided(account.id, Purpose.PHONE).map(c -> c.channel).orElse(Channel.SMS);
        }
        return Response.status(201).entity(new RegisterResponse(phone, channel, true)).build();
    }
}
