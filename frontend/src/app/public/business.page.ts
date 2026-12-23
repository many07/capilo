import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { todayInPlatform } from '../core/dates';
import { apiField, apiMessage } from '../core/error.interceptor';
import { ServiceItem } from '../core/models';
import { MessageComponent } from '../shared/message.component';
import { PublicApiService, PublicBusiness } from './public-api.service';

/**
 * Public booking page of a business: optional service → date and time → name and phone → done.
 * Without a service the booking takes 1 hour (spec 008).
 */
@Component({
  selector: 'app-business-page',
  imports: [ReactiveFormsModule, CurrencyPipe, DatePipe, MessageComponent],
  template: `
    @if (notFound()) {
      <h1>Negocio no encontrado</h1>
      <p>Revisa el enlace que te compartieron.</p>
    } @else if (business(); as b) {
      <h1>{{ b.name }}</h1>

      @if (statusLink()) {
        <div class="card">
          <app-message
            kind="success"
            text="Recibimos tu solicitud. Está a la espera de aprobación del negocio."
          />
          <p>
            <strong>{{ service()?.name ?? 'Sin servicio indicado' }}</strong> ·
            {{ date() | date: 'EEEE d MMMM y' }} ·
            {{ slot() }}
          </p>
          <p>Guarda este enlace para consultar si tu cita fue confirmada:</p>
          <p>
            <a [href]="statusLink()">{{ statusLink() }}</a>
          </p>
          <div class="row">
            <button type="button" (click)="copyLink()">
              {{ copied() ? '¡Copiado!' : 'Copiar enlace' }}
            </button>
            <button type="button" class="secondary" (click)="restart()">Pedir otra cita</button>
          </div>
        </div>
      } @else {
        <h2>1. Elige un servicio (opcional)</h2>
        <p class="muted">Si no eliges uno, reservamos 1 hora.</p>
        @for (s of b.services; track s.id) {
          <button
            type="button"
            class="card service-option"
            [class.selected]="service()?.id === s.id"
            (click)="chooseService(s)"
          >
            <span
              ><strong>{{ s.name }}</strong></span
            >
            <span class="muted">
              {{ s.durationMinutes }} min aprox. ·
              @if (s.price === null) {
                Precio a consultar
              } @else {
                {{ s.price === 0 ? 'Gratis' : (s.price | currency: 'DOP' : 'RD$ ' : '1.0-2') }}
              }
            </span>
          </button>
        } @empty {
          <p class="muted">Este negocio todavía no tiene servicios disponibles.</p>
        }
        @if (service()) {
          <button type="button" class="secondary" (click)="clearService()">Quitar servicio</button>
        }

        <h2>2. Elige fecha y hora</h2>
        <label>
          Fecha
          <input
            type="date"
            [min]="today"
            [value]="date()"
            (change)="chooseDate($any($event.target).value)"
          />
        </label>
        @if (loadingSlots()) {
          <p class="muted">Buscando horarios…</p>
        } @else {
          <div class="slots" style="margin-top: 12px">
            @for (time of slots(); track time) {
              <button
                type="button"
                [class.secondary]="slot() !== time"
                [class.selected]="slot() === time"
                (click)="slot.set(time)"
              >
                {{ time }}
              </button>
            } @empty {
              <p class="muted">No hay horarios disponibles ese día. Prueba con otra fecha.</p>
            }
          </div>
        }

        @if (slot()) {
          <h2>3. Tus datos</h2>
          <div class="card">
            <form [formGroup]="form" (ngSubmit)="submit()">
              <label>
                Nombre completo
                <input formControlName="clientName" maxlength="120" autocomplete="name" />
                @if (field() === 'clientName') {
                  <span class="field-error">{{ error() }}</span>
                }
              </label>
              <label>
                Teléfono
                <input
                  type="tel"
                  formControlName="clientPhone"
                  autocomplete="tel"
                  placeholder="809-555-1234"
                />
                @if (field() === 'clientPhone') {
                  <span class="field-error">{{ error() }}</span>
                }
              </label>
              @if (field() !== 'clientName' && field() !== 'clientPhone') {
                <app-message [text]="error()" />
              }
              <button type="submit" [disabled]="busy()">Solicitar cita</button>
            </form>
          </div>
        }
      }
    } @else {
      <app-message [text]="error()" />
    }
  `,
  styles: `
    .service-option {
      width: 100%;
      display: grid;
      gap: 4px;
      text-align: left;
      justify-items: start;
      color: inherit;
      background: var(--color-surface);
      border-color: var(--color-border);
      font-weight: 400;
    }
    .service-option:hover,
    .service-option.selected {
      background: #f6edf2;
      border-color: var(--color-primary);
    }
  `,
})
export class BusinessPage {
  private readonly api = inject(PublicApiService);

  /** From the :slug route parameter. */
  readonly slug = input.required<string>();
  readonly today = todayInPlatform();

  readonly business = signal<PublicBusiness | null>(null);
  readonly notFound = signal(false);
  readonly service = signal<ServiceItem | null>(null);
  readonly date = signal(this.today);
  readonly slots = signal<string[]>([]);
  readonly slot = signal<string | null>(null);
  readonly loadingSlots = signal(false);
  readonly statusLink = signal('');
  readonly copied = signal(false);
  readonly error = signal('');
  readonly field = signal<string | undefined>(undefined);
  readonly busy = signal(false);

  readonly form = inject(FormBuilder).nonNullable.group({
    clientName: ['', Validators.required],
    clientPhone: ['', Validators.required],
  });

  constructor() {
    effect(() => {
      const slug = this.slug();
      this.api
        .business(slug)
        .then((b) => {
          this.business.set(b);
          this.loadSlots(); // times are shown right away, with or without a service (spec 008)
        })
        .catch((e) => {
          if (e instanceof HttpErrorResponse && e.status === 404) {
            this.notFound.set(true);
          } else {
            this.error.set(apiMessage(e));
          }
        });
    });
  }

  /** Tapping the chosen service again removes it (spec 008, CA-07). */
  chooseService(service: ServiceItem): void {
    this.service.set(this.service()?.id === service.id ? null : service);
    this.loadSlots();
  }

  clearService(): void {
    this.service.set(null);
    this.loadSlots();
  }

  chooseDate(date: string): void {
    if (date) {
      this.date.set(date);
      this.loadSlots();
    }
  }

  async submit(): Promise<void> {
    this.error.set('');
    this.field.set(undefined);
    const { clientName, clientPhone } = this.form.getRawValue();
    if (!clientName.trim()) {
      return this.fail('clientName', 'Ingresa tu nombre completo.');
    }
    if (!/^\+?\d{7,15}$/.test(clientPhone.replace(/[\s\-.()]/g, ''))) {
      return this.fail('clientPhone', 'Ingresa un número de teléfono válido (de 7 a 15 dígitos).');
    }
    this.busy.set(true);
    try {
      const created = await this.api.request(this.slug(), {
        serviceId: this.service()?.id ?? null,
        startsAt: `${this.date()}T${this.slot()}`,
        clientName,
        clientPhone,
      });
      this.statusLink.set(`${location.origin}/solicitud/${created.statusToken}`);
    } catch (e) {
      this.fail(apiField(e), apiMessage(e));
      if (e instanceof HttpErrorResponse && e.status === 409) {
        this.loadSlots();
      }
    } finally {
      this.busy.set(false);
    }
  }

  async copyLink(): Promise<void> {
    await navigator.clipboard.writeText(this.statusLink());
    this.copied.set(true);
  }

  restart(): void {
    this.statusLink.set('');
    this.copied.set(false);
    this.slot.set(null);
    this.form.reset();
    this.loadSlots();
  }

  private fail(field: string | undefined, message: string): void {
    this.field.set(field);
    this.error.set(message);
  }

  private async loadSlots(): Promise<void> {
    this.slot.set(null);
    this.loadingSlots.set(true);
    try {
      const serviceId = this.service()?.id ?? null;
      this.slots.set((await this.api.availability(this.slug(), serviceId, this.date())).slots);
    } catch (e) {
      this.slots.set([]);
      this.error.set(apiMessage(e));
    } finally {
      this.loadingSlots.set(false);
    }
  }
}
