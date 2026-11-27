import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './core/guards';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    loadComponent: () => import('./auth/login').then((m) => m.Login),
  },
  {
    path: 'register',
    canActivate: [guestGuard],
    loadComponent: () => import('./auth/register').then((m) => m.Register),
  },
  {
    path: 'tickets',
    canActivate: [authGuard],
    loadComponent: () => import('./tickets/ticket-list').then((m) => m.TicketList),
  },
  {
    // Avant « tickets/:id » : sinon « new » serait pris pour un identifiant.
    path: 'tickets/new',
    canActivate: [authGuard],
    loadComponent: () => import('./tickets/ticket-form').then((m) => m.TicketForm),
  },
  {
    path: 'tickets/:id/edit',
    canActivate: [authGuard],
    loadComponent: () => import('./tickets/ticket-form').then((m) => m.TicketForm),
  },
  {
    path: 'tickets/:id',
    canActivate: [authGuard],
    loadComponent: () => import('./tickets/ticket-detail').then((m) => m.TicketDetail),
  },
  { path: '', pathMatch: 'full', redirectTo: 'tickets' },
  { path: '**', redirectTo: 'tickets' },
];
