package com.capilo.billing;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A generated invoice of a business (spec 006). Immutable: it keeps copies of the business data
 * and of each line, so downloading it again always gives the same content (research §4).
 */
@Entity
@Table(name = "invoice")
public class Invoice extends PanacheEntityBase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "business_id", nullable = false)
    public Long businessId;

    /** Consecutive per business, starting at 1 (research §2). */
    @Column(nullable = false)
    public int number;

    /** Local time in America/Santo_Domingo. */
    @Column(name = "issued_at", nullable = false)
    public LocalDateTime issuedAt;

    /** Optional: who was invoiced (spec 006, Principle V). */
    @Column(name = "client_name", length = 120)
    public String clientName;

    /** Optional, normalized with PhoneNumbers (spec 007): finds the client's history. */
    @Column(name = "client_phone", length = 16)
    public String clientPhone;

    @Column(name = "business_name", nullable = false, length = 120)
    public String businessName;

    @Column(name = "business_address", nullable = false, length = 200)
    public String businessAddress;

    @Column(name = "business_rnc", length = 11)
    public String businessRnc;

    /** total ÷ 1.18, HALF_UP to 2 decimals (research §3). */
    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal subtotal;

    /** total − subtotal. */
    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal itbis;

    /** Sum of the line prices, which already include ITBIS. */
    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal total;

    @OneToMany(mappedBy = "invoice")
    @OrderBy("position")
    public List<InvoiceLine> lines = new ArrayList<>();

    /** Next number for the business; call it while holding the business lock (research §2). */
    public static int nextNumber(Long businessId) {
        Integer max = getEntityManager()
                .createQuery("select max(i.number) from Invoice i where i.businessId = :b", Integer.class)
                .setParameter("b", businessId)
                .getSingleResult();
        return max == null ? 1 : max + 1;
    }

    /** Invoices of the business, newest first (RF-12). */
    public static List<Invoice> listFor(Long businessId) {
        return list("businessId = ?1 order by number desc", businessId);
    }
}
