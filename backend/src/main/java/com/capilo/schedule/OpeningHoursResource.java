package com.capilo.schedule;

import com.capilo.business.BusinessAccessGuard;
import com.capilo.common.ApiExceptions;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Response;
import java.time.LocalTime;
import java.util.List;

/** Weekly opening ranges of a business (HU2: RF-04, RF-05, RF-06). */
@Path("/businesses/{businessId}/opening-hours")
public class OpeningHoursResource {

    public record RangeRequest(Integer dayOfWeek, LocalTime opensAt, LocalTime closesAt) {
    }

    public record RangeView(Long id, int dayOfWeek, LocalTime opensAt, LocalTime closesAt) {
        static RangeView of(OpeningHours r) {
            return new RangeView(r.id, r.dayOfWeek, r.opensAt, r.closesAt);
        }
    }

    @Inject
    BusinessAccessGuard guard;

    @Inject
    AvailabilityService availability;

    @GET
    public List<RangeView> list(@PathParam("businessId") Long businessId) {
        guard.requireAccess(businessId);
        return OpeningHours.<OpeningHours>list("businessId = ?1 order by dayOfWeek, opensAt", businessId)
                .stream().map(RangeView::of).toList();
    }

    @POST
    @Transactional
    public Response create(@PathParam("businessId") Long businessId, RangeRequest request) {
        guard.requireAccess(businessId);
        availability.lockBusiness(businessId);
        OpeningHours range = new OpeningHours();
        range.businessId = businessId;
        apply(range, request);
        range.persist();
        return Response.status(201).entity(RangeView.of(range)).build();
    }

    @PUT
    @Path("{rangeId}")
    @Transactional
    public RangeView update(@PathParam("businessId") Long businessId, @PathParam("rangeId") Long rangeId,
                            RangeRequest request) {
        guard.requireAccess(businessId);
        availability.lockBusiness(businessId);
        OpeningHours range = find(businessId, rangeId);
        apply(range, request);
        return RangeView.of(range);
    }

    @DELETE
    @Path("{rangeId}")
    @Transactional
    public Response delete(@PathParam("businessId") Long businessId, @PathParam("rangeId") Long rangeId) {
        guard.requireAccess(businessId);
        find(businessId, rangeId).delete();
        return Response.noContent().build();
    }

    private static OpeningHours find(Long businessId, Long rangeId) {
        OpeningHours range = OpeningHours.findById(rangeId);
        if (range == null || !range.businessId.equals(businessId)) {
            throw ApiExceptions.notFound("El horario no existe en este negocio.");
        }
        return range;
    }

    /** Validation per data-model.md → OpeningHours; touching ranges are allowed. */
    private static void apply(OpeningHours range, RangeRequest request) {
        if (request == null || request.dayOfWeek() == null || request.dayOfWeek() < 1 || request.dayOfWeek() > 7) {
            throw ApiExceptions.invalid("dayOfWeek", "Elige un día de la semana.");
        }
        if (request.opensAt() == null) {
            throw ApiExceptions.invalid("opensAt", "Ingresa la hora de apertura.");
        }
        if (request.closesAt() == null) {
            throw ApiExceptions.invalid("closesAt", "Ingresa la hora de cierre.");
        }
        if (!request.closesAt().isAfter(request.opensAt())) {
            throw ApiExceptions.invalid("closesAt", "La hora de cierre debe ser posterior a la de apertura.");
        }
        boolean overlaps = OpeningHours.forDay(range.businessId, request.dayOfWeek()).stream()
                .filter(other -> !other.id.equals(range.id))
                .anyMatch(other -> request.opensAt().isBefore(other.closesAt) && other.opensAt.isBefore(request.closesAt()));
        if (overlaps) {
            throw ApiExceptions.invalid("opensAt", "Los rangos se solapan. Ajusta las horas para que no coincidan con otro rango del mismo día.");
        }
        range.dayOfWeek = request.dayOfWeek().shortValue();
        range.opensAt = request.opensAt();
        range.closesAt = request.closesAt();
    }
}
