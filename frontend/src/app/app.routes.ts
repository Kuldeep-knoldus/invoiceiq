import { Routes } from '@angular/router';
import { authGuard, roleGuard } from './core/auth/auth.guard';
import { AppShellComponent } from './shared/layout/app-shell/app-shell.component';

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./features/auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: '',
    component: AppShellComponent,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      {
        path: 'dashboard',
        loadComponent: () => import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
      },
      {
        path: 'invoices/:id',
        loadComponent: () =>
          import('./features/invoices/invoice-detail.component').then((m) => m.InvoiceDetailComponent),
      },
      {
        path: 'purchase-orders',
        loadComponent: () =>
          import('./features/purchase-orders/purchase-orders.component').then((m) => m.PurchaseOrdersComponent),
      },
      {
        path: 'vendors',
        loadComponent: () => import('./features/vendors/vendors.component').then((m) => m.VendorsComponent),
      },
      {
        path: 'approvals',
        canActivate: [roleGuard(['ADMIN', 'MANAGER'])],
        loadComponent: () => import('./features/approvals/approvals.component').then((m) => m.ApprovalsComponent),
      },
      {
        path: 'assistant',
        loadComponent: () => import('./features/assistant/assistant.component').then((m) => m.AssistantComponent),
      },
      {
        path: 'notifications',
        loadComponent: () =>
          import('./features/notifications/notifications.component').then((m) => m.NotificationsComponent),
      },
      {
        path: 'organizations',
        loadComponent: () =>
          import('./features/organizations/organizations.component').then((m) => m.OrganizationsComponent),
      },
      {
        path: 'users',
        canActivate: [roleGuard(['ADMIN'])],
        loadComponent: () => import('./features/users/users.component').then((m) => m.UsersComponent),
      },
      {
        path: 'platform',
        loadComponent: () =>
          import('./features/platform/platform-overview.component').then((m) => m.PlatformOverviewComponent),
      },
    ],
  },
  { path: '**', redirectTo: 'dashboard' },
];
