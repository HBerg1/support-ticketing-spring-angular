import { HttpErrorResponse } from '@angular/common/http';
import { ProblemDetail } from './models';

/** Message lisible pour l'utilisateur à partir d'une erreur HTTP (ProblemDetail ou autre). */
export function problemMessage(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) return 'Une erreur inattendue est survenue.';
  if (error.status === 0) return 'Le serveur est injoignable.';
  const problem = error.error as ProblemDetail | null;
  const fields = problem?.errors?.map((e) => e.message).filter(Boolean);
  if (fields?.length) return fields.join(' ; ');
  return problem?.detail || problem?.title || `Erreur ${error.status}`;
}

/** Erreurs de validation par champ renvoyées par l'API (400). */
export function fieldErrors(error: unknown): Record<string, string> {
  if (!(error instanceof HttpErrorResponse)) return {};
  const problem = error.error as ProblemDetail | null;
  const result: Record<string, string> = {};
  for (const e of problem?.errors ?? []) {
    if (e.field && e.message) result[e.field] = e.message;
  }
  return result;
}
