package com.capilo.billing;

import com.capilo.business.Business;
import com.capilo.business.BusinessAccessGuard;
import com.capilo.catalog.ServiceOffering;
import com.capilo.catalog.ServiceResource;
import com.capilo.common.ApiExceptions;
import com.capilo.common.PhoneNumbers;
import com.capilo.common.PlatformClock;
import com.capilo.schedule.AvailabilityService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Response;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Invoices of a business (spec 006): list, generate and download as PDF. Invoices are never
 * edited or deleted (RF-08). Only managers with access to the business get here (CA-15).
 */
@Path("/businesses/{businessId}/invoices")
public class InvoiceResource {

    static final int MAX_LINES = 100;
    static final int MAX_CLIENT_NAME = 120;
    private static final BigDecimal ITBIS_DIVISOR = new BigDecimal("1.18");

    public record LineRequest(Long serviceId, BigDecimal price) {
    }

    public record InvoiceRequest(String clientName, String clientPhone, List<LineRequest> lines) {
    }

    public record InvoiceSummary(Long id, int number, LocalDateTime issuedAt, String clientName, BigDecimal total) {
        static InvoiceSummary of(Invoice i) {
            return new InvoiceSummary(i.id, i.number, i.issuedAt, i.clientName, i.total);
        }
    }

    public record InvoiceCreated(Long id, int number, LocalDateTime issuedAt, String clientName, String clientPhone,
                                 BigDecimal subtotal, BigDecimal itbis, BigDecimal total) {
    }

    @Inject
    BusinessAccessGuard guard;

    @Inject
    AvailabilityService availability;

    @Inject
    InvoicePdf pdf;

    @GET
    public List<InvoiceSummary> list(@PathParam("businessId") Long businessId) {
        guard.requireAccess(businessId);
        return Invoice.listFor(businessId).stream().map(InvoiceSummary::of).toList();
    }

    @POST
    @Transactional
    public Response create(@PathParam("businessId") Long businessId, InvoiceRequest request) {
        guard.requireAccess(businessId);
        List<LineRequest> lines = request == null ? null : request.lines();
        if (lines == null || lines.isEmpty()) {
            throw ApiExceptions.invalid("lines", "Agrega al menos un servicio.");
        }
        if (lines.size() > MAX_LINES) {
            throw ApiExceptions.invalid("lines", "Una factura puede tener hasta 100 servicios.");
        }
        for (int i = 0; i < lines.size(); i++) {
            String field = "lines[" + i + "].price";
            LineRequest line = lines.get(i);
            if (line == null || line.price() == null) {
                throw ApiExceptions.invalid(field, "Escribe el precio de este servicio.");
            }
            ServiceResource.checkPrice(field, line.price());
        }
        String clientName = clientName(request.clientName());
        String clientPhone = clientPhone(request.clientPhone());

        // Holding the business lock makes the numbering consecutive under concurrency (research §2).
        Business business = availability.lockBusiness(businessId);

        Invoice invoice = new Invoice();
        invoice.businessId = businessId;
        invoice.clientName = clientName;
        invoice.clientPhone = clientPhone;
        invoice.businessName = business.name;
        invoice.businessAddress = business.address;
        invoice.businessRnc = business.rnc;
        invoice.issuedAt = PlatformClock.now();

        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (int i = 0; i < lines.size(); i++) {
            LineRequest item = lines.get(i);
            ServiceOffering service = item.serviceId() == null ? null : ServiceOffering.findById(item.serviceId());
            if (service == null || !service.businessId.equals(businessId) || !service.active) {
                throw ApiExceptions.taken("lines",
                        "Uno de los servicios ya no está disponible. Vuelve a cargar la página.");
            }
            InvoiceLine line = new InvoiceLine();
            line.invoice = invoice;
            line.position = i + 1;
            line.serviceName = service.name;
            line.price = item.price().setScale(2);
            invoice.lines.add(line);
            total = total.add(line.price);
        }
        invoice.total = total;
        invoice.subtotal = subtotalOf(total);
        invoice.itbis = total.subtract(invoice.subtotal);
        invoice.number = Invoice.nextNumber(businessId);
        invoice.persist();
        invoice.lines.forEach(line -> line.persist());

        InvoiceCreated body = new InvoiceCreated(invoice.id, invoice.number, invoice.issuedAt, invoice.clientName,
                invoice.clientPhone, invoice.subtotal, invoice.itbis, invoice.total);
        return Response.created(URI.create("/api/businesses/" + businessId + "/invoices/" + invoice.id))
                .entity(body).build();
    }

    @GET
    @Path("{invoiceId}/pdf")
    @Transactional
    public Response download(@PathParam("businessId") Long businessId, @PathParam("invoiceId") Long invoiceId) {
        Business business = guard.requireAccess(businessId);
        Invoice invoice = Invoice.findById(invoiceId);
        if (invoice == null || !invoice.businessId.equals(businessId)) {
            throw ApiExceptions.notFound("La factura no existe.");
        }
        String fileName = "factura-" + business.slug + "-" + invoice.number + ".pdf";
        return Response.ok(pdf.render(invoice), "application/pdf")
                .header("Content-Disposition", "attachment; filename=\"" + fileName + "\"")
                .build();
    }

    /** Prices include ITBIS: the subtotal is total ÷ 1.18, HALF_UP to 2 decimals (research §3). */
    static BigDecimal subtotalOf(BigDecimal total) {
        return total.divide(ITBIS_DIVISOR, 2, RoundingMode.HALF_UP);
    }

    /** Optional (spec 007): blank → null; otherwise the booking phone rule, without separators. */
    private static String clientPhone(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String phone = PhoneNumbers.normalize(raw);
        if (phone == null) {
            throw ApiExceptions.invalid("clientPhone", "Ingresa un número de teléfono válido (de 7 a 15 dígitos).");
        }
        return phone;
    }

    private static String clientName(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String name = raw.trim();
        if (name.length() > MAX_CLIENT_NAME) {
            throw ApiExceptions.invalid("clientName", "El nombre del cliente puede tener hasta 120 caracteres.");
        }
        return name;
    }
}
