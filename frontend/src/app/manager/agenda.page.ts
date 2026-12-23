import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { addDays, timeOf, todayInPlatform } from '../core/dates';
import { apiMessage } from '../core/error.interceptor';
import { BookingItem, STATUS_LABELS } from '../core/models';
import { NewBusinessNoticeService } from '../business/new-business-notice.service';
import { MessageComponent } from '../shared/message.component';
import { ManagerApiService } from './manager-api.service';

/**
 * Pending requests (HU8) and the agenda filtered by date-time range (HU1). Right after a business is
 * created, also the default schedule notice (spec 005, CA-06).
 */
@Component({
  selector: 'app-agenda-page',
  imports: [DatePipe, FormsModule, RouterLink, MessageComponent],
  template: `
    @if (scheduleNotice()) {
      <div class="card" role="status">
        <p style="margin-top: 0">
          Tu negocio abre todos los días de 9:00 a.m. a 6:00 p.m. Cámbialo en Horarios si no es tu
          horario real.
        </p>
        <a [routerLink]="['/gestion', businessId(), 'horarios']">Ir a Horarios</a>
      </div>
    }
    <h2>Solicitudes pendientes</h2>
    <app-message [text]="error()" />
    @for (b of pending(); track b.id) {
      <div class="card">
        <div class="row spread">
          <strong>{{ b.clientName }}</strong>
          <a [href]="'tel:' + b.clientPhone">{{ b.clientPhone }}</a>
        </div>
        <div>{{ b.serviceName ?? 'Sin servicio indicado' }}</div>
        <div class="muted">{{ b.startsAt | date: 'EEE d MMM y' }} · {{ timeOf(b.startsAt) }} – {{ timeOf(b.endsAt) }}</div>
        <app-message [text]="itemErrors()[b.id]" />
        <div class="row" style="margin-top: 8px">
          <button type="button" (click)="approve(b)">Aprobar</button>
          <button type="button" class="danger" (click)="reject(b)">Rechazar</button>
        </div>
      </div>
    } @empty {
      <p class="muted">No hay solicitudes pendientes.</p>
    }

    <h2>Agenda</h2>
    <div class="card">
      <form class="form-inline" (ngSubmit)="loadAgenda()">
        <label>
          Desde
          <input type="datetime-local" name="from" [(ngModel)]="from" step="900" />
        </label>
        <label>
          Hasta
          <input type="datetime-local" name="to" [(ngModel)]="to" step="900" />
        </label>
        <button type="submit">Filtrar</button>
      </form>
    </div>

    @if (agenda().length === 0) {
      <p class="muted">No hay reservas ni solicitudes en ese rango.</p>
    } @else {
      <table class="desktop-only">
        <thead>
          <tr><th>Cliente</th><th>Teléfono</th><th>Servicio</th><th>Inicio</th><th>Fin</th><th>Estado</th></tr>
        </thead>
        <tbody>
          @for (b of agenda(); track b.id) {
            <tr>
              <td>{{ b.clientName }}</td>
              <td><a [href]="'tel:' + b.clientPhone">{{ b.clientPhone }}</a></td>
              <td>{{ b.serviceName ?? 'Sin servicio indicado' }}</td>
              <td>{{ b.startsAt | date: 'EEE d MMM, HH:mm' }}</td>
              <td>{{ b.endsAt | date: 'EEE d MMM, HH:mm' }}</td>
              <td><span class="badge" [class]="b.status">{{ labels[b.status] }}</span></td>
            </tr>
          }
        </tbody>
      </table>
      <div class="mobile-only">
        @for (b of agenda(); track b.id) {
          <div class="card">
            <div class="row spread">
              <strong>{{ b.clientName }}</strong>
              <span class="badge" [class]="b.status">{{ labels[b.status] }}</span>
            </div>
            <div><a [href]="'tel:' + b.clientPhone">{{ b.clientPhone }}</a> · {{ b.serviceName ?? 'Sin servicio indicado' }}</div>
            <div class="muted">{{ b.startsAt | date: 'EEE d MMM' }} · {{ timeOf(b.startsAt) }} – {{ timeOf(b.endsAt) }}</div>
          </div>
        }
      </div>
    }
  `,
})
export class AgendaPage {
  private readonly api = inject(ManagerApiService);
  private readonly notice = inject(NewBusinessNoticeService);

  readonly businessId = input.required<string>();
  readonly labels = STATUS_LABELS;
  readonly timeOf = timeOf;

  readonly pending = signal<BookingItem[]>([]);
  readonly agenda = signal<BookingItem[]>([]);
  readonly error = signal('');
  readonly itemErrors = signal<Record<number, string>>({});
  /** Shown once, only on the first visit after creating the business (CA-06, CA-08). */
  readonly scheduleNotice = signal(false);

  from = `${todayInPlatform()}T00:00`;
  to = `${addDays(todayInPlatform(), 1)}T00:00`;

  constructor() {
    effect(() => {
      this.businessId();
      this.scheduleNotice.set(this.notice.take(this.bid()));
      this.refresh();
    });
  }

  approve(booking: BookingItem): Promise<void> {
    return this.decide(booking, () => this.api.approve(this.bid(), booking.id));
  }

  reject(booking: BookingItem): Promise<void> {
    return this.decide(booking, () => this.api.reject(this.bid(), booking.id));
  }

  async loadAgenda(): Promise<void> {
    this.error.set('');
    if (this.from && this.to && this.to <= this.from) {
      this.error.set('La fecha y hora "Hasta" debe ser posterior a "Desde".');
      return;
    }
    try {
      this.agenda.set(await this.api.bookings(this.bid(), { from: this.from, to: this.to }));
    } catch (e) {
      this.error.set(apiMessage(e));
    }
  }

  private async decide(booking: BookingItem, action: () => Promise<unknown>): Promise<void> {
    this.itemErrors.update((errors) => ({ ...errors, [booking.id]: '' }));
    try {
      await action();
      await this.refresh();
    } catch (e) {
      // The request stays pending; show why next to it (CA-26)
      this.itemErrors.update((errors) => ({ ...errors, [booking.id]: apiMessage(e) }));
    }
  }

  private async refresh(): Promise<void> {
    try {
      this.pending.set(await this.api.bookings(this.bid(), { status: 'PENDING' }));
    } catch (e) {
      this.error.set(apiMessage(e));
    }
    await this.loadAgenda();
  }

  private bid(): number {
    return Number(this.businessId());
  }
}
