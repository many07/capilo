package com.capilo.schedule;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Available start times for one date, as "HH:mm". */
public record SlotsView(LocalDate date, List<String> slots) {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    public static SlotsView of(LocalDate date, List<LocalTime> starts) {
        return new SlotsView(date, starts.stream().map(HH_MM::format).toList());
    }
}
