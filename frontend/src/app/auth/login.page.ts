import { HttpClient } from '@angular/common/http';
import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { AuthService } from '../core/auth.service';
import { apiMessage } from '../core/error.interceptor';
import { Me } from '../core/models';
import { MessageComponent } from '../shared/message.component';
import { PendingCredentialsService } from './pending-credentials.service';

/** Login with the phone or the username (spec 004, US2). */
@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, RouterLink, MessageComponent],
  template: `
    <div class="auth-page">
      <section class="auth-card">
        <!-- Logo pendiente: reemplazar este texto por la imagen cuando esté lista -->
        <div class="logo"><img src="/logo.png" alt="" width="180" height="48" /></div>
        <h1>Ingresar</h1>
        @if (activada()) {
          <app-message
            text="Tu cuenta está activa. Ingresa con tu usuario o teléfono y tu contraseña."
            kind="success"
          />
        }
        <form [formGroup]="form" (ngSubmit)="submit()">
          <label>
            Teléfono o usuario
            <input
              formControlName="login"
              autocomplete="username"
              autocapitalize="none"
              spellcheck="false"
              placeholder="809-555-1234 o ana.perez"
            />
          </label>
          <label>
            Contraseña
            <span class="password-field">
              <input
                [type]="showPassword() ? 'text' : 'password'"
                formControlName="password"
                autocomplete="current-password"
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
          @if (pendingPhone()) {
            <div class="row">
              <button type="button" class="secondary" (click)="sendNewCode()" [disabled]="busy()">
                Enviar un código nuevo
              </button>
              <button type="button" class="secondary" (click)="goToCode()">
                Ya tengo un código
              </button>
            </div>
          }
          <button type="submit" class="submit" [disabled]="busy()">Ingresar</button>
        </form>
        <p class="links"><a routerLink="/olvide-contrasena">¿Olvidaste tu contraseña?</a></p>
        <p class="links muted">¿No tienes cuenta?</p>
        <p class="links"><a routerLink="/registro">Crear cuenta</a></p>
      </section>
    </div>
  `,
})
export class LoginPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly pending = inject(PendingCredentialsService);

  /** `?activada=1` after confirming the code without stored credentials. */
  readonly activada = input<string>();

  readonly form = inject(FormBuilder).nonNullable.group({
    login: ['', Validators.required],
    password: ['', Validators.required],
  });
  readonly error = signal('');
  readonly busy = signal(false);
  readonly showPassword = signal(false);
  /** Set when the account exists, the password is right but the phone is not confirmed (CA-14). */
  readonly pendingPhone = signal('');

  async ngOnInit(): Promise<void> {
    const me = await this.auth.ensureLoaded();
    if (me) {
      this.goHome(me);
    }
  }

  async submit(): Promise<void> {
    if (this.form.invalid) {
      this.error.set('Ingresa tu teléfono o usuario y tu contraseña.');
      return;
    }
    this.busy.set(true);
    this.error.set('');
    this.pendingPhone.set('');
    const { login, password } = this.form.getRawValue();
    try {
      this.goHome(await this.auth.login(login, password));
    } catch {
      // The username may have been typed: the server answers with the phone the code goes to
      const phone = await this.pendingPhoneOf(login.trim(), password);
      if (phone) {
        this.pending.set(phone, password);
        this.pendingPhone.set(phone);
        this.error.set('Debes confirmar tu teléfono antes de ingresar.');
      } else {
        this.error.set('Usuario, teléfono o contraseña incorrectos, o la cuenta está bloqueada.');
      }
    } finally {
      this.busy.set(false);
    }
  }

  /** Sends a new code by SMS and opens the confirmation page (CA-14). */
  async sendNewCode(): Promise<void> {
    this.busy.set(true);
    try {
      await firstValueFrom(
        this.http.post('/api/auth/verification/resend', { phone: this.pendingPhone() }),
      );
      this.router.navigate(['/confirmar-telefono'], {
        queryParams: { telefono: this.pendingPhone(), canal: 'SMS' },
      });
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }

  goToCode(): void {
    this.router.navigate(['/confirmar-telefono'], {
      queryParams: { telefono: this.pendingPhone() },
    });
  }

  /** Phone of the pending account for that login and password, or null (research §6). */
  private async pendingPhoneOf(login: string, password: string): Promise<string | null> {
    try {
      const status = await firstValueFrom(
        this.http.post<{ pending: boolean; phone: string }>('/api/auth/verification/status', {
          login,
          password,
        }),
      );
      return status.pending ? status.phone : null;
    } catch {
      return null;
    }
  }

  private goHome(me: Me): void {
    if (me.role === 'ADMIN') {
      this.router.navigate(['/admin']);
    } else if (me.businesses.length > 0) {
      this.router.navigate(['/gestion', me.businesses[0].id]);
    } else {
      this.router.navigate(['/negocios/nuevo']);
    }
  }
}
