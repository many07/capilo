import { HttpClient, HttpParams } from '@angular/common/http';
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

/** Same message as the server and the booking forms (spec 007, research §2). */
export const PHONE_ERROR = 'Ingresa un número de teléfono válido (de 7 a 15 dígitos).';

/** The booking phone rule: optional "+" and 7 to 15 digits once separators are removed. */
export function isValidPhone(raw: string): boolean {
  return /^\+?\d{7,15}$/.test(raw.replace(/[\s\-.()]/g, ''));
}

export interface InvoiceCreated extends InvoiceSummary {
  clientPhone: string | null;
  subtotal: number;
  itbis: number;
}

/** One invoiced service in a client's history (spec 007, contracts/rest-api.md). */
export interface HistoryItem {
  invoiceId: number;
  invoiceNumber: number;
  issuedAt: string;
  clientName: string | null;
  clientPhone: string | null;
  serviceName: string;
  price: number;
}

export interface ClientHistory {
  lineCount: number;
  invoiceCount: number;
  total: number;
  items: HistoryItem[];
}

export interface NewInvoice {
  clientName: string | null;
  clientPhone: string | null;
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

  /** Services invoiced to a client, by phone and/or name; blank values are not sent. */
  history(businessId: number, search: { phone?: string; name?: string }): Promise<ClientHistory> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(search)) {
      if (value && value.trim()) {
        params = params.set(key, value.trim());
      }
    }
    return firstValueFrom(
      this.http.get<ClientHistory>(`/api/businesses/${businessId}/client-history`, { params }),
    );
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
