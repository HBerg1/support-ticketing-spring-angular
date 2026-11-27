import { HttpInterceptorFn } from '@angular/common/http';
import { createMockInterceptor } from './mock-api';

// Remplace mock.providers.ts dans la configuration `mock` uniquement.
export const mockInterceptors: HttpInterceptorFn[] = [createMockInterceptor()];
