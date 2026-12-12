package com.capilo.catalog;

import com.capilo.business.BusinessAccessGuard;
import com.capilo.common.ApiExceptions;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.util.List;

/** Services of a business: create, edit, activate/deactivate; never delete (RF-19, RF-20, RF-35; spec 003 RF-17). */
@Path("/businesses/{businessId}/services")
public class ServiceResource {

    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    public record ServiceRequest(String name, Integer durationMinutes, BigDecimal price, Boolean active) {
    }

    public record ServiceView(Long id, String name, int durationMinutes, BigDecimal price, boolean active) {
        static ServiceView of(ServiceOffering s) {
            return new ServiceView(s.id, s.name, s.durationMinutes, s.price, s.active);
        }
    }

    @Inject
    BusinessAccessGuard guard;

    @GET
    public List<ServiceView> list(@PathParam("businessId") Long businessId) {
        guard.requireAccess(businessId);
        return ServiceOffering.<ServiceOffering>list("businessId = ?1 order by active desc, name", businessId)
                .stream().map(ServiceView::of).toList();
    }

    @POST
    @Transactional
    public Response create(@PathParam("businessId") Long businessId, ServiceRequest request) {
        guard.requireAccess(businessId);
        ServiceOffering service = new ServiceOffering();
        service.businessId = businessId;
        apply(service, request);
        service.active = true;
        service.persist();
        return Response.status(201).entity(ServiceView.of(service)).build();
    }

    @PUT
    @Path("{serviceId}")
    @Transactional
    public ServiceView update(@PathParam("businessId") Long businessId, @PathParam("serviceId") Long serviceId,
                              ServiceRequest request) {
        guard.requireAccess(businessId);
        ServiceOffering service = ServiceOffering.findById(serviceId);
        if (service == null || !service.businessId.equals(businessId)) {
            throw ApiExceptions.notFound("El servicio no existe en este negocio.");
        }
        apply(service, request);
        if (request.active() != null) {
            service.active = request.active();
        }
        return ServiceView.of(service);
    }

    /** Validation per data-model.md → ServiceOffering; the price is optional (spec 003, RF-17). */
    private static void apply(ServiceOffering service, ServiceRequest request) {
        if (request == null) {
            throw ApiExceptions.invalid("name", "Ingresa el nombre del servicio (máximo 120 caracteres).");
        }
        service.name = requireName("name", request.name());
        service.durationMinutes = requireDuration("durationMinutes", request.durationMinutes());
        service.price = checkPrice("price", request.price());
    }

    public static String requireName(String field, String raw) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty() || name.length() > 120) {
            throw ApiExceptions.invalid(field, "Ingresa el nombre del servicio (máximo 120 caracteres).");
        }
        return name;
    }

    public static int requireDuration(String field, Integer minutes) {
        if (minutes == null || minutes <= 0) {
            throw ApiExceptions.invalid(field, "La duración debe ser un número de minutos mayor que cero.");
        }
        return minutes;
    }

    /** Null stays null ("Precio a consultar"); otherwise zero or more with at most two decimals. */
    public static BigDecimal checkPrice(String field, BigDecimal price) {
        if (price != null && (price.signum() < 0 || price.compareTo(MAX_PRICE) > 0 || price.scale() > 2)) {
            throw ApiExceptions.invalid(field, "El precio debe ser cero o mayor, con máximo dos decimales.");
        }
        return price;
    }
}
