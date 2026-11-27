import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { PRIORITY_LABELS, STATUS_LABELS } from '../core/labels';
import { Comment, PRIORITIES, Priority, Ticket, TicketStatus, User } from '../core/models';
import { problemMessage } from '../core/problem';
import { TicketService } from '../core/ticket.service';
import { nextStatuses } from '../core/transitions';

@Component({
  selector: 'app-ticket-detail',
  imports: [ReactiveFormsModule, RouterLink, DatePipe],
  templateUrl: './ticket-detail.html',
})
export class TicketDetail {
  /** Paramètre de route `:id` (liaison d'entrée du routeur). */
  readonly id = input.required<string>();

  private readonly service = inject(TicketService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly auth = inject(AuthService);

  protected readonly statusLabels = STATUS_LABELS;
  protected readonly priorityLabels = PRIORITY_LABELS;
  protected readonly priorities = PRIORITIES;

  protected readonly ticket = signal<Ticket | null>(null);
  protected readonly comments = signal<Comment[]>([]);
  protected readonly assignees = signal<User[]>([]);
  protected readonly loadError = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);
  protected readonly commentError = signal<string | null>(null);
  protected readonly confirmingDelete = signal(false);

  protected readonly commentForm = this.fb.group({
    body: ['', [Validators.required, Validators.maxLength(5000)]],
  });

  protected readonly nextStatuses = computed(() => {
    const t = this.ticket();
    return t && this.auth.isStaff() ? nextStatuses(t.status, this.auth.role()) : [];
  });
  protected readonly canEdit = computed(() => {
    const t = this.ticket();
    if (!t) return false;
    if (this.auth.isStaff()) return true;
    return t.status === 'OPEN' && t.requester.id === this.auth.user()?.id;
  });

  constructor() {
    effect(() => this.load(Number(this.id())));
  }

  private load(id: number): void {
    this.loadError.set(null);
    this.ticket.set(null);
    this.comments.set([]);
    this.service.get(id).subscribe({
      next: (ticket) => {
        this.ticket.set(ticket);
        this.service.comments(id).subscribe({
          next: (list) => this.comments.set(list),
          error: (e: unknown) => this.commentError.set(problemMessage(e)),
        });
      },
      error: (e: unknown) => this.loadError.set(problemMessage(e)),
    });
    if (this.auth.isStaff()) {
      this.service.users().subscribe({
        next: (users) => this.assignees.set(users.filter((u) => u.role !== 'REQUESTER')),
        error: () => this.assignees.set([]),
      });
    }
  }

  private apply(request: Observable<Ticket>): void {
    this.actionError.set(null);
    request.subscribe({
      next: (ticket) => this.ticket.set(ticket),
      error: (e: unknown) => this.actionError.set(problemMessage(e)),
    });
  }

  protected changeStatus(status: TicketStatus): void {
    const t = this.ticket();
    if (t) this.apply(this.service.update(t.id, { status }));
  }

  protected changePriority(event: Event): void {
    const t = this.ticket();
    const priority = (event.target as HTMLSelectElement).value as Priority;
    if (t) this.apply(this.service.update(t.id, { priority }));
  }

  protected assignTo(event: Event): void {
    const t = this.ticket();
    const value = (event.target as HTMLSelectElement).value;
    if (t) this.apply(this.service.assign(t.id, value ? Number(value) : null));
  }

  protected assignToMe(): void {
    const t = this.ticket();
    const me = this.auth.user();
    if (t && me) this.apply(this.service.assign(t.id, me.id));
  }

  protected askDelete(): void {
    this.confirmingDelete.set(true);
  }

  protected cancelDelete(): void {
    this.confirmingDelete.set(false);
  }

  protected confirmDelete(): void {
    const t = this.ticket();
    if (!t) return;
    this.actionError.set(null);
    this.service.delete(t.id).subscribe({
      next: () => void this.router.navigateByUrl('/tickets'),
      error: (e: unknown) => {
        this.confirmingDelete.set(false);
        this.actionError.set(problemMessage(e));
      },
    });
  }

  protected addComment(): void {
    const t = this.ticket();
    if (!t) return;
    if (this.commentForm.invalid) {
      this.commentForm.markAllAsTouched();
      return;
    }
    this.commentError.set(null);
    this.service.addComment(t.id, this.commentForm.getRawValue()).subscribe({
      next: (comment) => {
        this.comments.update((list) => [...list, comment]);
        this.commentForm.reset();
      },
      error: (e: unknown) => this.commentError.set(problemMessage(e)),
    });
  }
}
