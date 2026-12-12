package com.capilo.billing;

import jakarta.enterprise.context.ApplicationScoped;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

/**
 * Renders a saved invoice as a letter-size PDF (spec 006, research §1). Reads only the saved
 * copies, so the same invoice always gives the same content (CA-13).
 */
@ApplicationScoped
public class InvoicePdf {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy h:mm a", Locale.forLanguageTag("es-DO"));

    private static final Font TITLE = new Font(Font.HELVETICA, 18, Font.BOLD);
    private static final Font BOLD = new Font(Font.HELVETICA, 11, Font.BOLD);
    private static final Font NORMAL = new Font(Font.HELVETICA, 11, Font.NORMAL);
    private static final Font SMALL = new Font(Font.HELVETICA, 9, Font.NORMAL);

    public byte[] render(Invoice invoice) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.LETTER, 54, 54, 54, 54);
        PdfWriter.getInstance(document, out);
        document.open();

        document.add(new Paragraph("Factura N.º " + invoice.number, TITLE));
        document.add(new Paragraph(DATE_TIME.format(invoice.issuedAt), NORMAL));
        document.add(spacer());

        document.add(new Paragraph(invoice.businessName, BOLD));
        document.add(new Paragraph(invoice.businessAddress, NORMAL));
        if (invoice.businessRnc != null) {
            document.add(new Paragraph("RNC " + invoice.businessRnc, NORMAL));
        }
        if (invoice.clientName != null) {
            document.add(spacer());
            document.add(new Paragraph("Cliente: " + invoice.clientName, NORMAL));
        }
        document.add(spacer());

        PdfPTable lines = new PdfPTable(new float[] {3f, 1f});
        lines.setWidthPercentage(100);
        lines.addCell(cell("Servicio", BOLD, Element.ALIGN_LEFT, Rectangle.BOTTOM));
        lines.addCell(cell("Precio", BOLD, Element.ALIGN_RIGHT, Rectangle.BOTTOM));
        for (InvoiceLine line : invoice.lines) {
            lines.addCell(cell(line.serviceName, NORMAL, Element.ALIGN_LEFT, Rectangle.NO_BORDER));
            lines.addCell(cell(money(line.price), NORMAL, Element.ALIGN_RIGHT, Rectangle.NO_BORDER));
        }
        lines.addCell(cell("Subtotal sin ITBIS", NORMAL, Element.ALIGN_RIGHT, Rectangle.TOP));
        lines.addCell(cell(money(invoice.subtotal), NORMAL, Element.ALIGN_RIGHT, Rectangle.TOP));
        lines.addCell(cell("ITBIS (18 %)", NORMAL, Element.ALIGN_RIGHT, Rectangle.NO_BORDER));
        lines.addCell(cell(money(invoice.itbis), NORMAL, Element.ALIGN_RIGHT, Rectangle.NO_BORDER));
        lines.addCell(cell("Total", BOLD, Element.ALIGN_RIGHT, Rectangle.NO_BORDER));
        lines.addCell(cell(money(invoice.total), BOLD, Element.ALIGN_RIGHT, Rectangle.NO_BORDER));
        document.add(lines);

        document.add(spacer());
        document.add(new Paragraph("Los precios incluyen ITBIS.", SMALL));
        document.add(new Paragraph("Documento sin valor fiscal", SMALL));
        document.close();
        return out.toByteArray();
    }

    /** RD$ 1,500.00 — grouping and decimals as in the rest of the app. */
    static String money(BigDecimal amount) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US));
        return "RD$ " + format.format(amount);
    }

    private static PdfPCell cell(String text, Font font, int align, int border) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(align);
        cell.setBorder(border);
        cell.setPaddingTop(4);
        cell.setPaddingBottom(6);
        return cell;
    }

    private static Paragraph spacer() {
        return new Paragraph(" ", SMALL);
    }
}
