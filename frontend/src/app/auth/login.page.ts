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

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, RouterLink, MessageComponent],
  template: `
    <div class="auth-page">
      <section class="auth-card">
        <!-- Logo pendiente: reemplazar este texto por la imagen cuando esté lista -->
        <div class="logo" aria-hidden="true">Capilo</div>
        <h1>Ingresar</h1>
        @if (activada()) {
          <app-message
            text="Tu cuenta está activa. Ingresa con tu correo y contraseña."
            kind="success"
          />
        }
        <form [formGroup]="form" (ngSubmit)="submit()">
          <label>
            Correo
            <input type="email" formControlName="email" autocomplete="email" />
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
          @if (pendingEmail()) {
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
        <p class="links muted">¿Tienes un salón?</p>
        <p class="links"><a routerLink="/registro">Registra tu negocio</a></p>
      </section>
    </div>
  `,
})
export class LoginPage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly pending = inject(PendingCredentialsService);

  /** `?activada=1` after confirming the code without stored credentials (spec 002, research §8). */
  readonly activada = input<string>();

  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  readonly error = signal('');
  readonly busy = signal(false);
  readonly showPassword = signal(false);
  /** Set when the account exists, the password is right but the email is not confirmed (CA-04). */
  readonly pendingEmail = signal('');

  async ngOnInit(): Promise<void> {
    const me = await this.auth.ensureLoaded();
    if (me) {
      this.goHome(me);
    }
  }

  async submit(): Promise<void> {
    if (this.form.invalid) {
      this.error.set('Ingresa tu correo y tu contraseña.');
      return;
    }
    this.busy.set(true);
    this.error.set('');
    this.pendingEmail.set('');
    const { email, password } = this.form.getRawValue();
    try {
      this.goHome(await this.auth.login(email, password));
    } catch {
      if (await this.isPending(email, password)) {
        this.pending.set(email, password);
        this.pendingEmail.set(email);
        this.error.set('Debes confirmar tu correo antes de ingresar.');
      } else {
        this.error.set('Correo o contraseña incorrectos, o la cuenta está bloqueada.');
      }
    } finally {
      this.busy.set(false);
    }
  }

  /** Sends a new code and opens the confirmation page (RF-07). */
  async sendNewCode(): Promise<void> {
    this.busy.set(true);
    try {
      await firstValueFrom(
        this.http.post('/api/auth/verification/resend', { email: this.pendingEmail() }),
      );
      this.goToCode();
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }

  goToCode(): void {
    this.router.navigate(['/confirmar-correo'], { queryParams: { correo: this.pendingEmail() } });
  }

  private async isPending(email: string, password: string): Promise<boolean> {
    try {
      const status = await firstValueFrom(
        this.http.post<{ pending: boolean }>('/api/auth/verification/status', { email, password }),
      );
      return status.pending;
    } catch {
      return false;
    }
  }

  private goHome(me: Me): void {
    if (me.role === 'ADMIN') {
      this.router.navigate(['/admin']);
    } else if (me.businesses.length > 0) {
      this.router.navigate(['/gestion', me.businesses[0].id]);
    } else {
      this.router.navigate(['/sin-permiso']);
    }
  }
}
