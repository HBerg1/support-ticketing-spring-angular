import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, catchError, firstValueFrom, of, tap } from 'rxjs';
import { AuthResponse, LoginRequest, RegisterRequest, Role, User } from './models';

const TOKEN_KEY = 'support-ticketing.token';

/**
 * Session : le JWT est conservé dans sessionStorage (effacé à la fermeture de l'onglet).
 * Compromis : lisible par tout script de la page, donc exposé en cas de XSS.
 * Le rôle vient de GET /api/me, jamais décodé depuis le token.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly userState = signal<User | null>(null);
  readonly user = this.userState.asReadonly();
  readonly isAuthenticated = computed(() => this.userState() !== null);
  readonly role = computed<Role | null>(() => this.userState()?.role ?? null);
  readonly isStaff = computed(() => this.role() === 'AGENT' || this.role() === 'ADMIN');
  readonly isAdmin = computed(() => this.role() === 'ADMIN');

  get token(): string | null {
    return sessionStorage.getItem(TOKEN_KEY);
  }

  register(request: RegisterRequest): Observable<User> {
    return this.http.post<User>('/api/auth/register', request);
  }

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>('/api/auth/login', request).pipe(
      tap((response) => {
        sessionStorage.setItem(TOKEN_KEY, response.accessToken);
        this.userState.set(response.user);
      }),
    );
  }

  /** Au démarrage : si un token existe, recharge l'utilisateur via /api/me. */
  async restore(): Promise<void> {
    if (!this.token) return;
    const user = await firstValueFrom(
      this.http.get<User>('/api/me').pipe(catchError(() => of(null))),
    );
    if (user) this.userState.set(user);
    else this.clear();
  }

  clear(): void {
    sessionStorage.removeItem(TOKEN_KEY);
    this.userState.set(null);
  }

  logout(): void {
    this.clear();
    void this.router.navigate(['/login']);
  }
}
