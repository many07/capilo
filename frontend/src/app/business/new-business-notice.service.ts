import { Injectable } from '@angular/core';

/**
 * Remembers the business that was just created, so its agenda shows the default schedule notice
 * once (spec 005, RF-05). Memory only: a reload forgets it (CA-08, research §2).
 */
@Injectable({ providedIn: 'root' })
export class NewBusinessNoticeService {
  private businessId: number | null = null;

  mark(businessId: number): void {
    this.businessId = businessId;
  }

  /** True only the first time it is asked for the business just created. */
  take(businessId: number): boolean {
    const found = this.businessId === businessId;
    if (found) {
      this.businessId = null;
    }
    return found;
  }
}
