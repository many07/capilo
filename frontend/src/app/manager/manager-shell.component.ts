import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthService } from '../core/auth.service';
import { apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';
import { ManagedBusiness, ManagerApiService } from './manager-api.service';

/**
 * Layout of the management area for one business: a navigation sidebar on the left with the
 * business selector and the sections, grouped in Gestión and Facturación (spec 006). On mobile the
 * sidebar is hidden and opens over the page from a menu button.
 */
@Component({
  selector: 'app-manager-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MessageComponent],
  template: `
    <div class="drawer-layout">
      <button type="button" class="secondary drawer-toggle" [attr.aria-expanded]="open()"
              aria-controls="business-sidebar" (click)="open.set(!open())">☰ Menú</button>
      @if (open()) {
        <div class="drawer-backdrop" (click)="open.set(false)"></div>
      }
      <nav id="business-sidebar" class="drawer" [class.open]="open()" aria-label="Secciones del negocio">
        @if (businesses().length > 1) {
          <label>
            Negocio
            <select [value]="businessId()" (change)="switchTo($any($event.target).value)">
              @for (b of businesses(); track b.id) {
                <option [value]="b.id" [selected]="b.id === +businessId()">{{ b.name }}</option>
              }
            </select>
          </label>
        } @else {
          <p class="drawer-title">{{ business()?.name ?? 'Mi negocio' }}</p>
        }
        @for (group of groups; track group.label) {
          <p class="drawer-group">{{ group.label }}</p>
          @for (link of group.links; track link.path) {
            <a [routerLink]="link.path" routerLinkActive="active"
               [routerLinkActiveOptions]="{ exact: true }" (click)="open.set(false)">{{ link.label }}</a>
          }
        }
      </nav>
      <section class="drawer-content">
        <h1>{{ business()?.name ?? 'Mi negocio' }}</h1>
        @if (business(); as b) {
          <p class="muted">
            Página pública para tus clientes:
            <a [href]="'/n/' + b.slug" target="_blank" rel="noopener">{{ publicUrl(b) }}</a>
          </p>
        }
        <app-message [text]="error()" />
        <router-outlet />
      </section>
    </div>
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

  /** Only used on mobile, where the sidebar is hidden until opened. */
  readonly open = signal(false);

  readonly groups = [
    {
      label: 'Gestión',
      links: [
        { path: 'agenda', label: 'Agenda' },
        { path: 'reserva-manual', label: 'Reserva manual' },
        { path: 'servicios', label: 'Servicios' },
        { path: 'horarios', label: 'Horarios' },
        { path: 'bloqueos', label: 'Bloqueos' },
        { path: 'cupo', label: 'Cupo' },
      ],
    },
    {
      label: 'Facturación',
      links: [
        { path: 'facturas', label: 'Facturas' },
        { path: 'facturas/nueva', label: 'Nueva factura' },
        { path: 'historial', label: 'Historial de clientes' },
      ],
    },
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
    this.open.set(false);
    this.router.navigate(['/gestion', id]);
  }
}
