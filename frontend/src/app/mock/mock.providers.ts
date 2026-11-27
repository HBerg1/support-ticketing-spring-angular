import { HttpInterceptorFn } from '@angular/common/http';

// Configuration par défaut (développement contre le vrai backend, production) : aucun mock.
// La configuration `mock` remplace ce fichier par mock.providers.mock.ts (angular.json).
export const mockInterceptors: HttpInterceptorFn[] = [];
