import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';

import { ApiError } from './models';

const SESSION_FREE = ['/api/auth/', '/api/me', '/api/public/'];

/** Sends the user to the login page when a management call answers 401. */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const router = inject(Router);
  return next(req).pipe(
    catchError((error: unknown) => {
      if (
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        !SESSION_FREE.some((prefix) => req.url.startsWith(prefix))
      ) {
        router.navigate(['/ingresar']);
      }
      return throwError(() => error);
    }),
  );
};

/** Spanish message to show for a failed call (the API already writes them in Spanish). */
export function apiMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const body = error.error as ApiError | null;
    if (body && typeof body === 'object' && body.message) {
      return body.message;
    }
    if (error.status === 0) {
      return 'No hay conexión con el servidor. Intenta de nuevo.';
    }
    if (error.status === 401) {
      return 'Tu sesión terminó. Ingresa de nuevo.';
    }
    if (error.status === 403) {
      return 'No tienes permiso para realizar esta acción.';
    }
  }
  return 'Ocurrió un error inesperado. Intenta de nuevo.';
}

/** Field the API flagged as invalid, if any. */
export function apiField(error: unknown): string | undefined {
  return error instanceof HttpErrorResponse ? (error.error as ApiError | null)?.field : undefined;
}
