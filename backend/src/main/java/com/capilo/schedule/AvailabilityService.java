package com.capilo.schedule;

import com.capilo.booking.Booking;
import com.capilo.business.Business;
import com.capilo.catalog.ServiceOffering;
import com.capilo.common.ApiExceptions;
import com.capilo.common.PlatformClock;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The single place where slot rules live (research §5): opening hours, blocks, hourly quota,
 * past times and the 15-minute grid. Used by the public page, manual bookings and approvals.
 */
@ApplicationScoped
public class AvailabilityService {

    public static final String OUTSIDE_HOURS = "El horario está fuera del horario de atención.";
    public static final String BLOCKED = "El horario coincide con un bloqueo.";
    public static final String QUOTA_FULL = "El cupo de esa hora está agotado.";
    public static final String PAST = "El horario ya pasó.";
    public static final String NOT_ON_GRID = "La hora de inicio debe ser en punto, y cuarto, y media o menos cuarto.";

    /** Length of a booking without a service, the same for every business (spec 008, RF-03). */
    public static final int NO_SERVICE_MINUTES = 60;

    private static final int STEP_MINUTES = 15;

    /** Minutes a booking takes: the service's duration, or {@link #NO_SERVICE_MINUTES} without one. */
    public static int durationMinutes(ServiceOffering service) {
        return service == null ? NO_SERVICE_MINUTES : service.durationMinutes;
    }

    /**
     * Locks the business row until the transaction ends, serializing confirmations and schedule
     * changes of that business only (research §4). Must be called inside a transaction.
     */
    public Business lockBusiness(Long businessId) {
        Business business = Business.findById(businessId, LockModeType.PESSIMISTIC_WRITE);
        if (business == null) {
            throw ApiExceptions.notFound("El negocio no existe.");
        }
        return business;
    }

    /**
     * Start times offered for a service on a date, every 15 minutes aligned to the clock.
     * {@code service} may be null: the booking then takes {@link #NO_SERVICE_MINUTES}.
     */
    public List<LocalTime> availableStarts(Business business, ServiceOffering service, LocalDate date) {
        int minutes = durationMinutes(service);
        List<OpeningHours> ranges = OpeningHours.forDay(business.id, date.getDayOfWeek().getValue());
        if (ranges.isEmpty()) {
            return List.of();
        }
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);
        List<AvailabilityBlock> blocks = blocksOverlapping(business.id, dayStart, dayEnd);
        Map<Integer, Long> confirmedPerHour = confirmedPerHour(business.id, dayStart, dayEnd);
        LocalDateTime now = PlatformClock.now();

        List<LocalTime> starts = new ArrayList<>();
        for (OpeningHours range : ranges) {
            LocalDateTime start = firstGridSlotAtOrAfter(date.atTime(range.opensAt));
            LocalDateTime close = date.atTime(range.closesAt);
            while (!start.plusMinutes(minutes).isAfter(close)) {
                LocalDateTime end = start.plusMinutes(minutes);
                if (start.isAfter(now)
                        && !overlapsAny(blocks, start, end)
                        && confirmedPerHour.getOrDefault(start.getHour(), 0L) < business.hourlyQuota) {
                    starts.add(start.toLocalTime());
                }
                start = start.plusMinutes(STEP_MINUTES);
            }
        }
        return starts;
    }

    /**
     * Returns the reason a start time is not available, or empty when it is. {@code service} may be
     * null: the booking then takes {@link #NO_SERVICE_MINUTES}.
     */
    public Optional<String> checkSlot(Business business, ServiceOffering service, LocalDateTime start) {
        if (!PlatformClock.isOnQuarterHour(start)) {
            return Optional.of(NOT_ON_GRID);
        }
        if (!start.isAfter(PlatformClock.now())) {
            return Optional.of(PAST);
        }
        LocalDateTime end = start.plusMinutes(durationMinutes(service));
        boolean insideOneRange = OpeningHours.forDay(business.id, start.getDayOfWeek().getValue()).stream()
                .anyMatch(range -> end.toLocalDate().equals(start.toLocalDate())
                        && !start.toLocalTime().isBefore(range.opensAt)
                        && !end.toLocalTime().isAfter(range.closesAt));
        if (!insideOneRange) {
            return Optional.of(OUTSIDE_HOURS);
        }
        if (!blocksOverlapping(business.id, start, end).isEmpty()) {
            return Optional.of(BLOCKED);
        }
        LocalDateTime hourStart = start.truncatedTo(ChronoUnit.HOURS);
        long confirmed = Booking.count(
                "businessId = ?1 and status = ?2 and startsAt >= ?3 and startsAt < ?4",
                business.id, Booking.Status.CONFIRMED, hourStart, hourStart.plusHours(1));
        if (confirmed >= business.hourlyQuota) {
            return Optional.of(QUOTA_FULL);
        }
        return Optional.empty();
    }

    private static LocalDateTime firstGridSlotAtOrAfter(LocalDateTime value) {
        int remainder = value.getMinute() % STEP_MINUTES;
        LocalDateTime truncated = value.truncatedTo(ChronoUnit.MINUTES);
        if (remainder == 0 && truncated.equals(value)) {
            return value;
        }
        return truncated.plusMinutes(STEP_MINUTES - remainder);
    }

    /** Blocks with start < end and blockEnd > start; touching edges do not overlap (RN-07). */
    private static List<AvailabilityBlock> blocksOverlapping(Long businessId, LocalDateTime from, LocalDateTime to) {
        return AvailabilityBlock.list("businessId = ?1 and startsAt < ?2 and endsAt > ?3", businessId, to, from);
    }

    private static boolean overlapsAny(List<AvailabilityBlock> blocks, LocalDateTime start, LocalDateTime end) {
        return blocks.stream().anyMatch(b -> b.startsAt.isBefore(end) && b.endsAt.isAfter(start));
    }

    private static Map<Integer, Long> confirmedPerHour(Long businessId, LocalDateTime from, LocalDateTime to) {
        List<Booking> confirmed = Booking.list(
                "businessId = ?1 and status = ?2 and startsAt >= ?3 and startsAt < ?4",
                businessId, Booking.Status.CONFIRMED, from, to);
        Map<Integer, Long> perHour = new HashMap<>();
        for (Booking booking : confirmed) {
            perHour.merge(booking.startsAt.getHour(), 1L, Long::sum);
        }
        return perHour;
    }
}
