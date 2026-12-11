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
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Intervals in which the business takes no bookings (HU3: RF-07, RF-09). */
@Path("/businesses/{businessId}/blocks")
public class AvailabilityBlockResource {

    private static final int MAX_REASON = 200;

    public record BlockRequest(LocalDateTime startsAt, LocalDateTime endsAt, String reason) {
    }

    public record BlockView(Long id, LocalDateTime startsAt, LocalDateTime endsAt, String reason) {
        static BlockView of(AvailabilityBlock b) {
            return new BlockView(b.id, b.startsAt, b.endsAt, b.reason);
        }
    }

    @Inject
    BusinessAccessGuard guard;

    @Inject
    AvailabilityService availability;

    @GET
    public List<BlockView> list(@PathParam("businessId") Long businessId,
                                @QueryParam("from") LocalDateTime from, @QueryParam("to") LocalDateTime to) {
        guard.requireAccess(businessId);
        StringBuilder query = new StringBuilder("businessId = ?1");
        List<Object> params = new ArrayList<>(List.of(businessId));
        if (to != null) {
            params.add(to);
            query.append(" and startsAt < ?").append(params.size());
        }
        if (from != null) {
            params.add(from);
            query.append(" and endsAt > ?").append(params.size());
        }
        query.append(" order by startsAt");
        return AvailabilityBlock.<AvailabilityBlock>list(query.toString(), params.toArray())
                .stream().map(BlockView::of).toList();
    }

    @POST
    @Transactional
    public Response create(@PathParam("businessId") Long businessId, BlockRequest request) {
        guard.requireAccess(businessId);
        availability.lockBusiness(businessId);
        AvailabilityBlock block = new AvailabilityBlock();
        block.businessId = businessId;
        apply(block, request);
        block.persist();
        return Response.status(201).entity(BlockView.of(block)).build();
    }

    @PUT
    @Path("{blockId}")
    @Transactional
    public BlockView update(@PathParam("businessId") Long businessId, @PathParam("blockId") Long blockId,
                            BlockRequest request) {
        guard.requireAccess(businessId);
        availability.lockBusiness(businessId);
        AvailabilityBlock block = find(businessId, blockId);
        apply(block, request);
        return BlockView.of(block);
    }

    @DELETE
    @Path("{blockId}")
    @Transactional
    public Response delete(@PathParam("businessId") Long businessId, @PathParam("blockId") Long blockId) {
        guard.requireAccess(businessId);
        find(businessId, blockId).delete();
        return Response.noContent().build();
    }

    private static AvailabilityBlock find(Long businessId, Long blockId) {
        AvailabilityBlock block = AvailabilityBlock.findById(blockId);
        if (block == null || !block.businessId.equals(businessId)) {
            throw ApiExceptions.notFound("El bloqueo no existe en este negocio.");
        }
        return block;
    }

    /** Validation per data-model.md → AvailabilityBlock. */
    private static void apply(AvailabilityBlock block, BlockRequest request) {
        if (request == null || request.startsAt() == null) {
            throw ApiExceptions.invalid("startsAt", "Ingresa la fecha y hora de inicio.");
        }
        if (request.endsAt() == null) {
            throw ApiExceptions.invalid("endsAt", "Ingresa la fecha y hora de fin.");
        }
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw ApiExceptions.invalid("endsAt", "La fecha y hora de fin debe ser posterior a la de inicio.");
        }
        String reason = request.reason() == null || request.reason().isBlank() ? null : request.reason().trim();
        if (reason != null && reason.length() > MAX_REASON) {
            throw ApiExceptions.invalid("reason", "La razón puede tener como máximo 200 caracteres.");
        }
        block.startsAt = request.startsAt();
        block.endsAt = request.endsAt();
        block.reason = reason;
    }
}
