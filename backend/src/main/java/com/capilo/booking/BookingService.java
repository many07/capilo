package com.capilo.booking;

import com.capilo.business.Business;
import com.capilo.catalog.ServiceOffering;
import java.time.LocalDateTime;
import com.capilo.common.ApiExceptions;
import com.capilo.common.PlatformClock;
import com.capilo.schedule.AvailabilityService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

/**
 * Confirmations under the business row lock (research §4): approving a request and creating a
 * manual booking never exceed the hourly quota, even when several happen at the same time.
 */
@ApplicationScoped
public class BookingService {

    public static final String ALREADY_REJECTED = "La solicitud ya fue rechazada.";
    public static final String ALREADY_CONFIRMED = "La solicitud ya fue confirmada.";

    @Inject
    AvailabilityService availability;

    /**
     * PENDING → CONFIRMED when the slot is still valid; otherwise stays PENDING with the reason (RF-23, RF-24).
     * A request without a service is checked with 60 minutes (spec 008, RF-07).
     */
    @Transactional
    public Booking approve(Long businessId, Long bookingId) {
        Business business = availability.lockBusiness(businessId);
        Booking booking = find(businessId, bookingId);
        if (booking.status == Booking.Status.CONFIRMED) {
            return booking; // approving twice confirms once (CA-27)
        }
        if (booking.status == Booking.Status.REJECTED) {
            throw ApiExceptions.rule(ALREADY_REJECTED);
        }
        availability.checkSlot(business, booking.service, booking.startsAt).ifPresent(reason -> {
            throw ApiExceptions.rule(reason);
        });
        booking.status = Booking.Status.CONFIRMED;
        booking.decidedAt = PlatformClock.now();
        return booking;
    }

    /** PENDING → REJECTED (RF-31). */
    @Transactional
    public Booking reject(Long businessId, Long bookingId) {
        availability.lockBusiness(businessId);
        Booking booking = find(businessId, bookingId);
        if (booking.status == Booking.Status.CONFIRMED) {
            throw ApiExceptions.rule(ALREADY_CONFIRMED);
        }
        if (booking.status == Booking.Status.PENDING) {
            booking.status = Booking.Status.REJECTED;
            booking.decidedAt = PlatformClock.now();
        }
        return booking;
    }

    /** Manual booking: confirmed at once when hours, blocks and quota allow it (RF-17, RF-18, RN-10). */
    @Transactional
    public Booking createManual(Long businessId, Long serviceId, LocalDateTime startsAt, ClientData client) {
        Business business = availability.lockBusiness(businessId);
        // No serviceId: a booking without a service, 60 minutes (spec 008, RF-10)
        ServiceOffering service = serviceId == null ? null : ServiceOffering.findById(serviceId);
        if (serviceId != null && (service == null || !service.businessId.equals(businessId) || !service.active)) {
            throw ApiExceptions.invalid("serviceId", "Selecciona un servicio del negocio que estás gestionando.");
        }
        if (startsAt == null) {
            throw ApiExceptions.invalid("startsAt", "Elige la fecha y hora de inicio.");
        }
        availability.checkSlot(business, service, startsAt).ifPresent(reason -> {
            throw ApiExceptions.rule(reason);
        });
        Booking booking = new Booking();
        booking.businessId = businessId;
        booking.service = service;
        booking.clientName = client.name();
        booking.clientPhone = client.phone();
        booking.startsAt = startsAt;
        booking.endsAt = startsAt.plusMinutes(AvailabilityService.durationMinutes(service));
        booking.status = Booking.Status.CONFIRMED;
        booking.origin = Booking.Origin.MANUAL;
        booking.decidedAt = PlatformClock.now();
        booking.persist();
        return booking;
    }

    private static Booking find(Long businessId, Long bookingId) {
        Booking booking = Booking.<Booking>find(
                "select b from Booking b left join fetch b.service where b.id = ?1", bookingId).firstResult();
        if (booking == null || !booking.businessId.equals(businessId)) {
            throw ApiExceptions.notFound("La reserva no existe en este negocio.");
        }
        return booking;
    }
}
