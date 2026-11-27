import { HttpInterceptorFn, HttpRequest, HttpResponse } from '@angular/common/http';
import { Observable, delay, of, throwError } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import {
  AssignRequest,
  AuthResponse,
  Comment,
  CommentCreate,
  PRIORITIES,
  ProblemDetail,
  Role,
  ROLES,
  RegisterRequest,
  TICKET_STATUSES,
  Ticket,
  TicketCreate,
  TicketStatus,
  TicketUpdate,
  User,
  UserSummary,
} from '../core/models';

// Mock du contrat (D-17) : données en mémoire, réservé à la configuration `mock`.

interface MockUser extends User {
  password: string;
}

const ALLOWED_TRANSITIONS: Record<TicketStatus, TicketStatus[]> = {
  OPEN: ['IN_PROGRESS'],
  IN_PROGRESS: ['RESOLVED'],
  RESOLVED: ['IN_PROGRESS', 'CLOSED'],
  CLOSED: [],
};

class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly problem: ProblemDetail,
  ) {
    super(problem.title);
  }
}

function problem(status: number, title: string, detail: string, errors?: ProblemDetail['errors']) {
  return new ApiError(status, { type: 'about:blank', title, status, detail, errors });
}

const unauthorized = () => problem(401, 'Non authentifié', 'Token absent ou invalide');
const forbidden = () => problem(403, 'Interdit', 'Rôle insuffisant');
/** Minuscules sans accents, comme la recherche du backend (unaccent + lower). */
const fold = (s: string): string => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

const notFound = () => problem(404, 'Introuvable', 'Ressource absente ou non visible');
const conflict = (detail: string) => problem(409, 'Conflit', detail);
const badRequest = (errors: { field: string; message: string }[]) =>
  problem(400, 'Requête invalide', 'Validation échouée', errors);

export class MockBackend {
  private users: MockUser[] = [];
  private tickets: Ticket[] = [];
  private comments: Comment[] = [];
  private nextUserId = 1;
  private nextTicketId = 1;
  private nextCommentId = 1;

  constructor() {
    this.reset();
  }

  reset(): void {
    this.users = [];
    this.tickets = [];
    this.comments = [];
    this.nextUserId = 1;
    this.nextTicketId = 1;
    this.nextCommentId = 1;
    const admin = this.addUser('admin@example.com', 'Alice Admin', 'ADMIN');
    const agent = this.addUser('agent@example.com', 'Alain Agent', 'AGENT');
    const rita = this.addUser('rita@example.com', 'Rita Demandeuse', 'REQUESTER');
    const remi = this.addUser('remi@example.com', 'Rémi Demandeur', 'REQUESTER');
    const samples: [
      UserSummary,
      string,
      string,
      TicketStatus,
      'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT',
      UserSummary | null,
    ][] = [
      [
        rita,
        'Impossible de me connecter au VPN',
        'Le VPN refuse mon mot de passe depuis lundi.',
        'OPEN',
        'HIGH',
        null,
      ],
      [
        rita,
        'Imprimante du 2e étage en panne',
        'Bourrage papier permanent.',
        'IN_PROGRESS',
        'MEDIUM',
        agent,
      ],
      [
        rita,
        'Demande de licence',
        'Besoin d’une licence pour l’éditeur de PDF.',
        'RESOLVED',
        'LOW',
        agent,
      ],
      [
        remi,
        'Écran qui clignote',
        'Mon écran principal clignote par intermittence.',
        'OPEN',
        'URGENT',
        null,
      ],
      [
        remi,
        'Accès au dossier partagé',
        'Je n’ai pas accès au dossier Compta.',
        'IN_PROGRESS',
        'HIGH',
        admin,
      ],
      [
        remi,
        'Mot de passe expiré',
        'Mon mot de passe a expiré pendant mes congés.',
        'CLOSED',
        'LOW',
        agent,
      ],
      [rita, 'Souris sans fil défectueuse', 'Le curseur saute.', 'OPEN', 'LOW', null],
      [remi, 'Installation de Docker', 'Besoin de Docker sur mon poste.', 'OPEN', 'MEDIUM', null],
      [
        rita,
        'Messagerie lente',
        'Outlook met une minute à s’ouvrir.',
        'IN_PROGRESS',
        'MEDIUM',
        agent,
      ],
      [remi, 'Clavier à remplacer', 'Plusieurs touches sont cassées.', 'OPEN', 'LOW', null],
      [rita, 'Wi-Fi instable en salle B', 'Coupures toutes les 10 minutes.', 'OPEN', 'HIGH', null],
      [
        remi,
        'Compte invité pour un prestataire',
        'Un prestataire arrive lundi.',
        'RESOLVED',
        'MEDIUM',
        admin,
      ],
    ];
    samples.forEach(([requester, title, description, status, priority, assignee], index) => {
      const date = new Date(Date.UTC(2026, 10, 1 + index, 9, 0, 0)).toISOString();
      this.tickets.push({
        id: this.nextTicketId++,
        title,
        description,
        status,
        priority,
        requester: { id: requester.id, displayName: requester.displayName },
        assignee: assignee ? { id: assignee.id, displayName: assignee.displayName } : null,
        createdAt: date,
        updatedAt: date,
      });
    });
    this.addComment(2, agent, 'Je passe voir l’imprimante cet après-midi.');
    this.addComment(2, rita, 'Merci, je suis là jusqu’à 17 h.');
    this.addComment(5, admin, 'Les droits sont en cours de validation.');
  }

  private addUser(email: string, displayName: string, role: Role): MockUser {
    const user: MockUser = {
      id: this.nextUserId++,
      email,
      displayName,
      role,
      password: 'password123',
    };
    this.users.push(user);
    return user;
  }

  private addComment(ticketId: number, author: UserSummary, body: string): Comment {
    const comment: Comment = {
      id: this.nextCommentId++,
      ticketId,
      author: { id: author.id, displayName: author.displayName },
      body,
      createdAt: new Date().toISOString(),
    };
    this.comments.push(comment);
    return comment;
  }

  private publicUser(user: MockUser): User {
    return { id: user.id, email: user.email, displayName: user.displayName, role: user.role };
  }

  private currentUser(req: HttpRequest<unknown>): MockUser {
    const header = req.headers.get('Authorization') ?? '';
    const match = /^Bearer mock-token-(\d+)$/.exec(header);
    const user = match ? this.users.find((u) => u.id === Number(match[1])) : undefined;
    if (!user) throw unauthorized();
    return user;
  }

  private visibleTicket(user: MockUser, id: number): Ticket {
    const ticket = this.tickets.find((t) => t.id === id);
    if (!ticket || (user.role === 'REQUESTER' && ticket.requester.id !== user.id)) {
      throw notFound();
    }
    return ticket;
  }

  handle(req: HttpRequest<unknown>): { status: number; body: unknown } {
    const path = req.url.split('?')[0];
    const method = req.method;
    let m: RegExpExecArray | null;

    if (path === '/api/auth/register' && method === 'POST') return this.register(req.body);
    if (path === '/api/auth/login' && method === 'POST') return this.login(req.body);
    if (path === '/api/me' && method === 'GET') {
      return { status: 200, body: this.publicUser(this.currentUser(req)) };
    }
    if (path === '/api/tickets' && method === 'GET') return this.listTickets(req);
    if (path === '/api/tickets' && method === 'POST') return this.createTicket(req);
    if ((m = /^\/api\/tickets\/(\d+)$/.exec(path))) {
      const id = Number(m[1]);
      if (method === 'GET') {
        return { status: 200, body: this.visibleTicket(this.currentUser(req), id) };
      }
      if (method === 'PATCH') return this.updateTicket(req, id);
      if (method === 'DELETE') return this.deleteTicket(req, id);
    }
    if ((m = /^\/api\/tickets\/(\d+)\/assignee$/.exec(path)) && method === 'PUT') {
      return this.assign(req, Number(m[1]));
    }
    if ((m = /^\/api\/tickets\/(\d+)\/comments$/.exec(path))) {
      const id = Number(m[1]);
      if (method === 'GET') return this.listComments(req, id);
      if (method === 'POST') return this.addCommentTo(req, id);
    }
    if (path === '/api/users' && method === 'GET') return this.listUsers(req);
    if ((m = /^\/api\/users\/(\d+)\/role$/.exec(path)) && method === 'PUT') {
      return this.changeRole(req, Number(m[1]));
    }
    throw notFound();
  }

  private register(raw: unknown) {
    const body = (raw ?? {}) as Partial<RegisterRequest>;
    const errors: { field: string; message: string }[] = [];
    if (!body.email || !/^\S+@\S+\.\S+$/.test(body.email)) {
      errors.push({ field: 'email', message: 'Adresse e-mail invalide' });
    }
    if (!body.password || body.password.length < 8 || body.password.length > 72) {
      errors.push({ field: 'password', message: 'Entre 8 et 72 caractères' });
    }
    if (!body.displayName || body.displayName.length > 100) {
      errors.push({ field: 'displayName', message: 'Entre 1 et 100 caractères' });
    }
    if (errors.length) throw badRequest(errors);
    const email = body.email as string;
    if (this.users.some((u) => u.email.toLowerCase() === email.toLowerCase())) {
      throw conflict('Cette adresse e-mail est déjà utilisée');
    }
    const user = this.addUser(email, body.displayName as string, 'REQUESTER');
    user.password = body.password as string;
    return { status: 201, body: this.publicUser(user) };
  }

  private login(raw: unknown) {
    const body = (raw ?? {}) as { email?: string; password?: string };
    if (!body.email || !body.password) {
      throw badRequest([{ field: 'email', message: 'E-mail et mot de passe requis' }]);
    }
    const user = this.users.find(
      (u) => u.email.toLowerCase() === body.email?.toLowerCase() && u.password === body.password,
    );
    if (!user) throw problem(401, 'Non authentifié', 'Identifiants invalides');
    const response: AuthResponse = {
      accessToken: `mock-token-${user.id}`,
      tokenType: 'Bearer',
      expiresIn: 900,
      user: this.publicUser(user),
    };
    return { status: 200, body: response };
  }

  private listTickets(req: HttpRequest<unknown>) {
    const user = this.currentUser(req);
    const p = req.params;
    const status = p.get('status');
    const priority = p.get('priority');
    const assigneeId = p.get('assigneeId');
    const q = p.get('q') ? fold(p.get('q') as string) : undefined;
    const page = Number(p.get('page') ?? 0);
    const size = Number(p.get('size') ?? 20);
    const sort = p.get('sort') ?? 'createdAt,desc';
    const errors: { field: string; message: string }[] = [];
    if (status && !TICKET_STATUSES.includes(status as TicketStatus)) {
      errors.push({ field: 'status', message: 'Valeur inconnue' });
    }
    if (priority && !PRIORITIES.includes(priority as never)) {
      errors.push({ field: 'priority', message: 'Valeur inconnue' });
    }
    if (!Number.isInteger(page) || page < 0) errors.push({ field: 'page', message: 'Minimum 0' });
    if (!Number.isInteger(size) || size < 1 || size > 100) {
      errors.push({ field: 'size', message: 'Entre 1 et 100' });
    }
    if (q && q.length > 100) errors.push({ field: 'q', message: 'Maximum 100 caractères' });
    if (errors.length) throw badRequest(errors);

    let result = this.tickets.filter(
      (t) => user.role !== 'REQUESTER' || t.requester.id === user.id,
    );
    if (status) result = result.filter((t) => t.status === status);
    if (priority) result = result.filter((t) => t.priority === priority);
    if (assigneeId) result = result.filter((t) => t.assignee?.id === Number(assigneeId));
    if (q) result = result.filter((t) => fold(t.title).includes(q));

    const [field, direction] = sort.split(',');
    const factor = direction === 'asc' ? 1 : -1;
    const key = (t: Ticket): string | number => {
      switch (field) {
        case 'title':
          return t.title.toLowerCase();
        case 'priority':
          return PRIORITIES.indexOf(t.priority);
        case 'status':
          return TICKET_STATUSES.indexOf(t.status);
        case 'updatedAt':
          return t.updatedAt;
        default:
          return t.createdAt;
      }
    };
    result = [...result].sort((a, b) => {
      const ka = key(a);
      const kb = key(b);
      return (ka < kb ? -1 : ka > kb ? 1 : a.id - b.id) * factor;
    });
    const totalElements = result.length;
    return {
      status: 200,
      body: {
        content: result.slice(page * size, page * size + size),
        page,
        size,
        totalElements,
        totalPages: Math.ceil(totalElements / size),
      },
    };
  }

  private validateText(
    body: Partial<TicketCreate>,
    max: number,
    required: boolean,
    errors: { field: string; message: string }[],
  ) {
    for (const [field, limit] of [
      ['title', 200],
      ['description', max],
    ] as const) {
      const value = body[field];
      if (value === undefined) {
        if (required) errors.push({ field, message: 'Champ obligatoire' });
      } else if (typeof value !== 'string' || value.length < 1 || value.length > limit) {
        errors.push({ field, message: `Entre 1 et ${limit} caractères` });
      }
    }
  }

  private createTicket(req: HttpRequest<unknown>) {
    const user = this.currentUser(req);
    const body = (req.body ?? {}) as Partial<TicketCreate>;
    const errors: { field: string; message: string }[] = [];
    this.validateText(body, 5000, true, errors);
    if (body.priority !== undefined && !PRIORITIES.includes(body.priority)) {
      errors.push({ field: 'priority', message: 'Valeur inconnue' });
    }
    if (errors.length) throw badRequest(errors);
    const now = new Date().toISOString();
    const ticket: Ticket = {
      id: this.nextTicketId++,
      title: body.title as string,
      description: body.description as string,
      status: 'OPEN',
      priority: body.priority ?? 'MEDIUM',
      requester: { id: user.id, displayName: user.displayName },
      assignee: null,
      createdAt: now,
      updatedAt: now,
    };
    this.tickets.push(ticket);
    return { status: 201, body: ticket };
  }

  private updateTicket(req: HttpRequest<unknown>, id: number) {
    const user = this.currentUser(req);
    const ticket = this.visibleTicket(user, id);
    const body = (req.body ?? {}) as TicketUpdate;
    const errors: { field: string; message: string }[] = [];
    this.validateText(body, 5000, false, errors);
    if (body.status !== undefined && !TICKET_STATUSES.includes(body.status)) {
      errors.push({ field: 'status', message: 'Valeur inconnue' });
    }
    if (body.priority !== undefined && !PRIORITIES.includes(body.priority)) {
      errors.push({ field: 'priority', message: 'Valeur inconnue' });
    }
    if (errors.length) throw badRequest(errors);

    if (user.role === 'REQUESTER') {
      if (body.status !== undefined || body.priority !== undefined) throw forbidden();
      if (ticket.status !== 'OPEN') throw forbidden();
    }
    if (body.status !== undefined && body.status !== ticket.status) {
      const reopen = ticket.status === 'CLOSED' && body.status === 'OPEN';
      if (reopen) {
        if (user.role !== 'ADMIN') throw forbidden();
      } else if (!ALLOWED_TRANSITIONS[ticket.status].includes(body.status)) {
        throw conflict(`Transition ${ticket.status} → ${body.status} interdite`);
      }
      ticket.status = body.status;
    }
    if (body.title !== undefined) ticket.title = body.title;
    if (body.description !== undefined) ticket.description = body.description;
    if (body.priority !== undefined) ticket.priority = body.priority;
    ticket.updatedAt = new Date().toISOString();
    return { status: 200, body: ticket };
  }

  private deleteTicket(req: HttpRequest<unknown>, id: number) {
    const user = this.currentUser(req);
    const ticket = this.visibleTicket(user, id);
    if (user.role !== 'ADMIN') throw forbidden();
    this.tickets = this.tickets.filter((t) => t.id !== ticket.id);
    this.comments = this.comments.filter((c) => c.ticketId !== ticket.id);
    return { status: 204, body: null };
  }

  private assign(req: HttpRequest<unknown>, id: number) {
    const user = this.currentUser(req);
    const ticket = this.visibleTicket(user, id);
    if (user.role === 'REQUESTER') throw forbidden();
    const body = req.body as Partial<AssignRequest> | null;
    if (!body || body.assigneeId === undefined) {
      throw badRequest([
        { field: 'assigneeId', message: 'Champ obligatoire (null pour désassigner)' },
      ]);
    }
    if (body.assigneeId === null) {
      ticket.assignee = null;
      // Même règle que le backend (D-21) : un ticket en cours sans assigné redevient ouvert.
      if (ticket.status === 'IN_PROGRESS') ticket.status = 'OPEN';
    } else {
      const target = this.users.find((u) => u.id === body.assigneeId);
      if (!target) throw notFound();
      if (target.role === 'REQUESTER') {
        throw conflict('Seul un agent ou un administrateur peut être assigné');
      }
      ticket.assignee = { id: target.id, displayName: target.displayName };
      if (ticket.status === 'OPEN') ticket.status = 'IN_PROGRESS';
    }
    ticket.updatedAt = new Date().toISOString();
    return { status: 200, body: ticket };
  }

  private listComments(req: HttpRequest<unknown>, id: number) {
    const ticket = this.visibleTicket(this.currentUser(req), id);
    const list = this.comments.filter((c) => c.ticketId === ticket.id);
    return { status: 200, body: list };
  }

  private addCommentTo(req: HttpRequest<unknown>, id: number) {
    const user = this.currentUser(req);
    const ticket = this.visibleTicket(user, id);
    const body = (req.body ?? {}) as Partial<CommentCreate>;
    if (typeof body.body !== 'string' || body.body.length < 1 || body.body.length > 5000) {
      throw badRequest([{ field: 'body', message: 'Entre 1 et 5000 caractères' }]);
    }
    return { status: 201, body: this.addComment(ticket.id, user, body.body) };
  }

  private listUsers(req: HttpRequest<unknown>) {
    const user = this.currentUser(req);
    if (user.role === 'REQUESTER') throw forbidden();
    const role = req.params.get('role');
    if (role && !ROLES.includes(role as Role)) {
      throw badRequest([{ field: 'role', message: 'Valeur inconnue' }]);
    }
    const list = this.users.filter((u) => !role || u.role === role).map((u) => this.publicUser(u));
    return { status: 200, body: list };
  }

  private changeRole(req: HttpRequest<unknown>, userId: number) {
    const user = this.currentUser(req);
    if (user.role !== 'ADMIN') throw forbidden();
    const target = this.users.find((u) => u.id === userId);
    if (!target) throw notFound();
    const role = (req.body as { role?: Role } | null)?.role;
    if (!role || !ROLES.includes(role)) {
      throw badRequest([{ field: 'role', message: 'Valeur inconnue' }]);
    }
    target.role = role;
    return { status: 200, body: this.publicUser(target) };
  }
}

export function createMockInterceptor(backend = new MockBackend()): HttpInterceptorFn {
  return (req): Observable<HttpResponse<unknown>> => {
    if (!req.url.startsWith('/api/')) {
      return throwError(() => new Error(`Mock : URL non gérée ${req.url}`));
    }
    try {
      const { status, body } = backend.handle(req);
      return of(new HttpResponse({ status, body })).pipe(delay(150));
    } catch (e) {
      if (e instanceof ApiError) {
        return throwError(
          () =>
            new HttpErrorResponse({
              status: e.status,
              statusText: e.problem.title,
              url: req.url,
              error: e.problem,
              headers: undefined,
            }),
        );
      }
      throw e;
    }
  };
}
