import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { BookingStatus, ServiceItem, Slots } from '../core/models';

export interface PublicBusiness {
  name: string;
  services: ServiceItem[];
}

export interface RequestInput {
  /** Optional (spec 008): null means no service, 60 minutes. */
  serviceId: number | null;
  startsAt: string;
  clientName: string;
  clientPhone: string;
}

export interface RequestStatus {
  businessName: string;
  /** Null when the request has no service (spec 008). */
  serviceName: string | null;
  startsAt: string;
  endsAt: string;
  status: BookingStatus;
}

/** Client for /api/public (contracts/rest-api.md → Público). */
@Injectable({ providedIn: 'root' })
export class PublicApiService {
  private readonly http = inject(HttpClient);

  business(slug: string): Promise<PublicBusiness> {
    return firstValueFrom(this.http.get<PublicBusiness>(`/api/public/businesses/${slug}`));
  }

  /** Without a service, the slots for a 60-minute booking (spec 008). */
  availability(slug: string, serviceId: number | null, date: string): Promise<Slots> {
    let params = new HttpParams().set('date', date);
    if (serviceId !== null) {
      params = params.set('serviceId', serviceId);
    }
    return firstValueFrom(this.http.get<Slots>(`/api/public/businesses/${slug}/availability`, { params }));
  }

  request(slug: string, input: RequestInput): Promise<{ statusToken: string }> {
    return firstValueFrom(
      this.http.post<{ statusToken: string }>(`/api/public/businesses/${slug}/requests`, input),
    );
  }

  status(token: string): Promise<RequestStatus> {
    return firstValueFrom(this.http.get<RequestStatus>(`/api/public/requests/${token}`));
  }
}
