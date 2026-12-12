import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** An invoice in the list (spec 006, contracts/rest-api.md). */
export interface InvoiceSummary {
  id: number;
  number: number;
  issuedAt: string;
  clientName: string | null;
  total: number;
}

export interface InvoiceCreated extends InvoiceSummary {
  subtotal: number;
  itbis: number;
}

export interface NewInvoice {
  clientName: string | null;
  lines: { serviceId: number; price: number }[];
}

/** Prices include ITBIS: subtotal = total ÷ 1.18 rounded half up, in whole cents (research §3). */
export function itbisBreakdown(totalCents: number): { subtotalCents: number; itbisCents: number } {
  const subtotalCents = Math.floor((totalCents * 100 + 59) / 118);
  return { subtotalCents, itbisCents: totalCents - subtotalCents };
}

/** Client for /api/businesses/{id}/invoices. */
@Injectable({ providedIn: 'root' })
export class InvoiceApiService {
  private readonly http = inject(HttpClient);

  list(businessId: number): Promise<InvoiceSummary[]> {
    return firstValueFrom(this.http.get<InvoiceSummary[]>(this.base(businessId)));
  }

  create(businessId: number, input: NewInvoice): Promise<InvoiceCreated> {
    return firstValueFrom(this.http.post<InvoiceCreated>(this.base(businessId), input));
  }

  /** Downloads the PDF with the file name the server chose in Content-Disposition (research §6). */
  async download(businessId: number, invoiceId: number): Promise<void> {
    const response = await firstValueFrom(
      this.http.get(`${this.base(businessId)}/${invoiceId}/pdf`, {
        observe: 'response',
        responseType: 'blob',
      }),
    );
    const disposition = response.headers.get('Content-Disposition') ?? '';
    const fileName = /filename="([^"]+)"/.exec(disposition)?.[1] ?? 'factura.pdf';
    const url = URL.createObjectURL(response.body as Blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = fileName;
    document.body.appendChild(link);
    link.click();
    link.remove();
    // Give the browser time to start the download before releasing the file.
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  private base(businessId: number): string {
    return `/api/businesses/${businessId}/invoices`;
  }
}
