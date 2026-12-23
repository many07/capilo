package com.capilo.schedule;

import com.capilo.business.Business;
import com.capilo.business.BusinessAccessGuard;
import com.capilo.catalog.ServiceOffering;
import com.capilo.common.ApiExceptions;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import java.time.LocalDate;

/** Available start times for the manual booking form (HU6, RF-18). */
@Path("/businesses/{businessId}/availability")
public class ManagerAvailabilityResource {

    @Inject
    BusinessAccessGuard guard;

    @Inject
    AvailabilityService availability;

    @GET
    public SlotsView get(@PathParam("businessId") Long businessId, @QueryParam("serviceId") Long serviceId,
                         @QueryParam("date") LocalDate date) {
        Business business = guard.requireAccess(businessId);
        // No serviceId: a booking without a service, 60 minutes (spec 008, RF-10)
        ServiceOffering service = serviceId == null ? null : ServiceOffering.findById(serviceId);
        if (serviceId != null && (service == null || !service.businessId.equals(businessId) || !service.active)) {
            throw ApiExceptions.invalid("serviceId", "Selecciona un servicio del negocio que estás gestionando.");
        }
        if (date == null) {
            throw ApiExceptions.invalid("date", "Elige una fecha.");
        }
        return SlotsView.of(date, availability.availableStarts(business, service, date));
    }
}
