package com.capilo.schedule;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalTime;
import java.util.List;

/** One opening range of a business on a weekday (1 = Monday ... 7 = Sunday, ISO). */
@Entity
@Table(name = "opening_hours")
public class OpeningHours extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "business_id", nullable = false)
    public Long businessId;

    @Column(name = "day_of_week", nullable = false)
    public short dayOfWeek;

    @Column(name = "opens_at", nullable = false)
    public LocalTime opensAt;

    @Column(name = "closes_at", nullable = false)
    public LocalTime closesAt;

    public static List<OpeningHours> forDay(Long businessId, int dayOfWeek) {
        return list("businessId = ?1 and dayOfWeek = ?2 order by opensAt", businessId, (short) dayOfWeek);
    }
}
