import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { BookingItem, BookingStatus, ServiceItem, Slots } from '../core/models';

export interface ManagedBusiness {
  id: number;
  name: string;
  slug: string;
  hourlyQuota: number;
}

export interface ServiceInput {
  name: string;
  durationMinutes: number;
  /** Null means "Precio a consultar" (spec 003, RF-17). */
  price: number | null;
  active?: boolean;
}

export interface OpeningRange {
  id: number;
  dayOfWeek: number;
  opensAt: string;
  closesAt: string;
}

export interface Block {
  id: number;
  startsAt: string;
  endsAt: string;
  reason: string | null;
}

export interface BlockInput {
  startsAt: string;
  endsAt: string;
  reason?: string | null;
}

export interface ManualBookingInput {
  /** Optional (spec 008): null means no service, 60 minutes. */
  serviceId: number | null;
  startsAt: string;
  clientName: string;
  clientPhone: string;
}

/** Client for /api/businesses/{id}/… (contracts/rest-api.md → Gestor). */
@Injectable({ providedIn: 'root' })
export class ManagerApiService {
  private readonly http = inject(HttpClient);

  business(id: number): Promise<ManagedBusiness> {
    return firstValueFrom(this.http.get<ManagedBusiness>(`/api/businesses/${id}`));
  }

  // Services (HU7)
  services(businessId: number): Promise<ServiceItem[]> {
    return firstValueFrom(this.http.get<ServiceItem[]>(`/api/businesses/${businessId}/services`));
  }

  createService(businessId: number, input: ServiceInput): Promise<ServiceItem> {
    return firstValueFrom(
      this.http.post<ServiceItem>(`/api/businesses/${businessId}/services`, input),
    );
  }

  updateService(businessId: number, serviceId: number, input: ServiceInput): Promise<ServiceItem> {
    return firstValueFrom(
      this.http.put<ServiceItem>(`/api/businesses/${businessId}/services/${serviceId}`, input),
    );
  }

  // Opening hours (HU2)
  openingHours(businessId: number): Promise<OpeningRange[]> {
    return firstValueFrom(
      this.http.get<OpeningRange[]>(`/api/businesses/${businessId}/opening-hours`),
    );
  }

  createOpeningRange(businessId: number, input: Omit<OpeningRange, 'id'>): Promise<OpeningRange> {
    return firstValueFrom(
      this.http.post<OpeningRange>(`/api/businesses/${businessId}/opening-hours`, input),
    );
  }

  updateOpeningRange(
    businessId: number,
    rangeId: number,
    input: Omit<OpeningRange, 'id'>,
  ): Promise<OpeningRange> {
    return firstValueFrom(
      this.http.put<OpeningRange>(`/api/businesses/${businessId}/opening-hours/${rangeId}`, input),
    );
  }

  deleteOpeningRange(businessId: number, rangeId: number): Promise<unknown> {
    return firstValueFrom(
      this.http.delete(`/api/businesses/${businessId}/opening-hours/${rangeId}`),
    );
  }

  // Quota (HU5)
  updateQuota(businessId: number, hourlyQuota: unknown): Promise<ManagedBusiness> {
    return firstValueFrom(
      this.http.put<ManagedBusiness>(`/api/businesses/${businessId}/quota`, { hourlyQuota }),
    );
  }

  // Blocks (HU3)
  blocks(businessId: number): Promise<Block[]> {
    return firstValueFrom(this.http.get<Block[]>(`/api/businesses/${businessId}/blocks`));
  }

  createBlock(businessId: number, input: BlockInput): Promise<Block> {
    return firstValueFrom(this.http.post<Block>(`/api/businesses/${businessId}/blocks`, input));
  }

  updateBlock(businessId: number, blockId: number, input: BlockInput): Promise<Block> {
    return firstValueFrom(
      this.http.put<Block>(`/api/businesses/${businessId}/blocks/${blockId}`, input),
    );
  }

  deleteBlock(businessId: number, blockId: number): Promise<unknown> {
    return firstValueFrom(this.http.delete(`/api/businesses/${businessId}/blocks/${blockId}`));
  }

  // Bookings (HU1, HU6, HU8)
  bookings(
    businessId: number,
    filter: { from?: string; to?: string; status?: BookingStatus },
  ): Promise<BookingItem[]> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filter)) {
      if (value) {
        params = params.set(key, value);
      }
    }
    return firstValueFrom(
      this.http.get<BookingItem[]>(`/api/businesses/${businessId}/bookings`, { params }),
    );
  }

  approve(businessId: number, bookingId: number): Promise<BookingItem> {
    return firstValueFrom(
      this.http.post<BookingItem>(
        `/api/businesses/${businessId}/bookings/${bookingId}/approve`,
        null,
      ),
    );
  }

  reject(businessId: number, bookingId: number): Promise<BookingItem> {
    return firstValueFrom(
      this.http.post<BookingItem>(
        `/api/businesses/${businessId}/bookings/${bookingId}/reject`,
        null,
      ),
    );
  }

  createManualBooking(businessId: number, input: ManualBookingInput): Promise<BookingItem> {
    return firstValueFrom(
      this.http.post<BookingItem>(`/api/businesses/${businessId}/bookings`, input),
    );
  }

  /** Without a service, the slots for a 60-minute booking (spec 008). */
  availability(businessId: number, serviceId: number | null, date: string): Promise<Slots> {
    let params = new HttpParams().set('date', date);
    if (serviceId !== null) {
      params = params.set('serviceId', serviceId);
    }
    return firstValueFrom(
      this.http.get<Slots>(`/api/businesses/${businessId}/availability`, { params }),
    );
  }
}
