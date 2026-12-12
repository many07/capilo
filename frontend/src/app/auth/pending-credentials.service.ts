import { Injectable } from '@angular/core';

export interface PendingCredentials {
  phone: string;
  password: string;
}

/**
 * Keeps the phone and password of an account waiting for its code, so the person enters right
 * after confirming. Memory only: never written to any browser storage (Principle V), so a page
 * reload forgets them.
 */
@Injectable({ providedIn: 'root' })
export class PendingCredentialsService {
  private credentials: PendingCredentials | null = null;

  set(phone: string, password: string): void {
    this.credentials = { phone, password };
  }

  /** Returns the stored credentials for that phone and forgets them. */
  take(phone: string): PendingCredentials | null {
    const found = this.credentials;
    this.credentials = null;
    return found && found.phone === phone ? found : null;
  }

  clear(): void {
    this.credentials = null;
  }
}
