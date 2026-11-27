import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { fieldErrors, problemMessage } from '../core/problem';

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './register.html',
})
export class Register {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly form = this.fb.group({
    displayName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
  });
  protected readonly error = signal<string | null>(null);
  protected readonly loading = signal(false);

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading.set(true);
    this.error.set(null);
    const value = this.form.getRawValue();
    this.auth.register(value).subscribe({
      // Inscription réussie : connexion directe avec les mêmes identifiants.
      next: () =>
        this.auth.login({ email: value.email, password: value.password }).subscribe({
          next: () => void this.router.navigateByUrl('/tickets'),
          error: () => void this.router.navigateByUrl('/login'),
        }),
      error: (e: unknown) => {
        for (const [field, message] of Object.entries(fieldErrors(e))) {
          this.form.get(field)?.setErrors({ server: message });
        }
        this.error.set(problemMessage(e));
        this.loading.set(false);
      },
    });
  }
}
