import { Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';
import { ManagerApiService } from './manager-api.service';

@Component({
  selector: 'app-quota-page',
  imports: [FormsModule, MessageComponent],
  template: `
    <h2>Cupo por hora</h2>
    <p class="muted">
      Cuántas reservas confirmadas pueden comenzar dentro de una misma hora del reloj. Por ejemplo, con cupo 2 y
      una cita confirmada a las 10:45, todavía cabe otra que empiece entre las 10:00 y las 10:59.
    </p>
    <div class="card">
      <form class="form-inline" (ngSubmit)="save()">
        <label>
          Reservas por hora
          <input
            type="number"
            name="quota"
            [ngModel]="quota()"
            (ngModelChange)="quota.set($event)"
            min="1"
            step="1"
            inputmode="numeric"
          />
        </label>
        <button type="submit" [disabled]="busy()">Guardar</button>
      </form>
      <app-message [text]="error()" />
      <app-message [text]="notice()" kind="success" />
    </div>
  `,
})
export class QuotaPage {
  private readonly api = inject(ManagerApiService);

  readonly businessId = input.required<string>();
  readonly quota = signal<number | null>(null);
  readonly error = signal('');
  readonly notice = signal('');
  readonly busy = signal(false);

  constructor() {
    effect(() => {
      this.api
        .business(Number(this.businessId()))
        .then((b) => this.quota.set(b.hourlyQuota))
        .catch((e) => this.error.set(apiMessage(e)));
    });
  }

  async save(): Promise<void> {
    this.error.set('');
    this.notice.set('');
    this.busy.set(true);
    try {
      // Sent as typed: the server rejects zero, negatives and decimals (CA-15)
      const updated = await this.api.updateQuota(Number(this.businessId()), this.quota());
      this.quota.set(updated.hourlyQuota);
      this.notice.set('Cupo actualizado.');
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }
}
