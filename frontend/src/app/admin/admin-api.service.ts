import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface ManagerRef {
  id: number;
  username: string;
  fullName: string;
  phone: string;
  email: string;
  blocked: boolean;
}

export interface AdminBusiness {
  id: number;
  name: string;
  slug: string;
  managers: ManagerRef[];
}

export interface AdminManager {
  id: number;
  username: string;
  fullName: string;
  phone: string;
  email: string;
  blocked: boolean;
  businesses: { id: number; name: string }[];
}

/** Client for /api/admin (contracts/rest-api.md → Administrador). */
@Injectable({ providedIn: 'root' })
export class AdminApiService {
  private readonly http = inject(HttpClient);

  businesses(): Promise<AdminBusiness[]> {
    return firstValueFrom(this.http.get<AdminBusiness[]>('/api/admin/businesses'));
  }

  managers(): Promise<AdminManager[]> {
    return firstValueFrom(this.http.get<AdminManager[]>('/api/admin/managers'));
  }

  grant(businessId: number, userId: number): Promise<unknown> {
    return firstValueFrom(
      this.http.put(`/api/admin/businesses/${businessId}/managers/${userId}`, null),
    );
  }

  revoke(businessId: number, userId: number): Promise<unknown> {
    return firstValueFrom(
      this.http.delete(`/api/admin/businesses/${businessId}/managers/${userId}`),
    );
  }

  setBlocked(userId: number, blocked: boolean): Promise<unknown> {
    const action = blocked ? 'block' : 'unblock';
    return firstValueFrom(this.http.post(`/api/admin/managers/${userId}/${action}`, null));
  }
}
