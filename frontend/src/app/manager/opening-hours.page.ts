import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { apiMessage } from '../core/error.interceptor';
import { WEEKDAYS } from '../core/models';
import { MessageComponent } from '../shared/message.component';
import { ManagerApiService, OpeningRange } from './manager-api.service';

@Component({
  selector: 'app-opening-hours-page',
  imports: [ReactiveFormsModule, MessageComponent],
  template: `
    <h2>{{ editingId() ? 'Editar rango' : 'Agregar rango de atención' }}</h2>
    <div class="card">
      <form class="form-inline" [formGroup]="form" (ngSubmit)="save()">
        <label>
          Día
          <select formControlName="dayOfWeek">
            @for (day of weekdays; track $index) {
              <option [value]="$index + 1">{{ day }}</option>
            }
          </select>
        </label>
        <label>
          Abre
          <input type="time" formControlName="opensAt" step="900" />
        </label>
        <label>
          Cierra
          <input type="time" formControlName="closesAt" step="900" />
        </label>
        <div class="row">
          <button type="submit" [disabled]="busy()">{{ editingId() ? 'Guardar cambios' : 'Agregar' }}</button>
          @if (editingId()) {
            <button type="button" class="secondary" (click)="cancel()">Cancelar</button>
          }
        </div>
      </form>
      <app-message [text]="error()" />
      <app-message [text]="notice()" kind="success" />
    </div>

    <h2>Horario semanal</h2>
    @for (day of byDay(); track day.number) {
      <div class="card">
        <strong>{{ day.name }}</strong>
        @for (range of day.ranges; track range.id) {
          <div class="row spread">
            <span>{{ range.opensAt.substring(0, 5) }} – {{ range.closesAt.substring(0, 5) }}</span>
            <div class="row">
              <button type="button" class="secondary" (click)="edit(range)">Editar</button>
              <button type="button" class="danger" (click)="remove(range)">Eliminar</button>
            </div>
          </div>
        } @empty {
          <div class="muted">Cerrado</div>
        }
      </div>
    }
  `,
})
export class OpeningHoursPage {
  private readonly api = inject(ManagerApiService);

  readonly businessId = input.required<string>();
  readonly weekdays = WEEKDAYS;

  readonly ranges = signal<OpeningRange[]>([]);
  readonly editingId = signal<number | null>(null);
  readonly error = signal('');
  readonly notice = signal('');
  readonly busy = signal(false);

  readonly byDay = computed(() =>
    WEEKDAYS.map((name, i) => ({
      number: i + 1,
      name,
      ranges: this.ranges().filter((r) => r.dayOfWeek === i + 1),
    })),
  );

  readonly form = inject(FormBuilder).nonNullable.group({
    dayOfWeek: ['1', Validators.required],
    opensAt: ['09:00', Validators.required],
    closesAt: ['18:00', Validators.required],
  });

  constructor() {
    effect(() => {
      this.businessId();
      this.load();
    });
  }

  edit(range: OpeningRange): void {
    this.editingId.set(range.id);
    this.form.setValue({
      dayOfWeek: String(range.dayOfWeek),
      opensAt: range.opensAt.substring(0, 5),
      closesAt: range.closesAt.substring(0, 5),
    });
  }

  cancel(): void {
    this.editingId.set(null);
    this.form.reset();
  }

  async save(): Promise<void> {
    this.error.set('');
    this.notice.set('');
    const value = this.form.getRawValue();
    const input = { dayOfWeek: Number(value.dayOfWeek), opensAt: value.opensAt, closesAt: value.closesAt };
    this.busy.set(true);
    try {
      const id = this.editingId();
      if (id) {
        await this.api.updateOpeningRange(this.bid(), id, input);
        this.notice.set('Rango actualizado.');
      } else {
        await this.api.createOpeningRange(this.bid(), input);
        this.notice.set('Rango agregado.');
      }
      this.editingId.set(null);
      await this.load();
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }

  async remove(range: OpeningRange): Promise<void> {
    this.error.set('');
    try {
      await this.api.deleteOpeningRange(this.bid(), range.id);
      this.notice.set('Rango eliminado.');
      await this.load();
    } catch (e) {
      this.error.set(apiMessage(e));
    }
  }

  private bid(): number {
    return Number(this.businessId());
  }

  private async load(): Promise<void> {
    try {
      this.ranges.set(await this.api.openingHours(this.bid()));
    } catch (e) {
      this.error.set(apiMessage(e));
    }
  }
}
