import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';

const ROLE_LABELS = { ADMIN: 'Administrateur', AGENT: 'Agent', REQUESTER: 'Demandeur' } as const;

@Component({
  imports: [RouterOutlet, RouterLink],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly title = signal('Ticket App');
  protected readonly auth = inject(AuthService);
  protected readonly roleLabels = ROLE_LABELS;
}
