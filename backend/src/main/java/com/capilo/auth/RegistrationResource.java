package com.capilo.auth;

import com.capilo.business.Business;
import com.capilo.business.BusinessAccess;
import com.capilo.business.SlugGenerator;
import com.capilo.common.ApiExceptions;
import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;

/**
 * Manager self-registration (RF-32): creates the account, the business and the access, all pending
 * until the emailed code is confirmed (spec 002, RF-01). A pending email can register again (RF-06).
 */
@Path("/auth/register")
public class RegistrationResource {

    private static final int MAX_BUSINESS_NAME = 120;

    public record RegisterRequest(String email, String password, String businessName) {
    }

    public record RegisterResponse(String email, boolean pending) {
    }

    @Inject
    EmailVerificationService verification;

    @POST
    @Transactional
    public Response register(RegisterRequest request) {
        if (request == null) {
            throw ApiExceptions.invalid("email", "Ingresa un correo válido.");
        }
        String email = Credentials.requireEmail(request.email());
        Credentials.requirePassword("password", request.password());
        String businessName = request.businessName() == null ? "" : request.businessName().trim();
        if (businessName.isEmpty() || businessName.length() > MAX_BUSINESS_NAME) {
            throw ApiExceptions.invalid("businessName", "Ingresa el nombre de tu negocio (máximo 120 caracteres).");
        }
        AppUser existing = AppUser.findByEmail(email).orElse(null);
        if (existing != null && existing.emailVerified) {
            throw ApiExceptions.rule("Ya existe una cuenta con ese correo.");
        }
        if (existing != null) {
            updatePending(existing, request.password(), businessName);
            if (verification.canResend(existing)) {
                verification.sendNewCode(existing);
            }
        } else {
            createPending(email, request.password(), businessName);
        }
        return Response.status(201).entity(new RegisterResponse(email, true)).build();
    }

    private void createPending(String email, String password, String businessName) {
        AppUser manager = new AppUser();
        manager.email = email;
        manager.passwordHash = BcryptUtil.bcryptHash(password);
        manager.role = AppUser.ROLE_MANAGER;
        manager.emailVerified = false;
        manager.persist();

        Business business = new Business();
        business.name = businessName;
        business.slug = SlugGenerator.uniqueSlug(businessName);
        business.pendingVerification = true;
        business.persist();

        BusinessAccess access = new BusinessAccess();
        access.businessId = business.id;
        access.userId = manager.id;
        access.persist();

        verification.sendNewCode(manager);
    }

    /** Re-registration of an unconfirmed email: the newest data wins (clarification 2026-12-06). */
    private void updatePending(AppUser manager, String password, String businessName) {
        manager.passwordHash = BcryptUtil.bcryptHash(password);
        BusinessAccess.<BusinessAccess>find("userId", manager.id).stream()
                .map(access -> Business.<Business>findById(access.businessId))
                .filter(business -> business != null && business.pendingVerification)
                .filter(business -> !business.name.equals(businessName))
                .forEach(business -> {
                    business.name = businessName;
                    business.slug = SlugGenerator.uniqueSlug(businessName);
                });
    }
}
