import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { TicketList } from './ticket-list';
import { AuthService } from '../core/auth.service';
import { Ticket, TicketPage, User } from '../core/models';

const ticket = (id: number): Ticket => ({
  id,
  title: `Ticket ${id}`,
  description: 'd',
  status: 'OPEN',
  priority: 'HIGH',
  requester: { id: 3, displayName: 'Rita' },
  assignee: null,
  createdAt: '2026-11-01T09:00:00Z',
  updatedAt: '2026-11-01T09:00:00Z',
});

const page = (ids: number[], p = 0, totalPages = 2): TicketPage => ({
  content: ids.map(ticket),
  page: p,
  size: 10,
  totalElements: 12,
  totalPages,
});

const agent: User = { id: 2, email: 'a@x.fr', displayName: 'Alain', role: 'AGENT' };

async function setup(user: User) {
  TestBed.configureTestingModule({
    providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
  });
  TestBed.inject(AuthService)['userState'].set(user);
  const ctrl = TestBed.inject(HttpTestingController);
  const fixture = TestBed.createComponent(TicketList);
  fixture.detectChanges();
  return { fixture, ctrl, el: fixture.nativeElement as HTMLElement };
}

const isList = (r: { url: string }) => r.url === '/api/tickets';

describe('TicketList', () => {
  it('affiche les tickets et charge les assignables pour un agent', async () => {
    const { fixture, ctrl, el } = await setup(agent);
    ctrl.expectOne('/api/users').flush([agent, { ...agent, id: 3, role: 'REQUESTER' }]);
    ctrl.expectOne(isList).flush(page([1, 2]));
    await fixture.whenStable();
    expect(el.querySelectorAll('[data-testid="ticket-row"]').length).toBe(2);
    expect(el.textContent).toContain('Page 1 sur 2');
    expect(el.textContent).toContain('Assigné à');
    // seul l'agent figure parmi les assignables
    expect(el.querySelectorAll('[formcontrolname="assigneeId"] option').length).toBe(2);
  });

  it('n’appelle pas /api/users et masque le filtre « assigné » pour un demandeur', async () => {
    const { fixture, ctrl, el } = await setup({ ...agent, role: 'REQUESTER' });
    ctrl.expectNone('/api/users');
    ctrl.expectOne(isList).flush(page([1]));
    await fixture.whenStable();
    expect(el.querySelector('[formcontrolname="assigneeId"]')).toBeNull();
  });

  it('envoie les filtres au serveur et revient à la page 0', async () => {
    const { fixture, ctrl, el } = await setup({ ...agent, role: 'REQUESTER' });
    ctrl.expectOne(isList).flush(page([1]));
    fixture.componentInstance['filters'].patchValue({
      q: ' vpn ',
      status: 'OPEN',
      priority: 'HIGH',
    });
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    const req = ctrl.expectOne(isList);
    expect(req.request.params.get('q')).toBe('vpn');
    expect(req.request.params.get('status')).toBe('OPEN');
    expect(req.request.params.get('priority')).toBe('HIGH');
    expect(req.request.params.get('page')).toBe('0');
    req.flush(page([]));
    await fixture.whenStable();
    expect(el.querySelector('[data-testid="empty"]')).not.toBeNull();
  });

  it('pagine avec Précédent / Suivant', async () => {
    const { fixture, ctrl, el } = await setup({ ...agent, role: 'REQUESTER' });
    ctrl.expectOne(isList).flush(page([1]));
    await fixture.whenStable();
    const [previous, next] = Array.from(el.querySelectorAll<HTMLButtonElement>('.pager button'));
    expect(previous.disabled).toBe(true);
    next.click();
    const req = ctrl.expectOne(isList);
    expect(req.request.params.get('page')).toBe('1');
    req.flush(page([11], 1));
    await fixture.whenStable();
    expect(el.textContent).toContain('Page 2 sur 2');
    expect(next.disabled).toBe(true);
  });

  it('affiche l’erreur de l’API (400)', async () => {
    const { fixture, ctrl, el } = await setup({ ...agent, role: 'REQUESTER' });
    ctrl
      .expectOne(isList)
      .flush({ detail: 'Paramètre invalide' }, { status: 400, statusText: 'Bad Request' });
    await fixture.whenStable();
    expect(el.querySelector('[role="alert"]')?.textContent).toContain('Paramètre invalide');
  });
});
