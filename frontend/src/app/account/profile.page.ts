import { HttpClient } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';

import { AuthService } from '../core/auth.service';
import { apiMessage } from '../core/error.interceptor';
import { formatPhone } from '../core/phone';
import { MessageComponent } from '../shared/message.component';

/** "Mi perfil" (spec 003, US4): account data and the optional email validation. */
@Component({
  selector: 'app-profile-page',
  imports: [FormsModule, MessageComponent],
  template: `
    <h1>Mi perfil</h1>
    @if (auth.me(); as me) {
      <div class="card">
        <dl class="profile">
          <dt>Usuario</dt>
          <dd>{{ me.username }}</dd>
          <dt>Nombre completo</dt>
          <dd>{{ me.fullName }}</dd>
          <dt>Teléfono</dt>
          <dd>{{ phone() }}</dd>
          @if (me.documentType) {
            <dt>Documento</dt>
            <dd>
              {{ me.documentType === 'CEDULA' ? 'Cédula' : 'Pasaporte' }} {{ me.documentNumber }}
            </dd>
          }
          <dt>Correo</dt>
          <dd>
            {{ me.email }}
            @if (me.emailVerified) {
              <span class="badge CONFIRMED">Validado</span>
            } @else {
              <span class="badge PENDING">Pendiente de validar</span>
            }
          </dd>
        </dl>
      </div>

      @if (!me.emailVerified) {
        <div class="card">
          @if (!codeSent()) {
            <p>Te enviaremos un código de 6 dígitos a tu correo para validarlo.</p>
            <button type="button" (click)="send()" [disabled]="busy()">Validar correo</button>
          } @else {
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
              </label>
              <div class="row">
                <button type="submit" [disabled]="busy()">Confirmar</button>
                <button type="button" class="secondary" (click)="send()" [disabled]="busy()">
                  Enviar un código nuevo
                </button>
              </div>
            </form>
          }
          <app-message [text]="notice()" kind="success" />
          <app-message [text]="error()" />
        </div>
      } @else {
        <app-message [text]="notice()" kind="success" />
      }
    }
  `,
  styles: `
    .profile {
      display: grid;
      grid-template-columns: max-content 1fr;
      gap: 8px 16px;
      margin: 0;
    }
    .profile dt {
      color: var(--color-muted);
    }
    .profile dd {
      margin: 0;
    }
    @media (max-width: 480px) {
      .profile {
        grid-template-columns: 1fr;
        gap: 2px;
      }
      .profile dd {
        margin-bottom: 8px;
      }
    }
  `,
})
export class ProfilePage implements OnInit {
  private readonly http = inject(HttpClient);
  protected readonly auth = inject(AuthService);

  readonly codeSent = signal(false);
  readonly notice = signal('');
  readonly error = signal('');
  readonly busy = signal(false);
  readonly phone = computed(() => formatPhone(this.auth.me()?.phone ?? ''));

  code = '';

  ngOnInit(): void {
    this.auth.refresh();
  }

  async send(): Promise<void> {
    this.notice.set('');
    this.error.set('');
    this.busy.set(true);
    try {
      const result = await firstValueFrom(
        this.http.post<{ message: string }>('/api/me/email-verification', null),
      );
      this.codeSent.set(true);
      this.code = '';
      this.notice.set(result.message);
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }

  async confirm(): Promise<void> {
    this.notice.set('');
    this.error.set('');
    const code = this.code.replace(/[\s-]/g, '');
    if (!/^\d{6}$/.test(code)) {
      this.error.set('El código debe tener 6 dígitos.');
      return;
    }
    this.busy.set(true);
    try {
      await firstValueFrom(this.http.post('/api/me/email-verification/confirm', { code }));
      await this.auth.refresh();
      this.codeSent.set(false);
      this.notice.set('Tu correo quedó validado.');
    } catch (e) {
      this.error.set(apiMessage(e));
    } finally {
      this.busy.set(false);
    }
  }
}
