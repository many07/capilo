package com.capilo.business;

import com.capilo.common.PlatformClock;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Optional;

/** A beauty salon. Created by an active account after registering (spec 003). */
@Entity
@Table(name = "business")
public class Business extends PanacheEntityBase {

    public static final int DEFAULT_HOURLY_QUOTA = 1;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 120)
    public String name;

    /** Unique public identifier used in /n/{slug}. */
    @Column(nullable = false, unique = true, length = 140)
    public String slug;

    /** Maximum confirmed bookings starting in the same clock hour; greater than zero. */
    @Column(name = "hourly_quota", nullable = false)
    public int hourlyQuota = DEFAULT_HOURLY_QUOTA;

    /** Required; identifies the premises (spec 003). */
    @Column(nullable = false, length = 200)
    public String address;

    /** Optional tax id: 9 or 11 digits, or null. */
    @Column(length = 11)
    public String rnc;

    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = PlatformClock.now();
    }

    public static Optional<Business> findBySlug(String slug) {
        return find("slug", slug).firstResultOptional();
    }
}
