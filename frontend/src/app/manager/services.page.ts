import { CurrencyPipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { apiMessage } from '../core/error.interceptor';
import { ServiceItem } from '../core/models';
import { MessageComponent } from '../shared/message.component';
import { ManagerApiService } from './manager-api.service';

@Component({
  selector: 'app-services-page',
  imports: [ReactiveFormsModule, CurrencyPipe, MessageComponent],
  template: `
    <h2>{{ editingId() ? 'Editar servicio' : 'Nuevo servicio' }}</h2>
    <div class="card">
      <form class="form-inline" [formGroup]="form" (ngSubmit)="save()">
        <label>
          Nombre
          <input formControlName="name" maxlength="120" />
        </label>
        <label>
          Duración (minutos)
          <input
            type="number"
            formControlName="durationMinutes"
            min="1"
            step="1"
            inputmode="numeric"
          />
        </label>
        <label>
          Precio (RD$, opcional)
          <input type="number" formControlName="price" min="0" step="0.01" inputmode="decimal" />
        </label>
        <div class="row">
          <button type="submit" [disabled]="busy()">
            {{ editingId() ? 'Guardar cambios' : 'Agregar servicio' }}
          </button>
          @if (editingId()) {
            <button type="button" class="secondary" (click)="cancel()">Cancelar</button>
          }
        </div>
      </form>
      <app-message [text]="error()" />
      <app-message [text]="notice()" kind="success" />
    </div>

    <h2>Servicios</h2>
    @for (service of services(); track service.id) {
      <div class="card row spread">
        <div>
          <strong>{{ service.name }}</strong>
          @if (!service.active) {
            <span class="badge">Desactivado</span>
          }
          <div class="muted">
            {{ service.durationMinutes }} min ·
            @if (service.price === null) {
              Precio a consultar
            } @else {
              {{
                service.price === 0
                  ? 'Gratis'
                  : (service.price | currency: 'DOP' : 'RD$ ' : '1.0-2')
              }}
            }
          </div>
        </div>
        <div class="row">
          <button type="button" class="secondary" (click)="edit(service)">Editar</button>
          <button type="button" class="secondary" (click)="toggle(service)">
            {{ service.active ? 'Desactivar' : 'Activar' }}
          </button>
        </div>
      </div>
    } @empty {
      <p class="muted">
        Todavía no tienes servicios. Agrega el primero para empezar a recibir reservas.
      </p>
    }
  `,
})
export class ServicesPage {
  private readonly api = inject(ManagerApiService);

  /** From the parent :businessId route parameter. */
  readonly businessId = input.required<string>();

  readonly services = signal<ServiceItem[]>([]);
  readonly editingId = signal<number | null>(null);
  readonly error = signal('');
  readonly notice = signal('');
  readonly busy = signal(false);

  readonly form = inject(FormBuilder).group({
    name: ['', Validators.required],
    durationMinutes: [null as number | null, [Validators.required, Validators.min(1)]],
    price: [null as number | null, Validators.min(0)],
  });

  constructor() {
    effect(() => {
      this.businessId();
      this.load();
    });
  }

  edit(service: ServiceItem): void {
    this.editingId.set(service.id);
    this.form.setValue({
      name: service.name,
      durationMinutes: service.durationMinutes,
      price: service.price,
    });
  }

  cancel(): void {
    this.editingId.set(null);
    this.form.reset();
  }

  async save(): Promise<void> {
    this.error.set('');
    this.notice.set('');
    const { name, durationMinutes, price } = this.form.getRawValue();
    // An empty price is sent as null: "Precio a consultar" (spec 003, RF-17)
    const input = {
      name: name ?? '',
      durationMinutes: durationMinutes ?? 0,
      price: price === null || (price as unknown) === '' ? null : price,
    };
    this.busy.set(true);
    try {
      const id = this.editingId();
      if (id) {
        const current = this.services().find((s) => s.id === id);
        await this.api.updateService(this.bid(), id, { ...input, active: current?.active });
        this.notice.set('Servicio actualizado.');
      } else {
        await this.api.createService(this.bid(), input);
        this.notice.set('Servicio agregado.');
      }
      this.cancel();
      await this.load();
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }

  async toggle(service: ServiceItem): Promise<void> {
    this.error.set('');
    try {
      await this.api.updateService(this.bid(), service.id, {
        name: service.name,
        durationMinutes: service.durationMinutes,
        price: service.price,
        active: !service.active,
      });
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
      this.services.set(await this.api.services(this.bid()));
    } catch (e) {
      this.error.set(apiMessage(e));
    }
  }
}
