import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { AuthService } from '../core/auth.service';
import { apiField, apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';
import { BusinessApiService } from './business-api.service';
import { NewBusinessNoticeService } from './new-business-notice.service';

/**
 * "Agrega tu negocio" (spec 004, US3): only name, address and optional RNC. The server adds the 11
 * default services, which the manager changes later in Servicios.
 */
@Component({
  selector: 'app-add-business-page',
  imports: [FormsModule, RouterLink, MessageComponent],
  template: `
    <div class="auth-page">
      <section class="auth-card">
        <h1>Agrega tu negocio</h1>
        <p class="intro">
          Tu negocio empezará con los servicios más comunes y abierto todos los días de 9:00 a.m.
          a 6:00 p.m. Podrás cambiarlos en Servicios y en Horarios.
        </p>
        <form (ngSubmit)="save()">
          <label>
            Nombre del negocio
            <input name="name" [(ngModel)]="name" maxlength="120" autocomplete="organization" />
            @if (field() === 'name') {
              <span class="field-error">{{ error() }}</span>
            }
          </label>
          <label>
            Dirección
            <input
              name="address"
              [(ngModel)]="address"
              maxlength="200"
              autocomplete="street-address"
            />
            @if (field() === 'address') {
              <span class="field-error">{{ error() }}</span>
            }
          </label>
          <label>
            RNC (opcional)
            <input
              name="rnc"
              [(ngModel)]="rnc"
              maxlength="16"
              inputmode="numeric"
              placeholder="1-01-12345-6"
            />
            @if (field() === 'rnc') {
              <span class="field-error">{{ error() }}</span>
            }
          </label>

          @if (!field()) {
            <app-message [text]="error()" />
          }
          <button type="submit" class="submit" [disabled]="busy()">Guardar negocio</button>
        </form>
        @if (hasBusinesses()) {
          <p class="links"><a routerLink="/negocios">Volver a Mis negocios</a></p>
        }
      </section>
    </div>
  `,
})
export class AddBusinessPage {
  private readonly api = inject(BusinessApiService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly notice = inject(NewBusinessNoticeService);

  readonly error = signal('');
  readonly field = signal<string | undefined>(undefined);
  readonly busy = signal(false);
  readonly hasBusinesses = computed(() => (this.auth.me()?.businesses.length ?? 0) > 0);

  name = '';
  address = '';
  rnc = '';

  async save(): Promise<void> {
    this.error.set('');
    this.field.set(undefined);
    if (!this.name.trim()) {
      return this.fail('name', 'Ingresa el nombre del negocio (máximo 120 caracteres).');
    }
    if (!this.address.trim()) {
      return this.fail('address', 'Ingresa la dirección del negocio (máximo 200 caracteres).');
    }
    this.busy.set(true);
    try {
      const created = await this.api.createBusiness({
        name: this.name,
        address: this.address,
        rnc: this.rnc.trim() || null,
      });
      await this.auth.refresh();
      this.notice.mark(created.id);
      this.router.navigate(['/gestion', created.id, 'agenda']);
    } catch (e) {
      this.fail(apiField(e), apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }

  private fail(field: string | undefined, message: string): void {
    this.field.set(field);
    this.error.set(message);
  }
}
