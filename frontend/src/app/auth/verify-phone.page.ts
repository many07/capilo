import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { AuthService } from '../core/auth.service';
import { apiMessage } from '../core/error.interceptor';
import { formatPhone } from '../core/phone';
import { MessageComponent } from '../shared/message.component';
import { PendingCredentialsService } from './pending-credentials.service';

const RESEND_WAIT_MS = 60_000;

/** Confirms the 6-digit code sent to the phone at registration (spec 003, US1). */
@Component({
  selector: 'app-verify-phone-page',
  imports: [FormsModule, MessageComponent],
  template: `
    <div class="auth-page">
      <section class="auth-card">
        <!-- Logo pendiente: reemplazar este texto por la imagen cuando esté lista -->
        <div class="logo"><img src="/logo.png" alt="" width="180" height="48" /></div>
        <h1>Confirma tu teléfono</h1>
        <p class="intro">
          Te enviamos un código de 6 dígitos por {{ channelName() }} al
          <strong>{{ phoneShown() }}</strong>. Escríbelo para activar tu cuenta.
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
          <app-message [text]="notice()" kind="success" />
          <app-message [text]="resendError()" />
          <button type="submit" class="submit" [disabled]="busy()">Confirmar</button>
          <button type="button" class="secondary submit" (click)="resend()" [disabled]="busy()">
            Enviar un código nuevo por SMS
          </button>
        </form>
      </section>
    </div>
  `,
})
export class VerifyPhonePage {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly pending = inject(PendingCredentialsService);

  /** From `?telefono=` (router input binding): 10 digits. */
  readonly telefono = input('');
  /** From `?canal=`: WHATSAPP or SMS, the channel of the last code. */
  readonly canal = input('');

  readonly error = signal('');
  readonly notice = signal('');
  readonly resendError = signal('');
  readonly busy = signal(false);
  private readonly resent = signal(false);

  readonly phoneShown = computed(() => formatPhone(this.telefono()));
  readonly channelName = computed(() =>
    this.resent() || this.canal() === 'SMS' ? 'SMS' : 'WhatsApp',
  );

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
        this.http.post('/api/auth/verification/confirm', { phone: this.telefono(), code }),
      );
    } catch (e) {
      this.error.set(apiMessage(e));
      this.busy.set(false);
      return;
    }
    const credentials = this.pending.take(this.telefono());
    try {
      if (!credentials) {
        throw new Error('no credentials');
      }
      const me = await this.auth.login(credentials.phone, credentials.password);
      this.router.navigate(
        me.businesses.length > 0 ? ['/gestion', me.businesses[0].id] : ['/negocios/nuevo'],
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
          phone: this.telefono(),
        }),
      );
      this.lastSentAt = Date.now();
      this.resent.set(true);
      this.code = '';
      this.notice.set(body.message);
    } catch (e) {
      this.resendError.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }
}
