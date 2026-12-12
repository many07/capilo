import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { apiMessage } from '../core/error.interceptor';
import { formatPhone } from '../core/phone';
import { MessageComponent } from '../shared/message.component';
import { AdminApiService, AdminBusiness, AdminManager } from './admin-api.service';

@Component({
  selector: 'app-admin-page',
  imports: [FormsModule, MessageComponent],
  template: `
    <h1>Administración</h1>
    <app-message [text]="error()" />
    <app-message [text]="notice()" kind="success" />

    <h2>Negocios y accesos</h2>
    @for (business of businesses(); track business.id) {
      <div class="card">
        <div class="row spread">
          <strong>{{ business.name }}</strong>
          <span class="muted">/n/{{ business.slug }}</span>
        </div>
        @if (business.managers.length === 0) {
          <p class="muted">Ningún gestor tiene acceso.</p>
        } @else {
          <ul class="list">
            @for (manager of business.managers; track manager.id) {
              <li class="row spread">
                <span
                  >{{ manager.fullName }} · {{ manager.username }} · {{ phone(manager.phone) }} ·
                  {{ manager.email }}
                  @if (manager.blocked) {
                    <span class="badge REJECTED">Bloqueado</span>
                  }
                </span>
                <button class="danger" type="button" (click)="revoke(business, manager.id)">
                  Quitar acceso
                </button>
              </li>
            }
          </ul>
        }
        <div class="row" style="margin-top: 8px">
          <select
            [(ngModel)]="selected[business.id]"
            [attr.aria-label]="'Gestor para ' + business.name"
          >
            <option [ngValue]="undefined">Elige un gestor…</option>
            @for (manager of candidates(business); track manager.id) {
              <option [ngValue]="manager.id">
                {{ manager.fullName }} ({{ manager.username }})
              </option>
            }
          </select>
          <button type="button" [disabled]="!selected[business.id]" (click)="grant(business)">
            Dar acceso
          </button>
        </div>
      </div>
    } @empty {
      <p class="muted">Todavía no hay negocios registrados.</p>
    }

    <h2>Gestores</h2>
    @for (manager of managers(); track manager.id) {
      <div class="card row spread">
        <div>
          <strong>{{ manager.fullName }}</strong>
          <div class="muted">
            {{ manager.username }} · {{ phone(manager.phone) }} · {{ manager.email }}
          </div>
          @if (manager.blocked) {
            <span class="badge REJECTED">Bloqueado</span>
          }
          <div class="muted">
            {{ businessNames(manager) }}
          </div>
        </div>
        @if (manager.blocked) {
          <button class="secondary" type="button" (click)="setBlocked(manager, false)">
            Desbloquear
          </button>
        } @else {
          <button class="danger" type="button" (click)="setBlocked(manager, true)">
            Bloquear cuenta
          </button>
        }
      </div>
    } @empty {
      <p class="muted">Todavía no hay gestores.</p>
    }
  `,
})
export class AdminPage implements OnInit {
  private readonly api = inject(AdminApiService);
  protected readonly phone = formatPhone;

  readonly businesses = signal<AdminBusiness[]>([]);
  readonly managers = signal<AdminManager[]>([]);
  readonly error = signal('');
  readonly notice = signal('');
  selected: Record<number, number | undefined> = {};

  ngOnInit(): void {
    this.load();
  }

  businessNames(manager: AdminManager): string {
    return manager.businesses.length
      ? manager.businesses.map((b) => b.name).join(', ')
      : 'Sin negocios';
  }

  candidates(business: AdminBusiness): AdminManager[] {
    const current = new Set(business.managers.map((m) => m.id));
    return this.managers().filter((m) => !current.has(m.id));
  }

  async grant(business: AdminBusiness): Promise<void> {
    const userId = this.selected[business.id];
    if (userId) {
      await this.run(() => this.api.grant(business.id, userId), 'Acceso otorgado.');
      this.selected[business.id] = undefined;
    }
  }

  revoke(business: AdminBusiness, userId: number): Promise<void> {
    return this.run(() => this.api.revoke(business.id, userId), 'Acceso quitado.');
  }

  setBlocked(manager: AdminManager, blocked: boolean): Promise<void> {
    return this.run(
      () => this.api.setBlocked(manager.id, blocked),
      blocked ? 'Cuenta bloqueada.' : 'Cuenta desbloqueada.',
    );
  }

  private async run(action: () => Promise<unknown>, success: string): Promise<void> {
    this.error.set('');
    this.notice.set('');
    try {
      await action();
      this.notice.set(success);
      await this.load();
    } catch (e) {
      this.error.set(apiMessage(e));
    }
  }

  private async load(): Promise<void> {
    try {
      const [businesses, managers] = await Promise.all([
        this.api.businesses(),
        this.api.managers(),
      ]);
      this.businesses.set(businesses);
      this.managers.set(managers);
    } catch (e) {
      this.error.set(apiMessage(e));
    }
  }
}
