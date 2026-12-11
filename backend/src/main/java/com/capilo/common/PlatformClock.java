package com.capilo.common;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import org.eclipse.microprofile.config.ConfigProvider;

/**
 * Single source of "now" in the platform time zone (America/Santo_Domingo, research §6),
 * independent of the server or browser time zone.
 */
public final class PlatformClock {

    private static volatile ZoneId zone;

    private PlatformClock() {
    }

    public static ZoneId zone() {
        if (zone == null) {
            zone = ZoneId.of(ConfigProvider.getConfig().getValue("capilo.timezone", String.class));
        }
        return zone;
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(zone()).withNano(0);
    }

    /** True when minutes are 00, 15, 30 or 45 and there are no seconds. */
    public static boolean isOnQuarterHour(LocalDateTime value) {
        return value.getMinute() % 15 == 0 && value.getSecond() == 0 && value.getNano() == 0;
    }

    public static boolean isOnQuarterHour(LocalTime value) {
        return value.getMinute() % 15 == 0 && value.getSecond() == 0 && value.getNano() == 0;
    }
}
