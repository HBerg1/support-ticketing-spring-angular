import { Role, TicketStatus } from './models';

/** Transitions de statut de la SPEC (le serveur reste l'autorité : il répond 409 sinon). */
export function nextStatuses(current: TicketStatus, role: Role | null): TicketStatus[] {
  switch (current) {
    case 'OPEN':
      return ['IN_PROGRESS'];
    case 'IN_PROGRESS':
      return ['RESOLVED'];
    case 'RESOLVED':
      return ['IN_PROGRESS', 'CLOSED'];
    case 'CLOSED':
      return role === 'ADMIN' ? ['OPEN'] : [];
  }
}
