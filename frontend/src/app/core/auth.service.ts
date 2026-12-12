import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { Me } from './models';
import { normalizePhone } from './phone';

/** Session handling: form login, current user and logout (research §2). */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);

  /** Current user; null when not logged in, undefined until first checked. */
  readonly me = signal<Me | null | undefined>(undefined);

  /**
   * Logs in with the phone or the username (spec 004, RF-06). A phone is sent as 10 digits
   * whatever the person typed; anything else is sent as written.
   */
  async login(login: string, password: string): Promise<Me> {
    const value = normalizePhone(login) ?? login.trim();
    const body = new HttpParams().set('login', value).set('password', password);
    await firstValueFrom(
      this.http.post('/api/auth/login', body.toString(), {
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        responseType: 'text',
      }),
    );
    const me = await this.refresh();
    if (!me) {
      throw new Error('login');
    }
    return me;
  }

  /** Reloads the current user; returns null when there is no valid session. */
  async refresh(): Promise<Me | null> {
    try {
      const me = await firstValueFrom(this.http.get<Me>('/api/me'));
      this.me.set(me);
      return me;
    } catch {
      this.me.set(null);
      return null;
    }
  }

  async ensureLoaded(): Promise<Me | null> {
    const current = this.me();
    return current === undefined ? this.refresh() : current;
  }

  async logout(): Promise<void> {
    try {
      await firstValueFrom(this.http.post('/api/auth/logout', null));
    } finally {
      this.me.set(null);
    }
  }
}
