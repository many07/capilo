import { HttpClient } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { AuthService } from '../core/auth.service';
import { apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';
import { PendingCredentialsService } from './pending-credentials.service';

const RESEND_WAIT_MS = 60_000;

/** Confirms the 6-digit code sent at registration (spec 002, US1 and US2). */
@Component({
  selector: 'app-verify-email-page',
  imports: [FormsModule, MessageComponent],
  template: `
    <h1>Confirma tu correo</h1>
    <div class="card">
      <p>
        Te enviamos un código de 6 dígitos a <strong>{{ correo() }}</strong>. Escríbelo para activar
        tu cuenta.
      </p>
      <form (ngSubmit)="confirm()">
        <label>
          Código
          <input
            name="code"
            [(ngModel)]="code"
            inputmode="numeric"
            autocomplete="one-time-code"
            maxlength="9"
            placeholder="123456"
          />
          @if (error()) {
            <span class="field-error">{{ error() }}</span>
          }
        </label>
        <button type="submit" [disabled]="busy()">Confirmar</button>
      </form>
      <app-message [text]="notice()" kind="success" />
      <div class="row" style="margin-top: 8px">
        <button type="button" class="secondary" (click)="resend()" [disabled]="busy()">
          Enviar un código nuevo
        </button>
      </div>
      <app-message [text]="resendError()" />
    </div>
  `,
})
export class VerifyEmailPage {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly pending = inject(PendingCredentialsService);

  /** From `?correo=` (router input binding). */
  readonly correo = input('');

  readonly error = signal('');
  readonly notice = signal('');
  readonly resendError = signal('');
  readonly busy = signal(false);

  code = '';
  /** A code was just sent when arriving here (registration or the login notice). */
  private lastSentAt = Date.now();

  async confirm(): Promise<void> {
    this.error.set('');
    this.notice.set('');
    this.resendError.set('');
    const code = this.code.replace(/[\s-]/g, '');
    if (!/^\d{6}$/.test(code)) {
      this.error.set('El código debe tener 6 dígitos.');
      return;
    }
    this.busy.set(true);
    try {
      await firstValueFrom(
        this.http.post('/api/auth/verification/confirm', { email: this.correo(), code }),
      );
    } catch (e) {
      this.error.set(apiMessage(e));
      this.busy.set(false);
      return;
    }
    const credentials = this.pending.take(this.correo());
    try {
      if (!credentials) {
        throw new Error('no credentials');
      }
      const me = await this.auth.login(credentials.email, credentials.password);
      this.router.navigate(
        me.businesses.length > 0 ? ['/gestion', me.businesses[0].id] : ['/sin-permiso'],
      );
    } catch {
      // Reloaded page (credentials forgotten) or login failure: the account is active anyway
      this.router.navigate(['/ingresar'], { queryParams: { activada: 1 } });
    } finally {
      this.busy.set(false);
    }
  }

  async resend(): Promise<void> {
    this.error.set('');
    this.notice.set('');
    this.resendError.set('');
    if (Date.now() - this.lastSentAt < RESEND_WAIT_MS) {
      this.resendError.set('Espera un momento antes de pedir otro código.');
      return;
    }
    this.busy.set(true);
    try {
      const body = await firstValueFrom(
        this.http.post<{ message: string }>('/api/auth/verification/resend', {
          email: this.correo(),
        }),
      );
      this.lastSentAt = Date.now();
      this.code = '';
      this.notice.set(body.message);
    } catch (e) {
      this.resendError.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }
}
