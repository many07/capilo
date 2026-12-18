import { Routes } from '@angular/router';

import { adminGuard, managerGuard } from './core/guards';

// Each page task registers its own lazy route here (tasks.md → Format).
export const routes: Routes = [
  { path: 'ingresar', loadComponent: () => import('./auth/login.page').then((m) => m.LoginPage) },
  {
    path: 'registro',
    loadComponent: () => import('./auth/register.page').then((m) => m.RegisterPage),
  },
  {
    path: 'confirmar-telefono',
    loadComponent: () => import('./auth/verify-phone.page').then((m) => m.VerifyPhonePage),
  },
  {
    path: 'olvide-contrasena',
    loadComponent: () => import('./auth/forgot-password.page').then((m) => m.ForgotPasswordPage),
  },
  {
    path: 'negocios/nuevo',
    canActivate: [managerGuard],
    loadComponent: () => import('./business/add-business.page').then((m) => m.AddBusinessPage),
  },
  {
    path: 'negocios',
    canActivate: [managerGuard],
    loadComponent: () => import('./business/my-businesses.page').then((m) => m.MyBusinessesPage),
  },
  {
    path: 'perfil',
    canActivate: [managerGuard],
    loadComponent: () => import('./account/profile.page').then((m) => m.ProfilePage),
  },
  {
    path: 'admin',
    canActivate: [adminGuard],
    loadComponent: () => import('./admin/admin.page').then((m) => m.AdminPage),
  },
  {
    path: 'gestion/:businessId',
    canActivate: [managerGuard],
    loadComponent: () =>
      import('./manager/manager-shell.component').then((m) => m.ManagerShellComponent),
    children: [
      {
        path: 'servicios',
        loadComponent: () => import('./manager/services.page').then((m) => m.ServicesPage),
      },
      {
        path: 'horarios',
        loadComponent: () => import('./manager/opening-hours.page').then((m) => m.OpeningHoursPage),
      },
      {
        path: 'agenda',
        loadComponent: () => import('./manager/agenda.page').then((m) => m.AgendaPage),
      },
      {
        path: 'cupo',
        loadComponent: () => import('./manager/quota.page').then((m) => m.QuotaPage),
      },
      {
        path: 'facturas',
        loadComponent: () => import('./billing/invoices.page').then((m) => m.InvoicesPage),
      },
      {
        path: 'facturas/nueva',
        loadComponent: () => import('./billing/new-invoice.page').then((m) => m.NewInvoicePage),
      },
      {
        path: 'historial',
        loadComponent: () => import('./billing/client-history.page').then((m) => m.ClientHistoryPage),
      },

      {
        path: 'bloqueos',
        loadComponent: () => import('./manager/blocks.page').then((m) => m.BlocksPage),
      },
      {
        path: 'reserva-manual',
        loadComponent: () =>
          import('./manager/manual-booking.page').then((m) => m.ManualBookingPage),
      },
      { path: '', pathMatch: 'full', redirectTo: 'agenda' },
    ],
  },
  {
    path: 'n/:slug',
    loadComponent: () => import('./public/business.page').then((m) => m.BusinessPage),
  },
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
