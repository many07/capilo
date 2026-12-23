// Shapes of the API responses (specs/001-capilo-booking-v0 and specs/003-account-signup-businesses contracts)

export type Role = 'ADMIN' | 'MANAGER';
export type BookingStatus = 'PENDING' | 'CONFIRMED' | 'REJECTED';
export type BookingOrigin = 'REQUEST' | 'MANUAL';
export type DocumentType = 'CEDULA' | 'PASSPORT';

export interface BusinessSummary {
  id: number;
  name: string;
  slug: string;
}

export interface Me {
  username: string;
  fullName: string;
  phone: string;
  email: string;
  emailVerified: boolean;
  documentType: DocumentType | null;
  documentNumber: string | null;
  role: Role;
  businesses: BusinessSummary[];
}

export interface ApiError {
  message: string;
  field?: string;
}

export interface ServiceItem {
  id: number;
  name: string;
  durationMinutes: number;
  /** Null means "Precio a consultar" (spec 003, RF-17). */
  price: number | null;
  active?: boolean;
}

export interface Slots {
  date: string;
  slots: string[];
}

export interface BookingItem {
  id: number;
  clientName: string;
  clientPhone: string;
  /** Null when the booking has no service (spec 008). */
  serviceName: string | null;
  startsAt: string;
  endsAt: string;
  status: BookingStatus;
  origin: BookingOrigin;
}

export const STATUS_LABELS: Record<BookingStatus, string> = {
  PENDING: 'Pendiente',
  CONFIRMED: 'Confirmada',
  REJECTED: 'Rechazada',
};

export const WEEKDAYS = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo'];
