import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { PRIORITY_LABELS, STATUS_LABELS } from '../core/labels';
import {
  PRIORITIES,
  Priority,
  TICKET_STATUSES,
  TicketPage,
  TicketQuery,
  TicketStatus,
  User,
} from '../core/models';
import { problemMessage } from '../core/problem';
import { TicketService } from '../core/ticket.service';

@Component({
  selector: 'app-ticket-list',
  imports: [ReactiveFormsModule, RouterLink, DatePipe],
  templateUrl: './ticket-list.html',
})
export class TicketList implements OnInit {
  private readonly tickets = inject(TicketService);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly auth = inject(AuthService);

  protected readonly statuses = TICKET_STATUSES;
  protected readonly priorities = PRIORITIES;
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly priorityLabels = PRIORITY_LABELS;
  protected readonly pageSizes = [5, 10, 20];

  protected readonly filters = this.fb.group({
    q: '',
    status: '' as TicketStatus | '',
    priority: '' as Priority | '',
    assigneeId: '',
    sort: 'createdAt,desc',
    size: 10,
  });

  protected readonly page = signal<TicketPage | null>(null);
  protected readonly pageIndex = signal(0);
  protected readonly assignees = signal<User[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly hasPrevious = computed(() => this.pageIndex() > 0);
  protected readonly hasNext = computed(() => {
    const page = this.page();
    return page !== null && this.pageIndex() + 1 < page.totalPages;
  });

  ngOnInit(): void {
    if (this.auth.isStaff()) {
      // Agents et admins peuvent être assignés ; /api/users est réservé au personnel.
      this.tickets.users().subscribe({
        next: (users) => this.assignees.set(users.filter((u) => u.role !== 'REQUESTER')),
        error: () => this.assignees.set([]),
      });
    }
    this.load();
  }

  protected search(): void {
    this.pageIndex.set(0);
    this.load();
  }

  protected reset(): void {
    this.filters.reset();
    this.search();
  }

  protected goTo(index: number): void {
    this.pageIndex.set(index);
    this.load();
  }

  private buildQuery(): TicketQuery {
    const v = this.filters.getRawValue();
    return {
      q: v.q.trim() || undefined,
      status: v.status || undefined,
      priority: v.priority || undefined,
      assigneeId: v.assigneeId ? Number(v.assigneeId) : undefined,
      sort: v.sort,
      size: v.size,
      page: this.pageIndex(),
    };
  }

  private load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.tickets.list(this.buildQuery()).subscribe({
      next: (page) => {
        this.page.set(page);
        this.loading.set(false);
      },
      error: (e: unknown) => {
        this.error.set(problemMessage(e));
        this.loading.set(false);
      },
    });
  }
}
