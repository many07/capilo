import { Injectable } from '@angular/core';

export interface PendingCredentials {
  email: string;
  password: string;
}

/**
 * Keeps the email and password of an account waiting for its code, so the person enters right
 * after confirming (research §8). Memory only: never written to any browser storage (Principle V),
 * so a page reload forgets them.
 */
@Injectable({ providedIn: 'root' })
export class PendingCredentialsService {
  private credentials: PendingCredentials | null = null;

  set(email: string, password: string): void {
    this.credentials = { email, password };
  }

  /** Returns the stored credentials for that email and forgets them. */
  take(email: string): PendingCredentials | null {
    const found = this.credentials;
    this.credentials = null;
    return found && found.email.toLowerCase() === email.toLowerCase() ? found : null;
  }

  clear(): void {
    this.credentials = null;
  }
}
