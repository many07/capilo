package com.capilo.billing;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** One service of an invoice: a copy of its name and the price it was invoiced at (RF-04, RF-08). */
@Entity
@Table(name = "invoice_line")
public class InvoiceLine extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    public Invoice invoice;

    /** 1..100, in the order the person added the services. */
    @Column(nullable = false)
    public int position;

    @Column(name = "service_name", nullable = false, length = 120)
    public String serviceName;

    @Column(nullable = false, precision = 10, scale = 2)
    public BigDecimal price;
}
