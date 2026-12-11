import { HttpClient } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';

@Component({
  selector: 'app-new-password-page',
  imports: [ReactiveFormsModule, RouterLink, MessageComponent],
  template: `
    <div class="auth-page">
      <section class="auth-card">
        <!-- Logo pendiente: reemplazar este texto por la imagen cuando esté lista -->
        <div class="logo" aria-hidden="true">Capilo</div>
        <h1>Crea una contraseña nueva</h1>
        @if (done()) {
          <app-message text="Listo. Ya puedes ingresar con tu contraseña nueva." kind="success" />
          <a class="button" routerLink="/ingresar">Ingresar</a>
        } @else {
          <form [formGroup]="form" (ngSubmit)="submit()">
            <label>
              Contraseña nueva (mínimo 8 caracteres)
              <span class="password-field">
                <input
                  [type]="showPassword() ? 'text' : 'password'"
                  formControlName="newPassword"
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
            </label>
            <app-message [text]="error()" />
            <button type="submit" class="submit" [disabled]="busy()">Guardar contraseña</button>
          </form>
          <p class="links"><a routerLink="/olvide-contrasena">Pedir un enlace nuevo</a></p>
        }
      </section>
    </div>
  `,
})
export class NewPasswordPage {
  private readonly http = inject(HttpClient);

  /** From the ?token= query parameter. */
  readonly token = input('');

  readonly form = inject(FormBuilder).nonNullable.group({
    newPassword: ['', [Validators.required, Validators.minLength(8)]],
  });
  readonly error = signal('');
  readonly done = signal(false);
  readonly busy = signal(false);
  readonly showPassword = signal(false);

  async submit(): Promise<void> {
    this.error.set('');
    if (this.form.invalid) {
      this.error.set('La contraseña debe tener al menos 8 caracteres.');
      return;
    }
    this.busy.set(true);
    try {
      await firstValueFrom(
        this.http.post('/api/auth/password-reset/confirm', {
          token: this.token(),
          newPassword: this.form.getRawValue().newPassword,
        }),
      );
      this.done.set(true);
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }
}
