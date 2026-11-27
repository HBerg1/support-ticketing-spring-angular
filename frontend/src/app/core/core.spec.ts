import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService } from './auth.service';
import { authInterceptor } from './auth.interceptor';
import { authGuard, guestGuard, staffGuard } from './guards';
import { TicketService } from './ticket.service';
import { User } from './models';

const agent: User = { id: 2, email: 'a@x.fr', displayName: 'A', role: 'AGENT' };

function setup() {
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      provideHttpClient(withInterceptors([authInterceptor])),
      provideHttpClientTesting(),
    ],
  });
  return {
    auth: TestBed.inject(AuthService),
    http: TestBed.inject(HttpClient),
    ctrl: TestBed.inject(HttpTestingController),
    router: TestBed.inject(Router),
  };
}

describe('AuthService et intercepteur JWT', () => {
  beforeEach(() => sessionStorage.clear());

  it('stocke le token à la connexion et l’ajoute aux appels /api', () => {
    const { auth, http, ctrl } = setup();
    auth.login({ email: 'a@x.fr', password: 'pw' }).subscribe();
    ctrl.expectOne('/api/auth/login').flush({
      accessToken: 'tok',
      tokenType: 'Bearer',
      expiresIn: 900,
      user: agent,
    });
    expect(sessionStorage.getItem('support-ticketing.token')).toBe('tok');
    expect(auth.role()).toBe('AGENT');
    expect(auth.isStaff()).toBe(true);

    http.get('/api/me').subscribe();
    expect(ctrl.expectOne('/api/me').request.headers.get('Authorization')).toBe('Bearer tok');
  });

  it('n’ajoute pas le token à la connexion', () => {
    sessionStorage.setItem('support-ticketing.token', 'old');
    const { http, ctrl } = setup();
    http.post('/api/auth/login', {}).subscribe();
    expect(ctrl.expectOne('/api/auth/login').request.headers.has('Authorization')).toBe(false);
  });

  it('un 401 vide la session et renvoie vers /login', () => {
    sessionStorage.setItem('support-ticketing.token', 'tok');
    const { auth, http, ctrl, router } = setup();
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    http.get('/api/tickets').subscribe({ error: () => undefined });
    ctrl
      .expectOne('/api/tickets')
      .flush({ status: 401 }, { status: 401, statusText: 'Unauthorized' });
    expect(sessionStorage.getItem('support-ticketing.token')).toBeNull();
    expect(auth.isAuthenticated()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('restore() recharge l’utilisateur, ou vide un token refusé', async () => {
    sessionStorage.setItem('support-ticketing.token', 'tok');
    const { auth, ctrl, router } = setup();
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const done = auth.restore();
    ctrl.expectOne('/api/me').flush(agent);
    await done;
    expect(auth.user()).toEqual(agent);

    auth.clear();
    sessionStorage.setItem('support-ticketing.token', 'bad');
    const failed = auth.restore();
    ctrl.expectOne('/api/me').flush({}, { status: 401, statusText: 'Unauthorized' });
    await failed;
    expect(auth.token).toBeNull();
  });
});

describe('Guards', () => {
  const run = (guard: typeof authGuard) =>
    TestBed.runInInjectionContext(() => guard({} as never, { url: '/tickets/3' } as never));

  it('authGuard redirige vers /login avec la page demandée', () => {
    const { router } = setup();
    expect(router.serializeUrl(run(authGuard) as never)).toBe('/login?redirect=%2Ftickets%2F3');
  });

  it('authGuard, guestGuard et staffGuard selon la session', () => {
    const { auth, router } = setup();
    expect(run(guestGuard)).toBe(true);
    auth['userState'].set({ ...agent, role: 'REQUESTER' });
    expect(run(authGuard)).toBe(true);
    expect(router.serializeUrl(run(guestGuard) as never)).toBe('/tickets');
    expect(router.serializeUrl(run(staffGuard) as never)).toBe('/tickets');
    auth['userState'].set(agent);
    expect(run(staffGuard)).toBe(true);
  });
});

describe('TicketService', () => {
  it('construit la requête de liste sans paramètres vides', () => {
    const { ctrl } = setup();
    TestBed.inject(TicketService)
      .list({ status: 'OPEN', q: '', page: 0, size: 10, assigneeId: undefined })
      .subscribe();
    const req = ctrl.expectOne((r) => r.url === '/api/tickets');
    expect(req.request.params.get('status')).toBe('OPEN');
    expect(req.request.params.get('page')).toBe('0');
    expect(req.request.params.has('q')).toBe(false);
    expect(req.request.params.has('assigneeId')).toBe(false);
  });

  it('appelle les bons endpoints', () => {
    const { ctrl } = setup();
    const s = TestBed.inject(TicketService);
    s.get(4).subscribe();
    ctrl.expectOne('/api/tickets/4');
    s.update(4, { title: 'x' }).subscribe();
    expect(ctrl.expectOne('/api/tickets/4').request.method).toBe('PATCH');
    s.assign(4, null).subscribe();
    const assign = ctrl.expectOne('/api/tickets/4/assignee');
    expect(assign.request.method).toBe('PUT');
    expect(assign.request.body).toEqual({ assigneeId: null });
    s.addComment(4, { body: 'hi' }).subscribe();
    expect(ctrl.expectOne('/api/tickets/4/comments').request.method).toBe('POST');
    s.users('AGENT').subscribe();
    expect(ctrl.expectOne((r) => r.url === '/api/users').request.params.get('role')).toBe('AGENT');
  });
});
