package com.capilo.booking;

import com.capilo.business.BusinessAccessGuard;
import com.capilo.common.ApiExceptions;
import jakarta.ws.rs.core.Response;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Agenda, approval and rejection for managers (HU1, HU8). */
@Path("/businesses/{businessId}/bookings")
public class BookingResource {

    public record BookingView(Long id, String clientName, String clientPhone, String serviceName,
                              LocalDateTime startsAt, LocalDateTime endsAt, Booking.Status status,
                              Booking.Origin origin) {
        static BookingView of(Booking b) {
            return new BookingView(b.id, b.clientName, b.clientPhone, b.service == null ? null : b.service.name,
                    b.startsAt, b.endsAt,
                    b.status, b.origin);
        }
    }

    @Inject
    BusinessAccessGuard guard;

    @Inject
    BookingService bookings;

    /** Optional filters: status, and a from/to range that includes overlapping bookings (RF-02). */
    @GET
    public List<BookingView> list(@PathParam("businessId") Long businessId,
                                  @QueryParam("status") Booking.Status status,
                                  @QueryParam("from") LocalDateTime from,
                                  @QueryParam("to") LocalDateTime to) {
        guard.requireAccess(businessId);
        StringBuilder query = new StringBuilder("select b from Booking b left join fetch b.service where b.businessId = ?1");
        List<Object> params = new ArrayList<>(List.of(businessId));
        if (status != null) {
            params.add(status);
            query.append(" and b.status = ?").append(params.size());
        }
        if (to != null) {
            params.add(to);
            query.append(" and b.startsAt < ?").append(params.size());
        }
        if (from != null) {
            params.add(from);
            query.append(" and b.endsAt > ?").append(params.size());
        }
        query.append(" order by b.startsAt");
        return Booking.<Booking>find(query.toString(), params.toArray()).list().stream()
                .map(BookingView::of).toList();
    }

    public record ManualBookingRequest(Long serviceId, LocalDateTime startsAt, String clientName, String clientPhone) {
    }

    /** Manual booking for appointments received by other channels (HU6). */
    @POST
    public Response createManual(@PathParam("businessId") Long businessId, ManualBookingRequest request) {
        guard.requireAccess(businessId);
        if (request == null) {
            throw ApiExceptions.invalid("startsAt", "Elige la fecha y hora de inicio.");
        }
        ClientData client = ClientData.validate(request.clientName(), request.clientPhone());
        Booking booking = bookings.createManual(businessId, request.serviceId(), request.startsAt(), client);
        return Response.status(201).entity(BookingView.of(booking)).build();
    }

    @POST
    @Path("{bookingId}/approve")
    public BookingView approve(@PathParam("businessId") Long businessId, @PathParam("bookingId") Long bookingId) {
        guard.requireAccess(businessId);
        return BookingView.of(bookings.approve(businessId, bookingId));
    }

    @POST
    @Path("{bookingId}/reject")
    public BookingView reject(@PathParam("businessId") Long businessId, @PathParam("bookingId") Long bookingId) {
        guard.requireAccess(businessId);
        return BookingView.of(bookings.reject(businessId, bookingId));
    }
}
