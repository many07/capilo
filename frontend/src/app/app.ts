import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';

import { AuthService } from './core/auth.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink],
  template: `
    <header class="app-header">
      <div class="inner">
        <a class="brand" routerLink="/"><img src="/logo.png" alt="Capilo" width="108" height="29" /></a>
        @if (auth.me(); as me) {
          <div class="row">
            @if (me.role === 'MANAGER') {
              <a routerLink="/negocios">Mis negocios</a>
              <a routerLink="/perfil">Mi perfil</a>
            }
            <span class="muted">{{ me.username }}</span>
            <button class="secondary" type="button" (click)="logout()">Cerrar sesión</button>
          </div>
        }
      </div>
    </header>
    <main>
      <router-outlet />
    </main>
  `,
})
export class App {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  async logout(): Promise<void> {
    await this.auth.logout();
    this.router.navigate(['/ingresar']);
  }
}
