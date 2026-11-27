import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AssignRequest,
  Comment,
  CommentCreate,
  Role,
  Ticket,
  TicketCreate,
  TicketPage,
  TicketQuery,
  TicketUpdate,
  User,
} from './models';

@Injectable({ providedIn: 'root' })
export class TicketService {
  private readonly http = inject(HttpClient);

  list(query: TicketQuery = {}): Observable<TicketPage> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(query)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return this.http.get<TicketPage>('/api/tickets', { params });
  }

  get(id: number): Observable<Ticket> {
    return this.http.get<Ticket>(`/api/tickets/${id}`);
  }

  create(body: TicketCreate): Observable<Ticket> {
    return this.http.post<Ticket>('/api/tickets', body);
  }

  update(id: number, body: TicketUpdate): Observable<Ticket> {
    return this.http.patch<Ticket>(`/api/tickets/${id}`, body);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`/api/tickets/${id}`);
  }

  assign(id: number, assigneeId: number | null): Observable<Ticket> {
    const body: AssignRequest = { assigneeId };
    return this.http.put<Ticket>(`/api/tickets/${id}/assignee`, body);
  }

  comments(id: number): Observable<Comment[]> {
    return this.http.get<Comment[]>(`/api/tickets/${id}/comments`);
  }

  addComment(id: number, body: CommentCreate): Observable<Comment> {
    return this.http.post<Comment>(`/api/tickets/${id}/comments`, body);
  }

  users(role?: Role): Observable<User[]> {
    const params = role ? new HttpParams().set('role', role) : new HttpParams();
    return this.http.get<User[]>('/api/users', { params });
  }
}
