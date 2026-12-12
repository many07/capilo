package com.capilo.business;

import com.capilo.auth.AppUser;
import com.capilo.auth.Credentials;
import com.capilo.catalog.ServiceOffering;
import com.capilo.common.ApiExceptions;
import com.capilo.schedule.OpeningHours;
import io.quarkus.security.Authenticated;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;

/**
 * An active account adds a business with only its name, address and RNC (spec 004, US3). It always
 * gets the 11 default services, which the manager edits later in Servicios (research §4), and opens
 * every day from 9:00 to 18:00, which the manager edits in Horarios (spec 005). The creator gets
 * access to it automatically; email validation is never required (spec 003, RF-09).
 */
@Path("/businesses")
@Authenticated
public class BusinessCreationResource {

    private static final int MAX_NAME = 120;
    private static final int MAX_ADDRESS = 200;

    /** Any other property in the body, such as a service list, is ignored. */
    public record CreateBusinessRequest(String name, String address, String rnc) {
    }

    public record CreatedBusiness(Long id, String name, String slug) {
    }

    @Inject
    BusinessAccessGuard guard;

    @Inject
    SecurityIdentity identity;

    /** Creates the business, its default services and schedule and the creator's access, or nothing. */
    @POST
    @Transactional
    public Response create(CreateBusinessRequest request) {
        Long userId = guard.currentUserId();
        if (!identity.hasRole(AppUser.ROLE_MANAGER)) {
            throw new ApiExceptions.AccessDenied();
        }
        if (request == null) {
            throw ApiExceptions.invalid("name", "Ingresa el nombre del negocio (máximo 120 caracteres).");
        }
        String name = trimmed(request.name());
        if (name.isEmpty() || name.length() > MAX_NAME) {
            throw ApiExceptions.invalid("name", "Ingresa el nombre del negocio (máximo 120 caracteres).");
        }
        String address = trimmed(request.address());
        if (address.isEmpty() || address.length() > MAX_ADDRESS) {
            throw ApiExceptions.invalid("address", "Ingresa la dirección del negocio (máximo 200 caracteres).");
        }
        String rnc = Credentials.normalizeRnc(request.rnc());

        Business business = new Business();
        business.name = name;
        business.address = address;
        business.rnc = rnc;
        business.slug = SlugGenerator.uniqueSlug(name);
        business.persist();

        // Without price and active (spec 004, RF-09)
        for (DefaultServices.DefaultService preset : DefaultServices.LIST) {
            ServiceOffering service = new ServiceOffering();
            service.businessId = business.id;
            service.name = preset.name();
            service.durationMinutes = preset.durationMinutes();
            service.active = true;
            service.persist();
        }

        // Ordinary ranges, the same as typed in Horarios (spec 005, RF-01 to RF-03)
        for (int day = DefaultOpeningHours.FIRST_DAY; day <= DefaultOpeningHours.LAST_DAY; day++) {
            OpeningHours range = new OpeningHours();
            range.businessId = business.id;
            range.dayOfWeek = (short) day;
            range.opensAt = DefaultOpeningHours.OPENS;
            range.closesAt = DefaultOpeningHours.CLOSES;
            range.persist();
        }

        BusinessAccess access = new BusinessAccess();
        access.businessId = business.id;
        access.userId = userId;
        access.persist();

        return Response.status(201).entity(new CreatedBusiness(business.id, business.name, business.slug)).build();
    }

    private static String trimmed(String value) {
        return value == null ? "" : value.trim();
    }
}
