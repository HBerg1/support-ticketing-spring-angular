import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { TicketDetail } from './ticket-detail';
import { AuthService } from '../core/auth.service';
import { Comment, Role, Ticket, User } from '../core/models';

const ticket: Ticket = {
  id: 7,
  title: 'Imprimante',
  description: 'En panne',
  status: 'OPEN',
  priority: 'MEDIUM',
  requester: { id: 3, displayName: 'Rita' },
  assignee: null,
  createdAt: '2026-11-01T09:00:00Z',
  updatedAt: '2026-11-01T09:00:00Z',
};
const comment: Comment = {
  id: 1,
  ticketId: 7,
  author: { id: 2, displayName: 'Alain' },
  body: 'Je passe voir.',
  createdAt: '2026-11-02T09:00:00Z',
};
const user = (id: number, role: Role): User => ({
  id,
  email: `${id}@x.fr`,
  displayName: `U${id}`,
  role,
});

async function setup(me: User) {
  TestBed.configureTestingModule({
    providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
  });
  TestBed.inject(AuthService)['userState'].set(me);
  const ctrl = TestBed.inject(HttpTestingController);
  const fixture = TestBed.createComponent(TicketDetail);
  fixture.componentRef.setInput('id', '7');
  fixture.detectChanges();
  await fixture.whenStable();
  ctrl.expectOne('/api/tickets/7').flush(ticket);
  if (me.role !== 'REQUESTER') {
    ctrl.expectOne((r) => r.url === '/api/users').flush([user(2, 'AGENT'), user(3, 'REQUESTER')]);
  }
  ctrl.expectOne('/api/tickets/7/comments').flush([comment]);
  await fixture.whenStable();
  return { fixture, ctrl, el: fixture.nativeElement as HTMLElement };
}

const byText = (el: HTMLElement, text: string) =>
  Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes(text))!;

describe('TicketDetail', () => {
  it('affiche le ticket et ses commentaires, sans actions de personnel pour un demandeur', async () => {
    const { el } = await setup(user(3, 'REQUESTER'));
    expect(el.textContent).toContain('Imprimante');
    expect(el.querySelectorAll('[data-testid="comment"]').length).toBe(1);
    expect(el.querySelector('[data-testid="staff-actions"]')).toBeNull();
    expect(el.textContent).not.toContain('Supprimer');
    // propriétaire d'un ticket OPEN : peut modifier
    expect(el.querySelector('a[href="/tickets/7/edit"]')).not.toBeNull();
  });

  it('un autre demandeur ne peut pas modifier', async () => {
    const { el } = await setup(user(9, 'REQUESTER'));
    expect(el.querySelector('a[href="/tickets/7/edit"]')).toBeNull();
  });

  it('un agent change le statut ; une transition refusée affiche le 409', async () => {
    const { fixture, ctrl, el } = await setup(user(2, 'AGENT'));
    byText(el, 'En cours').click();
    let req = ctrl.expectOne('/api/tickets/7');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ status: 'IN_PROGRESS' });
    req.flush({ ...ticket, status: 'IN_PROGRESS' });
    await fixture.whenStable();
    expect(el.querySelector('[data-testid="status"]')?.textContent).toContain('En cours');

    byText(el, 'Résolu').click();
    req = ctrl.expectOne('/api/tickets/7');
    req.flush({ detail: 'Transition interdite' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    expect(el.querySelector('[data-testid="action-error"]')?.textContent).toContain('interdite');
  });

  it('un agent s’assigne le ticket', async () => {
    const { fixture, ctrl, el } = await setup(user(2, 'AGENT'));
    byText(el, "M'assigner").click();
    const req = ctrl.expectOne('/api/tickets/7/assignee');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ assigneeId: 2 });
    req.flush({ ...ticket, status: 'IN_PROGRESS', assignee: { id: 2, displayName: 'U2' } });
    await fixture.whenStable();
    expect(el.querySelector('[data-testid="assignee"]')?.textContent).toContain('U2');
  });

  it('seul un admin voit « Supprimer » ; suppression après confirmation', async () => {
    const { fixture, ctrl, el } = await setup(user(1, 'ADMIN'));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    byText(el, 'Supprimer').click();
    fixture.detectChanges();
    ctrl.expectNone('/api/tickets/7');
    byText(el, 'Confirmer').click();
    const req = ctrl.expectOne('/api/tickets/7');
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
    expect(navigate).toHaveBeenCalledWith('/tickets');
  });

  it('ajoute un commentaire, et refuse un commentaire vide', async () => {
    const { fixture, ctrl, el } = await setup(user(3, 'REQUESTER'));
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    ctrl.expectNone('/api/tickets/7/comments');

    const area = el.querySelector('textarea')!;
    area.value = 'Merci';
    area.dispatchEvent(new Event('input'));
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    const req = ctrl.expectOne('/api/tickets/7/comments');
    expect(req.request.body).toEqual({ body: 'Merci' });
    req.flush({ ...comment, id: 2, body: 'Merci' }, { status: 201, statusText: 'Created' });
    await fixture.whenStable();
    expect(el.querySelectorAll('[data-testid="comment"]').length).toBe(2);
  });

  it('affiche le 404', async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(AuthService)['userState'].set(user(3, 'REQUESTER'));
    const ctrl = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(TicketDetail);
    fixture.componentRef.setInput('id', '99');
    fixture.detectChanges();
    ctrl
      .expectOne('/api/tickets/99')
      .flush({ detail: 'Ressource absente' }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();
    expect(
      (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent,
    ).toContain('absente');
  });
});
