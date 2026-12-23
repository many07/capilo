package com.capilo.publicsite;

import com.capilo.booking.Booking;
import com.capilo.booking.ClientData;
import com.capilo.business.Business;
import com.capilo.catalog.ServiceOffering;
import com.capilo.common.ApiExceptions;
import com.capilo.schedule.AvailabilityService;
import com.capilo.schedule.SlotsView;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

/** Endpoints for end clients, without session (HU4: RF-10 to RF-13, RF-34). */
@Path("/public")
public class PublicResource {

    public static final String SLOT_TAKEN = "Ese horario ya no está disponible. Elige otro.";
    private static final SecureRandom RANDOM = new SecureRandom();

    public record PublicService(Long id, String name, int durationMinutes, BigDecimal price) {
    }

    public record PublicBusiness(String name, List<PublicService> services) {
    }

    public record RequestInput(Long serviceId, LocalDateTime startsAt, String clientName, String clientPhone) {
    }

    public record RequestCreated(String statusToken, Booking.Status status) {
    }

    /** No phone number: whoever has the link only sees what was booked (RF-34). */
    public record RequestStatus(String businessName, String serviceName, LocalDateTime startsAt,
                                LocalDateTime endsAt, Booking.Status status) {
    }

    @Inject
    AvailabilityService availability;

    @GET
    @Path("businesses/{slug}")
    public PublicBusiness business(@PathParam("slug") String slug) {
        Business business = findBusiness(slug);
        List<PublicService> services = ServiceOffering.<ServiceOffering>list(
                        "businessId = ?1 and active = true order by name", business.id)
                .stream()
                .map(s -> new PublicService(s.id, s.name, s.durationMinutes, s.price))
                .toList();
        return new PublicBusiness(business.name, services);
    }

    @GET
    @Path("businesses/{slug}/availability")
    public SlotsView availability(@PathParam("slug") String slug, @QueryParam("serviceId") Long serviceId,
                                  @QueryParam("date") LocalDate date) {
        Business business = findBusiness(slug);
        if (date == null) {
            throw ApiExceptions.invalid("date", "Elige una fecha.");
        }
        return SlotsView.of(date, availability.availableStarts(business, activeService(business, serviceId), date));
    }

    @POST
    @Path("businesses/{slug}/requests")
    @Transactional
    public Response request(@PathParam("slug") String slug, RequestInput input) {
        Business business = findBusiness(slug);
        if (input == null || input.startsAt() == null) {
            throw ApiExceptions.invalid("startsAt", "Elige un horario.");
        }
        // The service is optional (spec 008); without one the booking takes 60 minutes
        ServiceOffering service = activeService(business, input.serviceId());
        ClientData client = ClientData.validate(input.clientName(), input.clientPhone());
        if (availability.checkSlot(business, service, input.startsAt()).isPresent()) {
            throw ApiExceptions.rule(SLOT_TAKEN);
        }

        Booking booking = new Booking();
        booking.businessId = business.id;
        booking.service = service;
        booking.clientName = client.name();
        booking.clientPhone = client.phone();
        booking.startsAt = input.startsAt();
        booking.endsAt = input.startsAt().plusMinutes(AvailabilityService.durationMinutes(service));
        booking.status = Booking.Status.PENDING;
        booking.origin = Booking.Origin.REQUEST;
        booking.statusToken = newToken();
        booking.persist();
        return Response.status(201).entity(new RequestCreated(booking.statusToken, booking.status)).build();
    }

    @GET
    @Path("requests/{token}")
    public RequestStatus status(@PathParam("token") String token) {
        Booking booking = Booking.<Booking>find("statusToken", token).firstResult();
        if (booking == null) {
            throw ApiExceptions.notFound("No encontramos esa solicitud. Revisa el enlace.");
        }
        Business business = Business.findById(booking.businessId);
        String serviceName = booking.service == null ? null : booking.service.name;
        return new RequestStatus(business.name, serviceName, booking.startsAt, booking.endsAt, booking.status);
    }

    private static Business findBusiness(String slug) {
        return Business.findBySlug(slug)
                .orElseThrow(() -> ApiExceptions.notFound("No encontramos ese negocio. Revisa el enlace."));
    }

    /** The chosen service, or null when the client chose none (spec 008); an invalid one is rejected. */
    private static ServiceOffering activeService(Business business, Long serviceId) {
        if (serviceId == null) {
            return null;
        }
        ServiceOffering service = ServiceOffering.findById(serviceId);
        if (service == null || !service.businessId.equals(business.id) || !service.active) {
            throw ApiExceptions.invalid("serviceId", "Elige un servicio de este negocio.");
        }
        return service;
    }

    /** 256 random bits, base64url (43 characters). */
    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
