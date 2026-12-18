import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';

import { apiField, apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';
import { ClientHistory, HistoryItem, InvoiceApiService, PHONE_ERROR, isValidPhone } from './invoice-api.service';

/** Services invoiced to a client, found by phone and/or name (spec 007, US2 and US3). */
@Component({
  selector: 'app-client-history-page',
  imports: [CurrencyPipe, DatePipe, MessageComponent],
  template: `
    <h2>Historial de clientes</h2>
    <p class="muted">Busca los servicios facturados a un cliente por su teléfono, su nombre o ambos.</p>

    <form class="card form" (submit)="$event.preventDefault(); search()">
      <label>
        Teléfono del cliente
        <input type="tel" name="phone" [value]="phone()" (input)="phone.set($any($event.target).value)"
               placeholder="809-555-1234" />
      </label>
      @if (phoneError()) {
        <span class="field-error">{{ phoneError() }}</span>
      }
      <label>
        Nombre del cliente
        <input name="name" [value]="name()" (input)="name.set($any($event.target).value)" maxlength="120"
               placeholder="Ej.: María" />
      </label>
      <app-message [text]="error()" />
      <div class="row">
        <button type="submit" [disabled]="busy()">{{ busy() ? 'Buscando…' : 'Buscar' }}</button>
      </div>
    </form>

    @if (result(); as r) {
      @if (r.items.length === 0) {
        <p class="muted">No hay servicios facturados para esta búsqueda.</p>
      } @else {
        <p class="history-summary">
          <strong>{{ summary() }}</strong> · Total {{ r.total | currency: 'DOP' : 'RD$ ' : '1.2-2' }}
        </p>
        <table class="desktop-only">
          <thead>
            <tr><th>Fecha</th><th>N.º</th><th>Servicio</th><th>Precio</th><th>Cliente</th><th>Teléfono</th></tr>
          </thead>
          <tbody>
            @for (item of r.items; track $index) {
              <tr>
                <td>{{ item.issuedAt | date: dateFormat }}</td>
                <td>
                  <button type="button" class="secondary" [disabled]="downloading() === item.invoiceId"
                          [attr.aria-label]="'Descargar factura N.º ' + item.invoiceNumber"
                          (click)="download(item)">{{ item.invoiceNumber }}</button>
                </td>
                <td>{{ item.serviceName }}</td>
                <td>{{ item.price | currency: 'DOP' : 'RD$ ' : '1.2-2' }}</td>
                <td>{{ item.clientName ?? '—' }}</td>
                <td>{{ item.clientPhone ?? '—' }}</td>
              </tr>
            }
          </tbody>
        </table>
        <div class="mobile-only">
          @for (item of r.items; track $index) {
            <div class="card">
              <div class="row spread">
                <strong>{{ item.serviceName }}</strong>
                <strong>{{ item.price | currency: 'DOP' : 'RD$ ' : '1.2-2' }}</strong>
              </div>
              <div class="muted">{{ item.issuedAt | date: dateFormat }}</div>
              <div class="muted">{{ item.clientName ?? '—' }} · {{ item.clientPhone ?? '—' }}</div>
              <button type="button" class="secondary" [disabled]="downloading() === item.invoiceId"
                      (click)="download(item)">Factura N.º {{ item.invoiceNumber }}</button>
            </div>
          }
        </div>
      }
    }
  `,
})
export class ClientHistoryPage {
  private readonly api = inject(InvoiceApiService);

  /** From the parent :businessId route parameter. */
  readonly businessId = input.required<string>();

  /** Same format as the invoice list and the PDF (spec 006, research §1). */
  readonly dateFormat = 'dd/MM/yyyy h:mm a';
  readonly phone = signal('');
  readonly name = signal('');
  readonly phoneError = signal('');
  readonly error = signal('');
  readonly busy = signal(false);
  readonly downloading = signal<number | null>(null);
  /** Null until the first search (nothing is shown before searching). */
  readonly result = signal<ClientHistory | null>(null);

  readonly summary = computed(() => {
    const r = this.result();
    if (!r) {
      return '';
    }
    const services = r.lineCount === 1 ? '1 servicio' : `${r.lineCount} servicios`;
    const invoices = r.invoiceCount === 1 ? '1 factura' : `${r.invoiceCount} facturas`;
    return `${services} en ${invoices}`;
  });

  constructor() {
    // Switching business clears the previous business's results.
    effect(() => {
      this.businessId();
      this.result.set(null);
      this.error.set('');
      this.phoneError.set('');
    });
  }

  async search(): Promise<void> {
    if (this.busy()) {
      return;
    }
    this.error.set('');
    this.phoneError.set('');
    const phone = this.phone().trim();
    const name = this.name().trim();
    if (!phone && !name) {
      this.error.set('Escribe el teléfono o el nombre del cliente.');
      return;
    }
    if (phone && !isValidPhone(phone)) {
      this.phoneError.set(PHONE_ERROR);
      return;
    }
    this.busy.set(true);
    try {
      this.result.set(await this.api.history(Number(this.businessId()), { phone, name }));
    } catch (e) {
      if (apiField(e) === 'phone') {
        this.phoneError.set(apiMessage(e));
      } else {
        this.error.set(apiMessage(e));
      }
    } finally {
      this.busy.set(false);
    }
  }

  async download(item: HistoryItem): Promise<void> {
    this.error.set('');
    this.downloading.set(item.invoiceId);
    try {
      await this.api.download(Number(this.businessId()), item.invoiceId);
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.downloading.set(null);
    }
  }
}
