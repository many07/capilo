package com.capilo.auth;

import com.capilo.common.ApiExceptions;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

/**
 * Availability checks of registration steps 1 and 2 (spec 004, RF-02, research §2). Each answers
 * 204 when free, 400 with the format message, or 409 with the field already in use. Nothing is
 * stored: the account is only created at step 3.
 */
@Path("/auth/register")
public class AvailabilityResource {

    public record IdentityRequest(String email, String documentType, String documentNumber) {
    }

    public record UsernameRequest(String username) {
    }

    /** Step 1: email and document must not belong to an active account. */
    @POST
    @Path("check-identity")
    @Transactional
    public void checkIdentity(IdentityRequest request) {
        if (request == null) {
            throw ApiExceptions.invalid("email", "Ingresa un correo válido.");
        }
        String email = Credentials.requireEmail(request.email());
        AppUser.DocumentType type = Credentials.requireDocumentType(request.documentType());
        String number = Credentials.requireDocument(type, request.documentNumber());
        if (AppUser.count("email = ?1 and phoneVerified = true", email) > 0) {
            throw ApiExceptions.taken("email", "Ya existe una cuenta con ese correo.");
        }
        if (AppUser.count("documentType = ?1 and documentNumber = ?2 and phoneVerified = true", type, number) > 0) {
            throw ApiExceptions.taken("documentNumber", "Ya existe una cuenta con ese documento.");
        }
    }

    /** Step 2: the username must not belong to any account, active or pending (research §3). */
    @POST
    @Path("check-username")
    @Transactional
    public void checkUsername(UsernameRequest request) {
        String username = Credentials.requireUsername(request == null ? null : request.username());
        if (AppUser.findByUsername(username).isPresent()) {
            throw ApiExceptions.taken("username", Credentials.USERNAME_TAKEN);
        }
    }
}
