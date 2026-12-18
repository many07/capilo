package com.capilo.billing;

import com.capilo.business.BusinessAccessGuard;
import com.capilo.common.ApiExceptions;
import com.capilo.common.PhoneNumbers;
import jakarta.inject.Inject;
import jakarta.persistence.TypedQuery;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A client's service history (spec 007): the lines of the business's invoices that match a phone,
 * a name, or both. Nothing is stored; it is a query over the invoices (research §4).
 */
@Path("/businesses/{businessId}/client-history")
public class ClientHistoryResource {

    /** Accented capitals and Ñ go to lower case here, so the search does not depend on the database locale. */
    private static final String ACCENTED = "ÁÉÍÓÚÜÑáéíóúü";
    private static final String PLAIN = "aeiouuñaeiouu";
    /** Combining marks except the tilde (U+0303), so ñ survives NFD (research §3). */
    private static final Pattern MARKS_BUT_TILDE = Pattern.compile("[\\p{Mn}&&[^\\u0303]]");

    public record HistoryItem(Long invoiceId, int invoiceNumber, LocalDateTime issuedAt, String clientName,
                              String clientPhone, String serviceName, BigDecimal price) {
        static HistoryItem of(InvoiceLine line) {
            Invoice invoice = line.invoice;
            return new HistoryItem(invoice.id, invoice.number, invoice.issuedAt, invoice.clientName,
                    invoice.clientPhone, line.serviceName, line.price);
        }
    }

    public record ClientHistory(int lineCount, long invoiceCount, BigDecimal total, List<HistoryItem> items) {
    }

    @Inject
    BusinessAccessGuard guard;

    @GET
    public ClientHistory search(@PathParam("businessId") Long businessId, @QueryParam("phone") String rawPhone,
                                @QueryParam("name") String rawName) {
        guard.requireAccess(businessId);
        boolean hasPhone = rawPhone != null && !rawPhone.isBlank();
        boolean hasName = rawName != null && !rawName.isBlank();
        if (!hasPhone && !hasName) {
            throw ApiExceptions.invalid(null, "Escribe el teléfono o el nombre del cliente.");
        }
        String phone = null;
        if (hasPhone) {
            phone = PhoneNumbers.normalize(rawPhone);
            if (phone == null) {
                throw ApiExceptions.invalid("phone", "Ingresa un número de teléfono válido (de 7 a 15 dígitos).");
            }
        }

        StringBuilder hql = new StringBuilder(
                "select l from InvoiceLine l join fetch l.invoice i where i.businessId = :business");
        if (phone != null) {
            hql.append(" and i.clientPhone = :phone");
        }
        if (hasName) {
            hql.append(" and lower(function('translate', i.clientName, :accented, :plain)) like :name escape '\\'");
        }
        hql.append(" order by i.issuedAt desc, i.number desc, l.position asc");

        TypedQuery<InvoiceLine> query = Invoice.getEntityManager()
                .createQuery(hql.toString(), InvoiceLine.class)
                .setParameter("business", businessId);
        if (phone != null) {
            query.setParameter("phone", phone);
        }
        if (hasName) {
            query.setParameter("accented", ACCENTED).setParameter("plain", PLAIN)
                    .setParameter("name", "%" + likeEscape(searchKey(rawName)) + "%");
        }
        List<HistoryItem> items = query.getResultList().stream().map(HistoryItem::of).toList();

        BigDecimal total = items.stream().map(HistoryItem::price).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        long invoiceCount = items.stream().map(HistoryItem::invoiceId).distinct().count();
        return new ClientHistory(items.size(), invoiceCount, total, items);
    }

    /** Trimmed, lower case and without accents, keeping ñ (research §3). */
    static String searchKey(String raw) {
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        String stripped = MARKS_BUT_TILDE.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
        return Normalizer.normalize(stripped, Normalizer.Form.NFC);
    }

    private static String likeEscape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
