import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';

@Component({
  selector: 'app-forgot-password-page',
  imports: [ReactiveFormsModule, RouterLink, MessageComponent],
  template: `
    <div class="auth-page">
      <section class="auth-card">
        <!-- Logo pendiente: reemplazar este texto por la imagen cuando esté lista -->
        <div class="logo" aria-hidden="true">Capilo</div>
        <h1>¿Olvidaste tu contraseña?</h1>
        <p class="intro">Te enviaremos un enlace a tu correo para crear una contraseña nueva.</p>
        <form [formGroup]="form" (ngSubmit)="submit()">
          <label>
            Correo
            <input type="email" formControlName="email" autocomplete="email" />
          </label>
          <app-message [text]="error()" />
          <app-message [text]="done()" kind="success" />
          <button type="submit" class="submit" [disabled]="busy()">Enviar enlace</button>
        </form>
        <p class="links"><a routerLink="/ingresar">Volver a ingresar</a></p>
      </section>
    </div>
  `,
})
export class ForgotPasswordPage {
  private readonly http = inject(HttpClient);

  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
  });
  readonly error = signal('');
  readonly done = signal('');
  readonly busy = signal(false);

  async submit(): Promise<void> {
    this.error.set('');
    this.done.set('');
    if (this.form.invalid) {
      this.error.set('Ingresa un correo válido.');
      return;
    }
    this.busy.set(true);
    try {
      const result = await firstValueFrom(
        this.http.post<{ message: string }>('/api/auth/password-reset', this.form.getRawValue()),
      );
      this.done.set(result.message);
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }
}
