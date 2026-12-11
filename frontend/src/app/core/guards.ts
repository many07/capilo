import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';

export const authGuard: CanActivateFn = async () => {
  const me = await inject(AuthService).ensureLoaded();
  return me ? true : inject(Router).parseUrl('/ingresar');
};

export const adminGuard: CanActivateFn = async () => {
  const router = inject(Router);
  const me = await inject(AuthService).ensureLoaded();
  if (!me) {
    return router.parseUrl('/ingresar');
  }
  return me.role === 'ADMIN' ? true : router.parseUrl('/sin-permiso');
};

export const managerGuard: CanActivateFn = async () => {
  const router = inject(Router);
  const me = await inject(AuthService).ensureLoaded();
  if (!me) {
    return router.parseUrl('/ingresar');
  }
  return me.role === 'MANAGER' ? true : router.parseUrl('/sin-permiso');
};
