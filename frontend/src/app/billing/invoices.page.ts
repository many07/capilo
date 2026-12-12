import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';
import { InvoiceApiService, InvoiceSummary } from './invoice-api.service';

/** Invoices of the business, newest first, each downloadable again (spec 006, US3). */
@Component({
  selector: 'app-invoices-page',
  imports: [RouterLink, CurrencyPipe, DatePipe, MessageComponent],
  template: `
    <div class="row spread">
      <h2>Facturas</h2>
      <a class="button" [routerLink]="['/gestion', businessId(), 'facturas', 'nueva']">Nueva factura</a>
    </div>
    <app-message [text]="notice()" kind="success" />
    <app-message [text]="error()" />

    @if (loaded() && invoices().length === 0) {
      <p class="muted">Aún no has generado facturas.</p>
    } @else if (invoices().length > 0) {
      <table class="desktop-only">
        <thead>
          <tr><th>N.º</th><th>Fecha</th><th>Cliente</th><th>Total</th><th></th></tr>
        </thead>
        <tbody>
          @for (invoice of invoices(); track invoice.id) {
            <tr>
              <td>{{ invoice.number }}</td>
              <td>{{ invoice.issuedAt | date: dateFormat }}</td>
              <td>{{ invoice.clientName ?? '—' }}</td>
              <td>{{ invoice.total | currency: 'DOP' : 'RD$ ' : '1.2-2' }}</td>
              <td>
                <button type="button" class="secondary" [disabled]="downloading() === invoice.id"
                        (click)="download(invoice)">Descargar</button>
              </td>
            </tr>
          }
        </tbody>
      </table>
      <div class="mobile-only">
        @for (invoice of invoices(); track invoice.id) {
          <div class="card">
            <div class="row spread">
              <strong>Factura N.º {{ invoice.number }}</strong>
              <strong>{{ invoice.total | currency: 'DOP' : 'RD$ ' : '1.2-2' }}</strong>
            </div>
            <div class="muted">{{ invoice.issuedAt | date: dateFormat }} · {{ invoice.clientName ?? '—' }}</div>
            <button type="button" class="secondary" [disabled]="downloading() === invoice.id"
                    (click)="download(invoice)">Descargar</button>
          </div>
        }
      </div>
    }
  `,
})
export class InvoicesPage {
  private readonly api = inject(InvoiceApiService);

  /** From the parent :businessId route parameter. */
  readonly businessId = input.required<string>();

  /** Same text as the PDF, e.g. "12/12/2026 10:15 a. m." with the es-DO locale (research §1). */
  readonly dateFormat = 'dd/MM/yyyy h:mm a';
  readonly invoices = signal<InvoiceSummary[]>([]);
  readonly loaded = signal(false);
  readonly downloading = signal<number | null>(null);
  readonly error = signal('');
  /** Set by "Nueva factura" after generating one (research §6). */
  readonly notice = signal<string>((history.state as { notice?: string } | null)?.notice ?? '');

  constructor() {
    effect(() => {
      this.businessId();
      this.load();
    });
  }

  async download(invoice: InvoiceSummary): Promise<void> {
    this.error.set('');
    this.downloading.set(invoice.id);
    try {
      await this.api.download(Number(this.businessId()), invoice.id);
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.downloading.set(null);
    }
  }

  private async load(): Promise<void> {
    try {
      this.invoices.set(await this.api.list(Number(this.businessId())));
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.loaded.set(true);
    }
  }
}
