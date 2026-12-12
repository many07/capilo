import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from '../core/auth.service';
import { apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';
import { ManagedBusiness, ManagerApiService } from './manager-api.service';

/** Layout of the management area for one business: header, business selector and tabs. */
@Component({
  selector: 'app-manager-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MessageComponent],
  template: `
    <div class="row spread">
      <h1>{{ business()?.name ?? 'Mi negocio' }}</h1>
      @if (businesses().length > 1) {
        <select aria-label="Cambiar de negocio" [value]="businessId()" (change)="switchTo($any($event.target).value)">
          @for (b of businesses(); track b.id) {
            <option [value]="b.id" [selected]="b.id === +businessId()">{{ b.name }}</option>
          }
        </select>
      }
    </div>
    @if (business(); as b) {
      <p class="muted">
        Página pública para tus clientes:
        <a [href]="'/n/' + b.slug" target="_blank" rel="noopener">{{ publicUrl(b) }}</a>
      </p>
    }
    <app-message [text]="error()" />
    <nav class="tabs" aria-label="Secciones de gestión">
      @for (tab of tabs; track tab.path) {
        <a [routerLink]="tab.path" routerLinkActive="active">{{ tab.label }}</a>
      }
    </nav>
    <router-outlet />
  `,
})
export class ManagerShellComponent {
  private readonly api = inject(ManagerApiService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** From the :businessId route parameter. */
  readonly businessId = input.required<string>();

  readonly business = signal<ManagedBusiness | null>(null);
  readonly error = signal('');
  readonly businesses = computed(() => this.auth.me()?.businesses ?? []);

  readonly tabs = [
    { path: 'agenda', label: 'Agenda' },
    { path: 'reserva-manual', label: 'Reserva manual' },
    { path: 'servicios', label: 'Servicios' },
    { path: 'horarios', label: 'Horarios' },
    { path: 'bloqueos', label: 'Bloqueos' },
    { path: 'cupo', label: 'Cupo' },
  ];

  constructor() {
    effect(() => {
      const id = Number(this.businessId());
      this.error.set('');
      this.api
        .business(id)
        .then((b) => this.business.set(b))
        .catch((e) => this.error.set(apiMessage(e)));
    });
  }

  publicUrl(b: ManagedBusiness): string {
    return `${location.origin}/n/${b.slug}`;
  }

  switchTo(id: string): void {
    this.router.navigate(['/gestion', id]);
  }
}
