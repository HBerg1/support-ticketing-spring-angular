import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { PRIORITY_LABELS } from '../core/labels';
import { PRIORITIES, Priority, Ticket } from '../core/models';
import { fieldErrors, problemMessage } from '../core/problem';
import { TicketService } from '../core/ticket.service';

@Component({
  selector: 'app-ticket-form',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './ticket-form.html',
})
export class TicketForm {
  /** Paramètre de route `:id` : absent = création, présent = édition. */
  readonly id = input<string>();

  private readonly service = inject(TicketService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly auth = inject(AuthService);

  protected readonly priorities = PRIORITIES;
  protected readonly priorityLabels = PRIORITY_LABELS;

  protected readonly form = this.fb.group({
    title: ['', [Validators.required, Validators.maxLength(200)]],
    description: ['', [Validators.required, Validators.maxLength(5000)]],
    priority: 'MEDIUM' as Priority,
  });

  protected readonly existing = signal<Ticket | null>(null);
  protected readonly loadError = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  protected readonly isEdit = computed(() => this.id() !== undefined);
  /** Un demandeur ne peut modifier que son ticket, et seulement tant qu'il est OPEN. */
  protected readonly locked = computed(() => {
    const t = this.existing();
    return !!t && !this.auth.isStaff() && t.status !== 'OPEN';
  });
  /** Priorité modifiable : à la création pour tous, en édition pour le personnel seulement. */
  protected readonly canSetPriority = computed(() => !this.isEdit() || this.auth.isStaff());

  constructor() {
    effect(() => {
      const id = this.id();
      if (id === undefined) return;
      this.service.get(Number(id)).subscribe({
        next: (ticket) => {
          this.existing.set(ticket);
          this.form.patchValue(ticket);
        },
        error: (e: unknown) => this.loadError.set(problemMessage(e)),
      });
    });
  }

  protected submit(): void {
    if (this.form.invalid || this.locked()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    const { title, description, priority } = this.form.getRawValue();
    const existing = this.existing();
    const request =
      this.isEdit() && existing
        ? this.service.update(existing.id, {
            title,
            description,
            ...(this.auth.isStaff() ? { priority } : {}),
          })
        : this.service.create({ title, description, priority });
    request.subscribe({
      next: (ticket) => void this.router.navigate(['/tickets', ticket.id]),
      error: (e: unknown) => {
        for (const [field, message] of Object.entries(fieldErrors(e))) {
          this.form.get(field)?.setErrors({ server: message });
        }
        this.error.set(problemMessage(e));
        this.saving.set(false);
      },
    });
  }
}
