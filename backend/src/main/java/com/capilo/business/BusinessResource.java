package com.capilo.business;

import com.capilo.common.ApiExceptions;
import com.capilo.schedule.AvailabilityService;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;

/** The business being managed and its hourly quota (contracts/rest-api.md → Gestor; HU5). */
@Path("/businesses/{businessId}")
public class BusinessResource {

    private static final String INVALID_QUOTA = "El cupo debe ser un número entero mayor que cero.";

    public record BusinessView(Long id, String name, String slug, int hourlyQuota) {
        static BusinessView of(Business b) {
            return new BusinessView(b.id, b.name, b.slug, b.hourlyQuota);
        }
    }

    @Inject
    BusinessAccessGuard guard;

    @Inject
    AvailabilityService availability;

    @GET
    public BusinessView get(@PathParam("businessId") Long businessId) {
        return BusinessView.of(guard.requireAccess(businessId));
    }

    /**
     * Sets Business.hourly_quota (RF-14, CA-15). Read as raw JSON so that decimals such as 1.5
     * are rejected instead of being silently truncated.
     */
    @PUT
    @Path("quota")
    @Transactional
    public BusinessView updateQuota(@PathParam("businessId") Long businessId, JsonNode body) {
        guard.requireAccess(businessId);
        JsonNode value = body == null ? null : body.get("hourlyQuota");
        if (value == null || !value.isIntegralNumber() || !value.canConvertToInt() || value.intValue() <= 0) {
            throw ApiExceptions.invalid("hourlyQuota", INVALID_QUOTA);
        }
        Business business = availability.lockBusiness(businessId);
        business.hourlyQuota = value.intValue();
        return BusinessView.of(business);
    }
}
