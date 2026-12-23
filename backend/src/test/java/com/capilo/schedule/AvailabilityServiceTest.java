package com.capilo.schedule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.capilo.TestData;
import com.capilo.booking.Booking;
import com.capilo.business.Business;
import com.capilo.catalog.ServiceOffering;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@QuarkusTest
class AvailabilityServiceTest {

    @Inject
    AvailabilityService availability;

    @Test
    @TestTransaction
    void serviceMustFitInsideOpeningRange_CA05() {
        Business business = TestData.business("Salón CA05", 5);
        ServiceOffering cut = TestData.service(business, "Corte", 45);
        TestData.openingHours(business, DayOfWeek.MONDAY, "09:00", "12:00");
        LocalDate monday = TestData.futureMonday();

        assertEquals(Optional.empty(), availability.checkSlot(business, cut, monday.atTime(11, 15)));
        assertEquals(Optional.of(AvailabilityService.OUTSIDE_HOURS),
                availability.checkSlot(business, cut, monday.atTime(11, 30)));

        List<LocalTime> starts = availability.availableStarts(business, cut, monday);
        assertTrue(starts.contains(LocalTime.of(11, 15)));
        assertFalse(starts.contains(LocalTime.of(11, 30)));
        assertEquals(LocalTime.of(9, 0), starts.get(0));
    }

    @Test
    @TestTransaction
    void blocksExcludeOverlapsButAllowTouchingEdges_CA09() {
        Business business = TestData.business("Salón CA09", 5);
        ServiceOffering service = TestData.service(business, "Diagnóstico", 30);
        TestData.openingHours(business, DayOfWeek.MONDAY, "09:00", "17:00");
        LocalDate monday = TestData.futureMonday();
        TestData.block(business, monday.atTime(12, 0), monday.atTime(13, 0));

        assertEquals(Optional.empty(), availability.checkSlot(business, service, monday.atTime(11, 30)));
        assertEquals(Optional.of(AvailabilityService.BLOCKED),
                availability.checkSlot(business, service, monday.atTime(11, 45)));
        assertEquals(Optional.empty(), availability.checkSlot(business, service, monday.atTime(13, 0)));

        List<LocalTime> starts = availability.availableStarts(business, service, monday);
        assertTrue(starts.contains(LocalTime.of(11, 30)));
        assertFalse(starts.contains(LocalTime.of(11, 45)));
        assertFalse(starts.contains(LocalTime.of(12, 30)));
        assertTrue(starts.contains(LocalTime.of(13, 0)));
    }

    @Test
    @TestTransaction
    void quotaCountsConfirmedBookingsInTheirStartHour_CA16() {
        Business business = TestData.business("Salón CA16", 1);
        ServiceOffering cut = TestData.service(business, "Corte", 45);
        TestData.openingHours(business, DayOfWeek.MONDAY, "09:00", "17:00");
        LocalDate monday = TestData.futureMonday();
        TestData.booking(business, cut, monday.atTime(10, 45), Booking.Status.CONFIRMED, Booking.Origin.MANUAL);
        TestData.booking(business, cut, monday.atTime(14, 0), Booking.Status.PENDING, Booking.Origin.REQUEST);

        assertEquals(Optional.of(AvailabilityService.QUOTA_FULL),
                availability.checkSlot(business, cut, monday.atTime(10, 0)));
        assertEquals(Optional.empty(), availability.checkSlot(business, cut, monday.atTime(11, 0)));
        // Pending requests do not consume quota (RN-08)
        assertEquals(Optional.empty(), availability.checkSlot(business, cut, monday.atTime(14, 15)));

        List<LocalTime> starts = availability.availableStarts(business, cut, monday);
        assertFalse(starts.contains(LocalTime.of(10, 0)));
        assertFalse(starts.contains(LocalTime.of(10, 45)));
        assertTrue(starts.contains(LocalTime.of(11, 0)));
    }

    @Test
    @TestTransaction
    void rejectsPastTimesAndTimesOffTheGrid() {
        Business business = TestData.business("Salón reglas", 5);
        ServiceOffering cut = TestData.service(business, "Corte", 30);
        for (DayOfWeek day : DayOfWeek.values()) {
            TestData.openingHours(business, day, "00:00", "23:45");
        }
        LocalDate monday = TestData.futureMonday();

        assertEquals(Optional.of(AvailabilityService.NOT_ON_GRID),
                availability.checkSlot(business, cut, monday.atTime(10, 10)));
        assertEquals(Optional.of(AvailabilityService.PAST),
                availability.checkSlot(business, cut, LocalDate.now().minusDays(2).atTime(10, 0)));
        assertTrue(availability.availableStarts(business, cut, LocalDate.now().minusDays(2)).isEmpty());
    }

    /** Spec 008, CA-04 and RF-03: without a service a booking takes 60 minutes. */
    @Test
    @TestTransaction
    void noServiceUsesSixtyMinutes() {
        Business business = TestData.business("Salón sin servicio", 5);
        TestData.openingHours(business, DayOfWeek.MONDAY, "09:00", "18:00");
        LocalDate monday = TestData.futureMonday();
        TestData.block(business, monday.atTime(13, 0), monday.atTime(14, 0));

        List<LocalTime> expected = new java.util.ArrayList<>();
        for (LocalTime t = LocalTime.of(9, 0); !t.isAfter(LocalTime.of(12, 0)); t = t.plusMinutes(15)) {
            expected.add(t);
        }
        for (LocalTime t = LocalTime.of(14, 0); !t.isAfter(LocalTime.of(17, 0)); t = t.plusMinutes(15)) {
            expected.add(t);
        }
        assertEquals(expected, availability.availableStarts(business, null, monday));

        assertEquals(Optional.empty(), availability.checkSlot(business, null, monday.atTime(17, 0)));
        assertEquals(Optional.of(AvailabilityService.OUTSIDE_HOURS),
                availability.checkSlot(business, null, monday.atTime(17, 15)));
        assertEquals(Optional.of(AvailabilityService.BLOCKED),
                availability.checkSlot(business, null, monday.atTime(12, 15)));
    }
}
