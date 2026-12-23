import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';

import { timeOf } from '../core/dates';
import { apiMessage } from '../core/error.interceptor';
import { STATUS_LABELS } from '../core/models';
import { MessageComponent } from '../shared/message.component';
import { PublicApiService, RequestStatus } from './public-api.service';

/** Status of a client request, reachable only with its secret link (RF-34). */
@Component({
  selector: 'app-request-status-page',
  imports: [DatePipe, MessageComponent],
  template: `
    <h1>Tu solicitud</h1>
    @if (request(); as r) {
      <div class="card">
        <p><span class="badge" [class]="r.status">{{ labels[r.status] }}</span></p>
        <p><strong>{{ r.businessName }}</strong></p>
        <p>{{ r.serviceName ?? 'Sin servicio indicado' }}</p>
        <p>{{ r.startsAt | date: 'EEEE d MMMM y' }} · {{ timeOf(r.startsAt) }} – {{ timeOf(r.endsAt) }}</p>
        @switch (r.status) {
          @case ('PENDING') { <p class="muted">El negocio todavía no ha respondido. Vuelve a abrir este enlace más tarde.</p> }
          @case ('CONFIRMED') { <p>¡Tu cita está confirmada! Te esperamos.</p> }
          @case ('REJECTED') { <p>El negocio no pudo atender esta solicitud. Puedes pedir otro horario.</p> }
        }
      </div>
    } @else {
      <app-message [text]="error()" />
    }
  `,
})
export class RequestStatusPage {
  private readonly api = inject(PublicApiService);

  /** From the :token route parameter. */
  readonly token = input.required<string>();
  readonly labels = STATUS_LABELS;
  readonly timeOf = timeOf;

  readonly request = signal<RequestStatus | null>(null);
  readonly error = signal('');

  constructor() {
    effect(() => {
      this.api
        .status(this.token())
        .then((r) => this.request.set(r))
        .catch((e) => this.error.set(apiMessage(e)));
    });
  }
}
