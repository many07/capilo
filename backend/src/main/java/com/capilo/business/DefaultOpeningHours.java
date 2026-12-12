package com.capilo.business;

import java.time.LocalTime;

/**
 * Schedule every new business starts with: open Monday to Sunday from 9:00 to 18:00, Santo Domingo
 * time (spec 005, RF-01). Saved as ordinary opening-hours ranges the manager edits in Horarios.
 */
public final class DefaultOpeningHours {

    /** ISO days of week: 1 is Monday, 7 is Sunday. */
    public static final int FIRST_DAY = 1;
    public static final int LAST_DAY = 7;
    public static final LocalTime OPENS = LocalTime.of(9, 0);
    public static final LocalTime CLOSES = LocalTime.of(18, 0);

    private DefaultOpeningHours() {
    }
}
