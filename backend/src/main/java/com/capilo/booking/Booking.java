package com.capilo.booking;

import com.capilo.catalog.ServiceOffering;
import com.capilo.common.PlatformClock;
import jakarta.persistence.PrePersist;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** A client request (origin REQUEST) or a manual booking (origin MANUAL). */
@Entity
@Table(name = "booking")
public class Booking extends PanacheEntityBase {

    public enum Status { PENDING, CONFIRMED, REJECTED }

    public enum Origin { REQUEST, MANUAL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "business_id", nullable = false)
    public Long businessId;

    /** Optional (spec 008): null means "Sin servicio indicado". When present, of the same business. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    public ServiceOffering service;

    @Column(name = "client_name", nullable = false, length = 120)
    public String clientName;

    /** Normalized: optional leading "+" and 7-15 digits. */
    @Column(name = "client_phone", nullable = false, length = 16)
    public String clientPhone;

    /** Minutes always 00, 15, 30 or 45. */
    @Column(name = "starts_at", nullable = false)
    public LocalDateTime startsAt;

    /** startsAt + service duration (60 min without a service) at creation time; never recalculated. */
    @Column(name = "ends_at", nullable = false)
    public LocalDateTime endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    public Status status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    public Origin origin;

    /** Only for origin REQUEST: secret token for the public status page. */
    @Column(name = "status_token", unique = true, length = 43)
    public String statusToken;

    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;

    @Column(name = "decided_at")
    public LocalDateTime decidedAt;

    @PrePersist
    void onCreate() {
        createdAt = PlatformClock.now();
    }
}
