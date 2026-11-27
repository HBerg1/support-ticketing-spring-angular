import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { AuthService } from './core/auth.service';
import { authInterceptor } from './core/auth.interceptor';
import { mockInterceptors } from './mock/mock.providers';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding()),
    // Le mock, s'il existe, doit être le dernier intercepteur (au plus près du « réseau »).
    provideHttpClient(withInterceptors([authInterceptor, ...mockInterceptors])),
    provideAppInitializer(() => inject(AuthService).restore()),
  ],
};
