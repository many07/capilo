import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { apiField, apiMessage } from '../core/error.interceptor';
import { DocumentType } from '../core/models';
import { INVALID_PHONE, normalizePhone } from '../core/phone';
import { MessageComponent } from '../shared/message.component';
import { PendingCredentialsService } from './pending-credentials.service';

type Step = 1 | 2 | 3;

const STEP_TITLES: Record<Step, string> = {
  1: 'Correo y documento',
  2: 'Tus datos',
  3: 'Tu teléfono',
};

/** Step that holds each field, to send the person back where a conflict is (spec 004, CA-09). */
const STEP_OF_FIELD: Record<string, Step> = {
  email: 1,
  documentType: 1,
  documentNumber: 1,
  username: 2,
  fullName: 2,
  password: 2,
  phone: 3,
};

const USERNAME = /^[a-z][a-z0-9._]{2,29}$/;
const INVALID_USERNAME =
  'El usuario debe tener de 3 a 30 caracteres: letras, números, punto o guion bajo, y empezar con una letra.';

/**
 * Account registration in three steps (spec 004, US1). What is typed lives only in this component
 * (Principle V): a reload starts again at step 1. The account is created at step 3 only.
 */
@Component({
  selector: 'app-register-page',
  imports: [ReactiveFormsModule, RouterLink, MessageComponent],
  template: `
    <div class="auth-page">
      <section class="auth-card">
        <!-- Logo pendiente: reemplazar este texto por la imagen cuando esté lista -->
        <div class="logo"><img src="/logo.png" alt="" width="180" height="48" /></div>
        <h1>Crear cuenta</h1>
        <p class="step-indicator">
          Paso {{ step() }} de 3 · <strong>{{ title() }}</strong>
        </p>
        <form [formGroup]="form" (ngSubmit)="next()">
          @switch (step()) {
            @case (1) {
              <label>
                Correo
                <input type="email" formControlName="email" autocomplete="email" />
                @if (field() === 'email') {
                  <span class="field-error">{{ error() }}</span>
                }
              </label>
              <label>
                Documento de identidad
                <select formControlName="documentType">
                  <option value="CEDULA">Cédula</option>
                  <option value="PASSPORT">Pasaporte</option>
                </select>
                @if (field() === 'documentType') {
                  <span class="field-error">{{ error() }}</span>
                }
              </label>
              <label>
                {{
                  form.controls.documentType.value === 'CEDULA'
                    ? 'Número de cédula'
                    : 'Número de pasaporte'
                }}
                <input
                  formControlName="documentNumber"
                  maxlength="24"
                  [attr.inputmode]="form.controls.documentType.value === 'CEDULA' ? 'numeric' : null"
                  [placeholder]="form.controls.documentType.value === 'CEDULA' ? '001-1234567-8' : ''"
                />
                @if (field() === 'documentNumber') {
                  <span class="field-error">{{ error() }}</span>
                }
              </label>
            }
            @case (2) {
              <label>
                Nombre de usuario
                <input
                  formControlName="username"
                  maxlength="30"
                  autocomplete="username"
                  autocapitalize="none"
                  spellcheck="false"
                  placeholder="ana.perez"
                />
                @if (field() === 'username') {
                  <span class="field-error">{{ error() }}</span>
                }
              </label>
              <label>
                Nombre completo
                <input formControlName="fullName" maxlength="120" autocomplete="name" />
                @if (field() === 'fullName') {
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
            }
            @case (3) {
              <p class="muted">Te enviaremos un código para confirmar que el teléfono es tuyo.</p>
              <label>
                Teléfono
                <input
                  type="tel"
                  formControlName="phone"
                  inputmode="tel"
                  autocomplete="tel"
                  placeholder="809-555-1234"
                />
                @if (field() === 'phone') {
                  <span class="field-error">{{ error() }}</span>
                }
              </label>
            }
          }
          @if (!field()) {
            <app-message [text]="error()" />
          }
          <div class="step-actions" [class.single]="step() === 1">
            @if (step() > 1) {
              <button type="button" class="secondary" (click)="back()" [disabled]="busy()">
                Volver
              </button>
            }
            <button type="submit" class="submit" [disabled]="busy()">
              {{ step() === 3 ? 'Enviar código' : 'Continuar' }}
            </button>
          </div>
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
    email: [''],
    documentType: ['CEDULA' as DocumentType],
    documentNumber: [''],
    username: [''],
    fullName: [''],
    password: [''],
    phone: [''],
  });
  readonly step = signal<Step>(1);
  readonly error = signal('');
  readonly field = signal<string | undefined>(undefined);
  readonly busy = signal(false);
  readonly showPassword = signal(false);

  title(): string {
    return STEP_TITLES[this.step()];
  }

  async next(): Promise<void> {
    this.clearError();
    this.busy.set(true);
    try {
      switch (this.step()) {
        case 1:
          await this.checkIdentity();
          break;
        case 2:
          await this.checkUsername();
          break;
        case 3:
          await this.register();
          break;
      }
    } catch (e) {
      this.showServerError(e);
    } finally {
      this.busy.set(false);
    }
  }

  /** Previous step with everything kept except the password (CA-08). */
  back(): void {
    this.clearError();
    this.form.controls.password.setValue('');
    this.showPassword.set(false);
    this.step.set((this.step() - 1) as Step);
  }

  private async checkIdentity(): Promise<void> {
    const { email, documentType, documentNumber } = this.form.getRawValue();
    await firstValueFrom(
      this.http.post('/api/auth/register/check-identity', { email, documentType, documentNumber }),
    );
    this.step.set(2);
  }

  private async checkUsername(): Promise<void> {
    const value = this.form.getRawValue();
    const username = value.username.trim().toLowerCase();
    if (!USERNAME.test(username)) {
      return this.fail('username', INVALID_USERNAME);
    }
    const fullName = value.fullName.trim();
    if (fullName.length < 2 || fullName.length > 120) {
      return this.fail('fullName', 'Escribe tu nombre completo.');
    }
    if (value.password.length < 8) {
      return this.fail('password', 'La contraseña debe tener al menos 8 caracteres.');
    }
    await firstValueFrom(this.http.post('/api/auth/register/check-username', { username }));
    this.step.set(3);
  }

  private async register(): Promise<void> {
    const value = this.form.getRawValue();
    const phone = normalizePhone(value.phone);
    if (!phone) {
      return this.fail('phone', INVALID_PHONE);
    }
    const created = await firstValueFrom(
      this.http.post<{ phone: string; channel: string; pending: boolean }>('/api/auth/register', {
        ...value,
        username: value.username.trim().toLowerCase(),
        fullName: value.fullName.trim(),
        phone,
      }),
    );
    // The account stays pending until the code sent to the phone is confirmed
    this.pending.set(created.phone, value.password);
    this.router.navigate(['/confirmar-telefono'], {
      queryParams: { telefono: created.phone, canal: created.channel },
    });
  }

  /** Shows the error next to its field, going back to the step that holds it (CA-09). */
  private showServerError(e: unknown): void {
    const field = apiField(e);
    const target = field ? STEP_OF_FIELD[field] : undefined;
    if (target && target < this.step()) {
      // The password is kept here: the person did not choose to go back
      this.step.set(target);
    }
    this.fail(field, apiMessage(e));
  }

  private fail(field: string | undefined, message: string): void {
    this.field.set(field);
    this.error.set(message);
  }

  private clearError(): void {
    this.error.set('');
    this.field.set(undefined);
  }
}
