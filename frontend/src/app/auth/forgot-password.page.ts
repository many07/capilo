import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { apiField, apiMessage } from '../core/error.interceptor';
import { INVALID_PHONE, normalizePhone } from '../core/phone';
import { MessageComponent } from '../shared/message.component';

/** Password recovery with a code sent to the phone (spec 003, CA-23): phone, then code and new password. */
@Component({
  selector: 'app-forgot-password-page',
  imports: [FormsModule, RouterLink, MessageComponent],
  template: `
    <div class="auth-page">
      <section class="auth-card">
        <!-- Logo pendiente: reemplazar este texto por la imagen cuando esté lista -->
        <div class="logo"><img src="/logo.png" alt="" width="180" height="48" /></div>
        <h1>¿Olvidaste tu contraseña?</h1>
        @switch (step()) {
          @case ('phone') {
            <p class="intro">
              Te enviaremos un código a tu teléfono para crear una contraseña nueva.
            </p>
            <form (ngSubmit)="requestCode()">
              <label>
                Teléfono
                <input
                  type="tel"
                  name="phone"
                  [(ngModel)]="phone"
                  inputmode="tel"
                  autocomplete="tel"
                  placeholder="809-555-1234"
                />
              </label>
              <app-message [text]="error()" />
              <button type="submit" class="submit" [disabled]="busy()">Enviar código</button>
            </form>
          }
          @case ('code') {
            <app-message [text]="notice()" kind="success" />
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
                @if (field() === 'code') {
                  <span class="field-error">{{ error() }}</span>
                }
              </label>
              <label>
                Contraseña nueva (mínimo 8 caracteres)
                <span class="password-field">
                  <input
                    [type]="showPassword() ? 'text' : 'password'"
                    name="newPassword"
                    [(ngModel)]="newPassword"
                    autocomplete="new-password"
                  />
                  <button
                    type="button"
                    class="toggle"
                    (click)="showPassword.set(!showPassword())"
                    [attr.aria-label]="showPassword() ? 'Ocultar contraseña' : 'Mostrar contraseña'"
                    [attr.aria-pressed]="showPassword()"
                  >
                    {{ showPassword() ? 'Ocultar' : 'Mostrar' }}
                  </button>
                </span>
                @if (field() === 'newPassword') {
                  <span class="field-error">{{ error() }}</span>
                }
              </label>
              @if (!field()) {
                <app-message [text]="error()" />
              }
              <button type="submit" class="submit" [disabled]="busy()">Cambiar contraseña</button>
            </form>
          }
          @case ('done') {
            <app-message text="Listo. Ya puedes ingresar con tu contraseña nueva." kind="success" />
            <a routerLink="/ingresar" class="button submit">Ingresar</a>
          }
        }
        <p class="links"><a routerLink="/ingresar">Volver a ingresar</a></p>
      </section>
    </div>
  `,
})
export class ForgotPasswordPage {
  private readonly http = inject(HttpClient);

  readonly step = signal<'phone' | 'code' | 'done'>('phone');
  readonly error = signal('');
  readonly field = signal<string | undefined>(undefined);
  readonly notice = signal('');
  readonly busy = signal(false);
  readonly showPassword = signal(false);

  phone = '';
  code = '';
  newPassword = '';
  private normalized = '';

  async requestCode(): Promise<void> {
    this.error.set('');
    const phone = normalizePhone(this.phone);
    if (!phone) {
      this.error.set(INVALID_PHONE);
      return;
    }
    this.busy.set(true);
    try {
      const result = await firstValueFrom(
        this.http.post<{ message: string }>('/api/auth/password-reset', { phone }),
      );
      this.normalized = phone;
      this.notice.set(result.message);
      this.step.set('code');
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }

  async confirm(): Promise<void> {
    this.error.set('');
    this.field.set(undefined);
    const code = this.code.replace(/[\s-]/g, '');
    if (!/^\d{6}$/.test(code)) {
      return this.fail('code', 'El código debe tener 6 dígitos.');
    }
    if (this.newPassword.length < 8) {
      return this.fail('newPassword', 'La contraseña debe tener al menos 8 caracteres.');
    }
    this.busy.set(true);
    try {
      await firstValueFrom(
        this.http.post('/api/auth/password-reset/confirm', {
          phone: this.normalized,
          code,
          newPassword: this.newPassword,
        }),
      );
      this.step.set('done');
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
