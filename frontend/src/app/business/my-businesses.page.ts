import { Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AuthService } from '../core/auth.service';

/** "Mis negocios" (spec 003, US3): the businesses the person manages and "Agregar negocio". */
@Component({
  selector: 'app-my-businesses-page',
  imports: [RouterLink],
  template: `
    <div class="row spread heading">
      <h1>Mis negocios</h1>
      <a routerLink="/negocios/nuevo" class="button">Agregar negocio</a>
    </div>
    @for (business of auth.me()?.businesses ?? []; track business.id) {
      <a class="card row spread business-link" [routerLink]="['/gestion', business.id, 'agenda']">
        <strong>{{ business.name }}</strong>
        <span class="muted">Entrar ›</span>
      </a>
    } @empty {
      <p class="muted">Todavía no tienes negocios.</p>
    }
  `,
  styles: `
    .heading {
      margin-bottom: var(--space);
    }
    .heading h1 {
      margin: 0;
    }
    .business-link {
      text-decoration: none;
      color: inherit;
    }
  `,
})
export class MyBusinessesPage implements OnInit {
  protected readonly auth = inject(AuthService);

  ngOnInit(): void {
    // The list may have changed (a business added or access revoked) since the session began
    this.auth.refresh();
  }
}
