import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { BusinessSummary } from '../core/models';

/** Only name, address and RNC: the 11 default services are added by the server (spec 004, US3). */
export interface NewBusiness {
  name: string;
  address: string;
  rnc: string | null;
}

/** Adding businesses after registration (spec 003; spec 004, contracts → Negocios). */
@Injectable({ providedIn: 'root' })
export class BusinessApiService {
  private readonly http = inject(HttpClient);

  createBusiness(business: NewBusiness): Promise<BusinessSummary> {
    return firstValueFrom(this.http.post<BusinessSummary>('/api/businesses', business));
  }
}
