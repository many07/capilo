import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { todayInPlatform } from '../core/dates';
import { apiField, apiMessage } from '../core/error.interceptor';
import { ServiceItem } from '../core/models';
import { MessageComponent } from '../shared/message.component';
import { ManagerApiService } from './manager-api.service';

/** Manual booking for appointments received by phone or in person (HU6). */
@Component({
  selector: 'app-manual-booking-page',
  imports: [FormsModule, MessageComponent],
  template: `
    <h2>Reserva manual</h2>
    <p class="muted">Registra citas que recibiste por teléfono o en persona. Quedan confirmadas al guardarlas.</p>
    <div class="card">
      <form (ngSubmit)="save()">
        <label>
          Nombre del cliente
          <input name="clientName" [(ngModel)]="clientName" maxlength="120" />
          @if (field() === 'clientName') { <span class="field-error">{{ error() }}</span> }
        </label>
        <label>
          Teléfono del cliente
          <input type="tel" name="clientPhone" [(ngModel)]="clientPhone" placeholder="809-555-1234" />
          @if (field() === 'clientPhone') { <span class="field-error">{{ error() }}</span> }
        </label>
        <label>
          Servicio
          <select name="serviceId" [(ngModel)]="serviceId" (ngModelChange)="loadSlots()">
            <option [ngValue]="null">Elige un servicio…</option>
            @for (s of activeServices(); track s.id) {
              <option [ngValue]="s.id">{{ s.name }} ({{ s.durationMinutes }} min)</option>
            }
          </select>
          @if (field() === 'serviceId') { <span class="field-error">{{ error() }}</span> }
        </label>
        <div class="form form-inline">
          <label>
            Fecha
            <input type="date" name="date" [(ngModel)]="date" [min]="today" (ngModelChange)="loadSlots()" />
          </label>
          <label>
            Hora de inicio
            <input type="time" name="time" [(ngModel)]="time" step="900" />
          </label>
        </div>
        @if (serviceId) {
          <div>
            <span class="muted">Horarios disponibles:</span>
            <div class="slots" style="margin-top: 6px">
              @for (slot of slots(); track slot) {
                <button type="button" [class.secondary]="time !== slot" (click)="time = slot">{{ slot }}</button>
              } @empty {
                <span class="muted">No hay horarios disponibles ese día.</span>
              }
            </div>
          </div>
        }
        @if (!field() || field() === 'startsAt') { <app-message [text]="error()" /> }
        <app-message [text]="notice()" kind="success" />
        <button type="submit" [disabled]="busy()">Guardar reserva</button>
      </form>
    </div>
  `,
})
export class ManualBookingPage {
  private readonly api = inject(ManagerApiService);

  readonly businessId = input.required<string>();
  readonly today = todayInPlatform();

  readonly services = signal<ServiceItem[]>([]);
  readonly activeServices = computed(() => this.services().filter((s) => s.active));
  readonly slots = signal<string[]>([]);
  readonly error = signal('');
  readonly field = signal<string | undefined>(undefined);
  readonly notice = signal('');
  readonly busy = signal(false);

  clientName = '';
  clientPhone = '';
  serviceId: number | null = null;
  date = todayInPlatform();
  time = '';

  constructor() {
    effect(() => {
      this.api
        .services(Number(this.businessId()))
        .then((s) => this.services.set(s))
        .catch((e) => this.error.set(apiMessage(e)));
    });
  }

  async loadSlots(): Promise<void> {
    if (!this.serviceId || !this.date) {
      this.slots.set([]);
      return;
    }
    try {
      this.slots.set((await this.api.availability(Number(this.businessId()), this.serviceId, this.date)).slots);
    } catch {
      this.slots.set([]);
    }
  }

  async save(): Promise<void> {
    this.error.set('');
    this.field.set(undefined);
    this.notice.set('');
    if (!this.serviceId) {
      return this.fail('serviceId', 'Selecciona un servicio del negocio que estás gestionando.');
    }
    if (!this.date || !this.time) {
      return this.fail('startsAt', 'Elige la fecha y hora de inicio.');
    }
    this.busy.set(true);
    try {
      const booking = await this.api.createManualBooking(Number(this.businessId()), {
        serviceId: this.serviceId,
        startsAt: `${this.date}T${this.time}`,
        clientName: this.clientName,
        clientPhone: this.clientPhone,
      });
      this.notice.set(
        `Reserva confirmada para ${booking.clientName}, de ${booking.startsAt.substring(11, 16)} a ${booking.endsAt.substring(11, 16)}.`,
      );
      this.clientName = '';
      this.clientPhone = '';
      this.time = '';
      await this.loadSlots();
    } catch (e) {
      // Keep everything the manager typed so the time can be adjusted (CA-21)
      this.fail(apiField(e), apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }

  private fail(field: string | undefined, message: string): void {
    this.field.set(field);
    this.error.set(message);
  }
}
