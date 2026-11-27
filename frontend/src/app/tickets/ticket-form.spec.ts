import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { TicketForm } from './ticket-form';
import { AuthService } from '../core/auth.service';
import { Role, Ticket, TicketStatus } from '../core/models';

const ticket = (status: TicketStatus = 'OPEN'): Ticket => ({
  id: 7,
  title: 'Imprimante',
  description: 'En panne',
  status,
  priority: 'MEDIUM',
  requester: { id: 3, displayName: 'Rita' },
  assignee: null,
  createdAt: '2026-11-01T09:00:00Z',
  updatedAt: '2026-11-01T09:00:00Z',
});

function setup(role: Role, id?: string) {
  TestBed.configureTestingModule({
    providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
  });
  TestBed.inject(AuthService)['userState'].set({
    id: 3,
    email: 'r@x.fr',
    displayName: 'Rita',
    role,
  });
  const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  const fixture = TestBed.createComponent(TicketForm);
  if (id) fixture.componentRef.setInput('id', id);
  fixture.detectChanges();
  return {
    fixture,
    navigate,
    ctrl: TestBed.inject(HttpTestingController),
    el: fixture.nativeElement as HTMLElement,
  };
}

function type(el: HTMLElement, name: string, value: string) {
  const field = el.querySelector<HTMLInputElement>(`[formcontrolname="${name}"]`)!;
  field.value = value;
  field.dispatchEvent(new Event(field.tagName === 'SELECT' ? 'change' : 'input'));
}

const submit = (el: HTMLElement) => el.querySelector('form')!.dispatchEvent(new Event('submit'));

describe('TicketForm', () => {
  it('refuse un formulaire vide', async () => {
    const { fixture, ctrl, el } = setup('REQUESTER');
    submit(el);
    await fixture.whenStable();
    ctrl.expectNone('/api/tickets');
    expect(el.textContent).toContain('Le titre est obligatoire');
    expect(el.textContent).toContain('La description est obligatoire');
  });

  it('crée un ticket puis ouvre son détail', async () => {
    const { ctrl, navigate, el } = setup('REQUESTER');
    type(el, 'title', 'Écran');
    type(el, 'description', 'Il clignote');
    type(el, 'priority', 'HIGH');
    submit(el);
    const req = ctrl.expectOne('/api/tickets');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      title: 'Écran',
      description: 'Il clignote',
      priority: 'HIGH',
    });
    req.flush({ ...ticket(), id: 12 }, { status: 201, statusText: 'Created' });
    expect(navigate).toHaveBeenCalledWith(['/tickets', 12]);
  });

  it('affiche les erreurs de validation du serveur (400)', async () => {
    const { fixture, ctrl, el } = setup('REQUESTER');
    type(el, 'title', 'Écran');
    type(el, 'description', 'x');
    submit(el);
    ctrl
      .expectOne('/api/tickets')
      .flush(
        { errors: [{ field: 'title', message: 'Titre refusé' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();
    expect(el.querySelector('[role="alert"]')?.textContent).toContain('Titre refusé');
  });

  it('modifie un ticket : le demandeur n’envoie pas la priorité', async () => {
    const { fixture, ctrl, navigate, el } = setup('REQUESTER', '7');
    ctrl.expectOne('/api/tickets/7').flush(ticket());
    await fixture.whenStable();
    expect(el.querySelector('[formcontrolname="priority"]')).toBeNull();
    expect(el.querySelector<HTMLInputElement>('[formcontrolname="title"]')!.value).toBe(
      'Imprimante',
    );
    type(el, 'title', 'Imprimante 2e étage');
    submit(el);
    const req = ctrl.expectOne('/api/tickets/7');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ title: 'Imprimante 2e étage', description: 'En panne' });
    req.flush(ticket());
    expect(navigate).toHaveBeenCalledWith(['/tickets', 7]);
  });

  it('un agent peut modifier la priorité', async () => {
    const { fixture, ctrl, el } = setup('AGENT', '7');
    ctrl.expectOne('/api/tickets/7').flush(ticket('IN_PROGRESS'));
    await fixture.whenStable();
    type(el, 'priority', 'URGENT');
    submit(el);
    expect(ctrl.expectOne('/api/tickets/7').request.body).toMatchObject({ priority: 'URGENT' });
  });

  it('bloque un demandeur sur un ticket qui n’est plus ouvert', async () => {
    const { fixture, ctrl, el } = setup('REQUESTER', '7');
    ctrl.expectOne('/api/tickets/7').flush(ticket('IN_PROGRESS'));
    await fixture.whenStable();
    expect(el.querySelector('[data-testid="locked"]')).not.toBeNull();
    expect(el.querySelector('form')).toBeNull();
  });
});
