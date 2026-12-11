import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { addDays, todayInPlatform } from '../core/dates';
import { apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';
import { Block, ManagerApiService } from './manager-api.service';

/** Blocks: partial, full-day or multi-day intervals without bookings (HU3). */
@Component({
  selector: 'app-blocks-page',
  imports: [DatePipe, FormsModule, MessageComponent],
  template: `
    <h2>{{ editingId() ? 'Editar bloqueo' : 'Bloquear horario' }}</h2>
    <div class="card">
      <form (ngSubmit)="save()">
        <label class="checkbox">
          <input type="checkbox" name="allDay" [(ngModel)]="allDay" />
          Todo el día
        </label>
        <div class="form form-inline">
          @if (allDay) {
            <label>Desde el día <input type="date" name="startDate" [(ngModel)]="startDate" /></label>
            <label>Hasta el día (incluido) <input type="date" name="endDate" [(ngModel)]="endDate" /></label>
          } @else {
            <label>Inicio <input type="datetime-local" name="startsAt" [(ngModel)]="startsAt" step="900" /></label>
            <label>Fin <input type="datetime-local" name="endsAt" [(ngModel)]="endsAt" step="900" /></label>
          }
        </div>
        <label>
          Razón (opcional)
          <input name="reason" [(ngModel)]="reason" maxlength="200" placeholder="Ej.: Feriado" />
        </label>
        <div class="row">
          <button type="submit" [disabled]="busy()">{{ editingId() ? 'Guardar cambios' : 'Bloquear' }}</button>
          @if (editingId()) {
            <button type="button" class="secondary" (click)="reset()">Cancelar</button>
          }
        </div>
      </form>
      <app-message [text]="error()" />
      <app-message [text]="notice()" kind="success" />
    </div>

    <h2>Próximos bloqueos</h2>
    @for (block of blocks(); track block.id) {
      <div class="card row spread">
        <div>
          <strong>{{ block.startsAt | date: 'EEE d MMM y, HH:mm' }} → {{ block.endsAt | date: 'EEE d MMM y, HH:mm' }}</strong>
          <div class="muted">{{ block.reason || 'Sin razón' }}</div>
        </div>
        <div class="row">
          <button type="button" class="secondary" (click)="edit(block)">Editar</button>
          <button type="button" class="danger" (click)="remove(block)">Eliminar</button>
        </div>
      </div>
    } @empty {
      <p class="muted">No hay bloqueos próximos.</p>
    }
  `,
})
export class BlocksPage {
  private readonly api = inject(ManagerApiService);

  readonly businessId = input.required<string>();

  readonly blocks = signal<Block[]>([]);
  readonly editingId = signal<number | null>(null);
  readonly error = signal('');
  readonly notice = signal('');
  readonly busy = signal(false);

  allDay = false;
  startDate = todayInPlatform();
  endDate = todayInPlatform();
  startsAt = '';
  endsAt = '';
  reason = '';

  constructor() {
    effect(() => {
      this.businessId();
      this.load();
    });
  }

  edit(block: Block): void {
    this.editingId.set(block.id);
    this.allDay = false;
    this.startsAt = block.startsAt.substring(0, 16);
    this.endsAt = block.endsAt.substring(0, 16);
    this.reason = block.reason ?? '';
  }

  reset(): void {
    this.editingId.set(null);
    this.allDay = false;
    this.startsAt = '';
    this.endsAt = '';
    this.reason = '';
  }

  async save(): Promise<void> {
    this.error.set('');
    this.notice.set('');
    const input = this.allDay
      ? { startsAt: `${this.startDate}T00:00`, endsAt: `${addDays(this.endDate, 1)}T00:00`, reason: this.reason }
      : { startsAt: this.startsAt, endsAt: this.endsAt, reason: this.reason };
    if (!input.startsAt || !input.endsAt || input.startsAt.startsWith('T') || input.endsAt.startsWith('T')) {
      this.error.set('Ingresa el inicio y el fin del bloqueo.');
      return;
    }
    this.busy.set(true);
    try {
      const id = this.editingId();
      if (id) {
        await this.api.updateBlock(this.bid(), id, input);
        this.notice.set('Bloqueo actualizado.');
      } else {
        await this.api.createBlock(this.bid(), input);
        this.notice.set('Horario bloqueado.');
      }
      this.reset();
      await this.load();
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }

  async remove(block: Block): Promise<void> {
    this.error.set('');
    try {
      await this.api.deleteBlock(this.bid(), block.id);
      this.notice.set('Bloqueo eliminado.');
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
      const all = await this.api.blocks(this.bid());
      const now = `${todayInPlatform()}T00:00`;
      this.blocks.set(all.filter((b) => b.endsAt > now));
    } catch (e) {
      this.error.set(apiMessage(e));
    }
  }
}
