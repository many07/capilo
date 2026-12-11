import { Routes } from '@angular/router';

import { adminGuard, managerGuard } from './core/guards';

// Each page task registers its own lazy route here (tasks.md → Format).
export const routes: Routes = [
  { path: 'ingresar', loadComponent: () => import('./auth/login.page').then((m) => m.LoginPage) },
  { path: 'registro', loadComponent: () => import('./auth/register.page').then((m) => m.RegisterPage) },
  {
    path: 'confirmar-correo',
    loadComponent: () => import('./auth/verify-email.page').then((m) => m.VerifyEmailPage),
  },
  {
    path: 'olvide-contrasena',
    loadComponent: () => import('./auth/forgot-password.page').then((m) => m.ForgotPasswordPage),
  },
  {
    path: 'nueva-contrasena',
    loadComponent: () => import('./auth/new-password.page').then((m) => m.NewPasswordPage),
  },
  {
    path: 'admin',
    canActivate: [adminGuard],
    loadComponent: () => import('./admin/admin.page').then((m) => m.AdminPage),
  },
  {
    path: 'gestion/:businessId',
    canActivate: [managerGuard],
    loadComponent: () => import('./manager/manager-shell.component').then((m) => m.ManagerShellComponent),
    children: [
      {
        path: 'servicios',
        loadComponent: () => import('./manager/services.page').then((m) => m.ServicesPage),
      },
      {
        path: 'horarios',
        loadComponent: () => import('./manager/opening-hours.page').then((m) => m.OpeningHoursPage),
      },
      { path: 'agenda', loadComponent: () => import('./manager/agenda.page').then((m) => m.AgendaPage) },
      { path: 'cupo', loadComponent: () => import('./manager/quota.page').then((m) => m.QuotaPage) },
      { path: 'bloqueos', loadComponent: () => import('./manager/blocks.page').then((m) => m.BlocksPage) },
      {
        path: 'reserva-manual',
        loadComponent: () => import('./manager/manual-booking.page').then((m) => m.ManualBookingPage),
      },
      { path: '', pathMatch: 'full', redirectTo: 'agenda' },
    ],
  },
  { path: 'n/:slug', loadComponent: () => import('./public/business.page').then((m) => m.BusinessPage) },
  {
    path: 'solicitud/:token',
    loadComponent: () => import('./public/request-status.page').then((m) => m.RequestStatusPage),
  },
  {
    path: 'sin-permiso',
    loadComponent: () => import('./shared/forbidden.page').then((m) => m.ForbiddenPage),
  },
  { path: '', pathMatch: 'full', redirectTo: 'ingresar' },
  { path: '**', redirectTo: 'ingresar' },
];
