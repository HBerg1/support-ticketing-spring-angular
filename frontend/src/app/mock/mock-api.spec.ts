import { HttpRequest, HttpHeaders, HttpParams } from '@angular/common/http';
import { MockBackend } from './mock-api';
import { Ticket, TicketPage, User } from '../core/models';

function req(
  method: string,
  url: string,
  opts: { token?: string; body?: unknown; params?: Record<string, string> } = {},
): HttpRequest<unknown> {
  return new HttpRequest(method as 'GET', url, opts.body ?? null, {
    headers: opts.token ? new HttpHeaders({ Authorization: `Bearer ${opts.token}` }) : undefined,
    params: new HttpParams({ fromObject: opts.params ?? {} }),
  } as never);
}

function call(backend: MockBackend, r: HttpRequest<unknown>) {
  try {
    return backend.handle(r);
  } catch (e) {
    const err = e as { status: number; problem: unknown };
    return { status: err.status, body: err.problem as { errors?: unknown[]; status?: number } };
  }
}

describe('MockBackend', () => {
  let backend: MockBackend;
  const login = (email: string) =>
    (
      call(backend, req('POST', '/api/auth/login', { body: { email, password: 'password123' } }))
        .body as { accessToken: string }
    ).accessToken;

  beforeEach(() => (backend = new MockBackend()));

  it('connecte un utilisateur et refuse un mauvais mot de passe (401)', () => {
    expect(login('agent@example.com')).toBeTruthy();
    const bad = call(
      backend,
      req('POST', '/api/auth/login', { body: { email: 'agent@example.com', password: 'x' } }),
    );
    expect(bad.status).toBe(401);
  });

  it('refuse sans token (401) et avec un champ invalide (400 ProblemDetail)', () => {
    expect(call(backend, req('GET', '/api/me')).status).toBe(401);
    const res = call(
      backend,
      req('POST', '/api/auth/register', { body: { email: 'x', password: '1', displayName: '' } }),
    );
    expect(res.status).toBe(400);
    expect((res.body as { errors: unknown[] }).errors.length).toBe(3);
  });

  it('refuse un e-mail déjà pris (409)', () => {
    const body = { email: 'rita@example.com', password: 'password123', displayName: 'R' };
    expect(call(backend, req('POST', '/api/auth/register', { body })).status).toBe(409);
  });

  it('un demandeur ne voit que ses tickets, 404 sur ceux des autres', () => {
    const token = login('rita@example.com');
    const me = call(backend, req('GET', '/api/me', { token })).body as User;
    const page = call(backend, req('GET', '/api/tickets', { token })).body as TicketPage;
    expect(page.totalElements).toBeGreaterThan(0);
    expect(page.content.every((t) => t.requester.id === me.id)).toBe(true);
    const other = call(backend, req('GET', '/api/tickets', { token: login('agent@example.com') }))
      .body as TicketPage;
    const foreign = other.content.find((t) => t.requester.id !== me.id) as Ticket;
    expect(call(backend, req('GET', `/api/tickets/${foreign.id}`, { token })).status).toBe(404);
  });

  it('filtre, pagine et valide les paramètres', () => {
    const token = login('agent@example.com');
    const page = call(
      backend,
      req('GET', '/api/tickets', { token, params: { size: '5', status: 'OPEN' } }),
    ).body as TicketPage;
    expect(page.content.length).toBeLessThanOrEqual(5);
    expect(page.content.every((t) => t.status === 'OPEN')).toBe(true);
    expect(
      call(backend, req('GET', '/api/tickets', { token, params: { size: '500' } })).status,
    ).toBe(400);
  });

  it('applique les transitions de statut (409) et les droits (403)', () => {
    const agent = login('agent@example.com');
    const open = (
      call(backend, req('GET', '/api/tickets', { token: agent, params: { status: 'OPEN' } }))
        .body as TicketPage
    ).content[0];
    const patch = (token: string, body: unknown) =>
      call(backend, req('PATCH', `/api/tickets/${open.id}`, { token, body }));
    expect(patch(agent, { status: 'CLOSED' }).status).toBe(409);
    expect(patch(agent, { status: 'IN_PROGRESS' }).status).toBe(200);
    const requesterToken = login(open.requester.id === 3 ? 'rita@example.com' : 'remi@example.com');
    expect(patch(requesterToken, { title: 'Nouveau' }).status).toBe(403);
  });

  it('refuse d’assigner un demandeur (409) et limite la suppression à ADMIN (403)', () => {
    const agent = login('agent@example.com');
    const res = call(
      backend,
      req('PUT', '/api/tickets/1/assignee', { token: agent, body: { assigneeId: 3 } }),
    );
    expect(res.status).toBe(409);
    expect(call(backend, req('DELETE', '/api/tickets/1', { token: agent })).status).toBe(403);
    expect(
      call(backend, req('DELETE', '/api/tickets/1', { token: login('admin@example.com') })).status,
    ).toBe(204);
  });

  it('désassigner un ticket en cours le remet ouvert, un assigné inconnu donne 404', () => {
    const agent = login('agent@example.com');
    const me = call(backend, req('GET', '/api/me', { token: agent })).body as unknown as User;
    const created = call(
      backend,
      req('POST', '/api/tickets', {
        token: login('rita@example.com'),
        body: { title: 'Titre', description: 'Description' },
      }),
    ).body as unknown as Ticket;
    const assign = (assigneeId: number | null) =>
      call(
        backend,
        req('PUT', `/api/tickets/${created.id}/assignee`, { token: agent, body: { assigneeId } }),
      );
    expect((assign(me.id).body as unknown as Ticket).status).toBe('IN_PROGRESS');
    const after = assign(null).body as unknown as Ticket;
    expect(after.assignee).toBeNull();
    expect(after.status).toBe('OPEN');
    expect(assign(999999).status).toBe(404);
  });

  it('la recherche par titre ignore les accents et la casse', () => {
    const token = login('agent@example.com');
    const create = (title: string) =>
      call(backend, req('POST', '/api/tickets', { token, body: { title, description: 'D' } }));
    create('Zzx Écran cassé');
    create('Zzx reseau lent');
    const search = (q: string) =>
      (
        call(backend, req('GET', '/api/tickets', { token, params: { q } })).body as unknown as {
          totalElements: number;
        }
      ).totalElements;
    expect(search('zzx ecran')).toBe(1);
    expect(search('ZZX ÉCRAN')).toBe(1);
    expect(search('zzx réseau')).toBe(1);
  });

  it('crée un ticket retrouvable et ajoute un commentaire', () => {
    const token = login('rita@example.com');
    const created = call(
      backend,
      req('POST', '/api/tickets', { token, body: { title: 'T', description: 'D' } }),
    );
    expect(created.status).toBe(201);
    const id = (created.body as Ticket).id;
    expect(
      call(backend, req('POST', `/api/tickets/${id}/comments`, { token, body: { body: 'salut' } }))
        .status,
    ).toBe(201);
    expect(
      (call(backend, req('GET', `/api/tickets/${id}/comments`, { token })).body as unknown[])
        .length,
    ).toBe(1);
  });
});
