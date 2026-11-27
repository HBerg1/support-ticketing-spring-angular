// Types écrits à la main d'après docs/openapi.yaml (contrat figé).
export type Role = 'ADMIN' | 'AGENT' | 'REQUESTER';
export type TicketStatus = 'OPEN' | 'IN_PROGRESS' | 'RESOLVED' | 'CLOSED';
export type Priority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';

export const ROLES: readonly Role[] = ['ADMIN', 'AGENT', 'REQUESTER'];
export const TICKET_STATUSES: readonly TicketStatus[] = [
  'OPEN',
  'IN_PROGRESS',
  'RESOLVED',
  'CLOSED',
];
export const PRIORITIES: readonly Priority[] = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];

export interface RegisterRequest {
  email: string;
  password: string;
  displayName: string;
}
export interface LoginRequest {
  email: string;
  password: string;
}
export interface User {
  id: number;
  email: string;
  displayName: string;
  role: Role;
}
export interface UserSummary {
  id: number;
  displayName: string;
}
export interface AuthResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
  user: User;
}

export interface Ticket {
  id: number;
  title: string;
  description: string;
  status: TicketStatus;
  priority: Priority;
  requester: UserSummary;
  assignee?: UserSummary | null;
  createdAt: string;
  updatedAt: string;
}
export interface TicketCreate {
  title: string;
  description: string;
  priority?: Priority;
}
export interface TicketUpdate {
  title?: string;
  description?: string;
  status?: TicketStatus;
  priority?: Priority;
}
export interface AssignRequest {
  assigneeId: number | null;
}
export interface TicketPage {
  content: Ticket[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
export interface TicketQuery {
  status?: TicketStatus;
  priority?: Priority;
  assigneeId?: number;
  q?: string;
  page?: number;
  size?: number;
  sort?: string;
}

export interface Comment {
  id: number;
  ticketId: number;
  author: UserSummary;
  body: string;
  createdAt: string;
}
export interface CommentCreate {
  body: string;
}

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  errors?: { field?: string; message?: string }[];
}
