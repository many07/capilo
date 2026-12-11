import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { apiField, apiMessage } from '../core/error.interceptor';
import { MessageComponent } from '../shared/message.component';
import { PendingCredentialsService } from './pending-credentials.service';

@Component({
  selector: 'app-register-page',
  imports: [ReactiveFormsModule, RouterLink, MessageComponent],
  template: `
    <div class="auth-page">
      <section class="auth-card">
        <!-- Logo pendiente: reemplazar este texto por la imagen cuando esté lista -->
        <div class="logo" aria-hidden="true">Capilo</div>
        <h1>Registra tu negocio</h1>
        <p class="intro">Crea tu cuenta de gestor y la página de reservas de tu salón.</p>
        <form [formGroup]="form" (ngSubmit)="submit()">
          <label>
            Nombre del negocio
            <input formControlName="businessName" maxlength="120" autocomplete="organization" />
            @if (field() === 'businessName') {
              <span class="field-error">{{ error() }}</span>
            }
          </label>
          <label>
            Correo
            <input type="email" formControlName="email" autocomplete="email" />
            @if (field() === 'email') {
              <span class="field-error">{{ error() }}</span>
            }
          </label>
          <label>
            Contraseña (mínimo 8 caracteres)
            <span class="password-field">
              <input
                [type]="showPassword() ? 'text' : 'password'"
                formControlName="password"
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
            @if (field() === 'password') {
              <span class="field-error">{{ error() }}</span>
            }
          </label>
          @if (!field()) {
            <app-message [text]="error()" />
          }
          <button type="submit" class="submit" [disabled]="busy()">Crear cuenta</button>
        </form>
        <p class="links muted">¿Ya tienes cuenta?</p>
        <p class="links"><a routerLink="/ingresar">Ingresar</a></p>
      </section>
    </div>
  `,
})
export class RegisterPage {
  private readonly http = inject(HttpClient);
  private readonly pending = inject(PendingCredentialsService);
  private readonly router = inject(Router);

  readonly form = inject(FormBuilder).nonNullable.group({
    businessName: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8)]],
  });
  readonly error = signal('');
  readonly field = signal<string | undefined>(undefined);
  readonly busy = signal(false);
  readonly showPassword = signal(false);

  async submit(): Promise<void> {
    this.error.set('');
    this.field.set(undefined);
    const controls = this.form.controls;
    if (controls.businessName.invalid) {
      return this.fail('businessName', 'Ingresa el nombre de tu negocio (máximo 120 caracteres).');
    }
    if (controls.email.invalid) {
      return this.fail('email', 'Ingresa un correo válido.');
    }
    if (controls.password.invalid) {
      return this.fail('password', 'La contraseña debe tener al menos 8 caracteres.');
    }
    this.busy.set(true);
    try {
      const value = this.form.getRawValue();
      const created = await firstValueFrom(
        this.http.post<{ email: string; pending: boolean }>('/api/auth/register', value),
      );
      // The account stays pending until the emailed code is confirmed (spec 002)
      this.pending.set(created.email, value.password);
      this.router.navigate(['/confirmar-correo'], { queryParams: { correo: created.email } });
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
