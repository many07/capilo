import { CurrencyPipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { apiField, apiMessage } from '../core/error.interceptor';
import { ServiceItem } from '../core/models';
import { MessageComponent } from '../shared/message.component';
import { InvoiceApiService, PHONE_ERROR, isValidPhone, itbisBreakdown } from './invoice-api.service';
import { ManagerApiService } from '../manager/manager-api.service';

/** One line being built; the price is kept as typed so the person sees what to fix (CA-07). */
interface DraftLine {
  key: number;
  serviceId: number;
  name: string;
  price: string;
}

const MAX_LINES = 100;
const MAX_CENTS = 9_999_999_999; // RD$ 99,999,999.99, the limit of Servicios
const PRICE = /^\d+(\.\d{1,2})?$/;

/** Price in whole cents, or an error message (same rules as the server, research §5). */
function parsePrice(raw: string): number | string {
  const value = raw.trim();
  if (value === '') {
    return 'Escribe el precio de este servicio.';
  }
  if (!PRICE.test(value)) {
    return 'El precio debe ser cero o mayor, con máximo dos decimales.';
  }
  const [whole, decimals = ''] = value.split('.');
  const cents = Number(whole) * 100 + Number(decimals.padEnd(2, '0'));
  return cents > MAX_CENTS ? 'El precio debe ser cero o mayor, con máximo dos decimales.' : cents;
}

/** Build an invoice from the active services and generate it (spec 006, US1 and US2). */
@Component({
  selector: 'app-new-invoice-page',
  imports: [RouterLink, CurrencyPipe, MessageComponent],
  template: `
    <h2>Nueva factura</h2>

    @if (loaded() && services().length === 0) {
      <div class="card">
        <p>Este negocio no tiene servicios activos para facturar.</p>
        <a [routerLink]="['/gestion', businessId(), 'servicios']">Ir a Servicios</a>
      </div>
    } @else if (loaded()) {
      <div class="card">
        <label>
          Cliente (opcional)
          <input [value]="clientName()" (input)="clientName.set($any($event.target).value)" maxlength="120" />
        </label>
        @if (clientError()) {
          <span class="field-error">{{ clientError() }}</span>
        }
        <label>
          Teléfono del cliente (opcional)
          <input type="tel" [value]="clientPhone()" (input)="clientPhone.set($any($event.target).value)"
                 placeholder="809-555-1234" />
        </label>
        @if (phoneError()) {
          <span class="field-error">{{ phoneError() }}</span>
        }

        <div class="invoice-add">
          <label>
            Servicio
            <select #picker>
              @for (s of services(); track s.id) {
                <option [value]="s.id">{{ s.name }}</option>
              }
            </select>
          </label>
          <button type="button" class="secondary" [disabled]="lines().length >= maxLines"
                  (click)="add(+picker.value)">Agregar</button>
        </div>
      </div>

      @if (lines().length === 0) {
        <p class="muted">Agrega al menos un servicio.</p>
      }
      @for (line of lines(); track line.key; let i = $index) {
        <div class="card invoice-line">
          <strong>{{ line.name }}</strong>
          <div class="row">
            <label>
              Precio (RD$)
              <input [value]="line.price" (input)="setPrice(line.key, $any($event.target).value)"
                     inputmode="decimal" placeholder="0.00" [attr.aria-label]="'Precio de ' + line.name" />
            </label>
            <button type="button" class="secondary" (click)="remove(line.key)">Quitar</button>
          </div>
          @if (lineError(i, line)) {
            <span class="field-error">{{ lineError(i, line) }}</span>
          }
        </div>
      }

      <div class="card invoice-totals">
        <div class="row spread"><span>Subtotal sin ITBIS</span><span>{{ totals().subtotal | currency: 'DOP' : 'RD$ ' : '1.2-2' }}</span></div>
        <div class="row spread"><span>ITBIS (18 %)</span><span>{{ totals().itbis | currency: 'DOP' : 'RD$ ' : '1.2-2' }}</span></div>
        <div class="row spread"><strong>Total</strong><strong>{{ totals().total | currency: 'DOP' : 'RD$ ' : '1.2-2' }}</strong></div>
        <p class="muted">Los precios incluyen ITBIS.</p>
      </div>

      <app-message [text]="error()" />
      <div class="row">
        <button type="button" [disabled]="!valid() || busy()" (click)="generate()">
          {{ busy() ? 'Generando…' : 'Generar factura' }}
        </button>
        <a class="button secondary" [routerLink]="listLink()">Cancelar</a>
      </div>
    }
    @if (!loaded()) {
      <app-message [text]="error()" />
    }
  `,
})
export class NewInvoicePage {
  private readonly managerApi = inject(ManagerApiService);
  private readonly api = inject(InvoiceApiService);
  private readonly router = inject(Router);

  /** From the parent :businessId route parameter. */
  readonly businessId = input.required<string>();

  readonly maxLines = MAX_LINES;
  readonly listLink = computed(() => ['/gestion', this.businessId(), 'facturas']);
  readonly services = signal<ServiceItem[]>([]);
  readonly loaded = signal(false);
  readonly clientName = signal('');
  readonly clientPhone = signal('');
  readonly phoneError = signal('');
  readonly lines = signal<DraftLine[]>([]);
  readonly busy = signal(false);
  readonly error = signal('');
  readonly clientError = signal('');
  /** Server errors by line index (field lines[i].price). */
  readonly serverLineErrors = signal<Record<number, string>>({});

  private nextKey = 1;

  readonly prices = computed(() => this.lines().map((l) => parsePrice(l.price)));
  readonly valid = computed(
    () => this.lines().length > 0 && this.prices().every((p) => typeof p === 'number'),
  );
  readonly totals = computed(() => {
    const totalCents = this.prices().reduce<number>((sum, p) => sum + (typeof p === 'number' ? p : 0), 0);
    const { subtotalCents, itbisCents } = itbisBreakdown(totalCents);
    return { total: totalCents / 100, subtotal: subtotalCents / 100, itbis: itbisCents / 100 };
  });

  constructor() {
    effect(() => {
      this.businessId();
      this.load();
    });
  }

  add(serviceId: number): void {
    const service = this.services().find((s) => s.id === serviceId);
    if (!service || this.lines().length >= MAX_LINES) {
      return;
    }
    // Each line starts with the service price, or empty when it has none (CA-02, CA-03).
    const price = service.price === null ? '' : String(service.price);
    this.lines.update((lines) => [...lines, { key: this.nextKey++, serviceId, name: service.name, price }]);
    this.serverLineErrors.set({});
  }

  remove(key: number): void {
    this.lines.update((lines) => lines.filter((l) => l.key !== key));
    this.serverLineErrors.set({});
  }

  setPrice(key: number, price: string): void {
    this.lines.update((lines) => lines.map((l) => (l.key === key ? { ...l, price } : l)));
    this.serverLineErrors.set({});
  }

  lineError(index: number, line: DraftLine): string {
    const parsed = parsePrice(line.price);
    return typeof parsed === 'string' ? parsed : (this.serverLineErrors()[index] ?? '');
  }

  async generate(): Promise<void> {
    if (!this.valid() || this.busy()) {
      return;
    }
    this.error.set('');
    this.clientError.set('');
    this.phoneError.set('');
    const phone = this.clientPhone().trim();
    if (phone && !isValidPhone(phone)) {
      this.phoneError.set(PHONE_ERROR);
      return;
    }
    this.busy.set(true);
    const businessId = Number(this.businessId());
    try {
      const created = await this.api.create(businessId, {
        clientName: this.clientName().trim() || null,
        clientPhone: phone || null,
        lines: this.lines().map((l, i) => ({ serviceId: l.serviceId, price: (this.prices()[i] as number) / 100 })),
      });
      const notice = `Factura N.º ${created.number} generada.`;
      try {
        await this.api.download(businessId, created.id);
      } catch {
        // Saved anyway: it can be downloaded again from the list.
      }
      await this.router.navigate(this.listLink(), { state: { notice } });
    } catch (e) {
      const field = apiField(e);
      const match = field ? /^lines\[(\d+)\]\.price$/.exec(field) : null;
      if (match) {
        this.serverLineErrors.set({ [Number(match[1])]: apiMessage(e) });
      } else if (field === 'clientPhone') {
        this.phoneError.set(apiMessage(e));
      } else if (field === 'clientName') {
        this.clientError.set(apiMessage(e));
      } else {
        this.error.set(apiMessage(e));
      }
    } finally {
      this.busy.set(false);
    }
  }

  private async load(): Promise<void> {
    try {
      const all = await this.managerApi.services(Number(this.businessId()));
      this.services.set(all.filter((s) => s.active));
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.loaded.set(true);
    }
  }
}
