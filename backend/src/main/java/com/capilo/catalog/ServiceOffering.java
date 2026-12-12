package com.capilo.catalog;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** A service a business offers. Never deleted, only deactivated. */
@Entity
@Table(name = "service")
public class ServiceOffering extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "business_id", nullable = false)
    public Long businessId;

    @Column(nullable = false, length = 120)
    public String name;

    @Column(name = "duration_minutes", nullable = false)
    public int durationMinutes;

    /** Zero means free; null means "Precio a consultar" (spec 003, RF-17). */
    @Column(precision = 10, scale = 2)
    public BigDecimal price;

    @Column(nullable = false)
    public boolean active = true;
}
