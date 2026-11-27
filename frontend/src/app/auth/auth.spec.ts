import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { Login, safeRedirect } from './login';
import { Register } from './register';

function setup() {
  TestBed.configureTestingModule({
    providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
  });
  const router = TestBed.inject(Router);
  const navigate = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  return { ctrl: TestBed.inject(HttpTestingController), navigate };
}

function type(root: HTMLElement, name: string, value: string) {
  const input = root.querySelector<HTMLInputElement>(`[formcontrolname="${name}"]`)!;
  input.value = value;
  input.dispatchEvent(new Event('input'));
}

const response = {
  accessToken: 't',
  tokenType: 'Bearer',
  expiresIn: 900,
  user: { id: 1, email: 'a@x.fr', displayName: 'A', role: 'REQUESTER' },
};

describe('Login', () => {
  beforeEach(() => sessionStorage.clear());

  it('n’envoie rien si le formulaire est invalide', async () => {
    const { ctrl } = setup();
    const fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    ctrl.expectNone('/api/auth/login');
    expect(el.textContent).toContain('adresse e-mail valide');
  });

  it('se connecte et redirige vers la liste', async () => {
    const { ctrl, navigate } = setup();
    const fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    type(el, 'email', 'a@x.fr');
    type(el, 'password', 'secret123');
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    ctrl.expectOne('/api/auth/login').flush(response);
    expect(navigate).toHaveBeenCalledWith('/tickets');
  });

  it('affiche l’erreur du serveur (401)', async () => {
    const { ctrl } = setup();
    const fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    type(el, 'email', 'a@x.fr');
    type(el, 'password', 'mauvais');
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    ctrl
      .expectOne('/api/auth/login')
      .flush({ detail: 'Identifiants invalides' }, { status: 401, statusText: 'Unauthorized' });
    await fixture.whenStable();
    expect(el.querySelector('[role="alert"]')?.textContent).toContain('Identifiants invalides');
  });

  it('refuse les redirections externes', () => {
    expect(safeRedirect('/tickets/3')).toBe('/tickets/3');
    expect(safeRedirect('//evil.example')).toBe('/tickets');
    expect(safeRedirect('https://evil.example')).toBe('/tickets');
    expect(safeRedirect(null)).toBe('/tickets');
  });
});

describe('Register', () => {
  beforeEach(() => sessionStorage.clear());

  it('valide le mot de passe puis inscrit et connecte', async () => {
    const { ctrl, navigate } = setup();
    const fixture = TestBed.createComponent(Register);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    type(el, 'displayName', 'Alice');
    type(el, 'email', 'a@x.fr');
    type(el, 'password', 'court');
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    ctrl.expectNone('/api/auth/register');

    type(el, 'password', 'assez-long-1');
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    ctrl
      .expectOne('/api/auth/register')
      .flush(response.user, { status: 201, statusText: 'Created' });
    ctrl.expectOne('/api/auth/login').flush(response);
    expect(navigate).toHaveBeenCalledWith('/tickets');
  });

  it('affiche le conflit 409 (e-mail déjà pris)', async () => {
    const { ctrl } = setup();
    const fixture = TestBed.createComponent(Register);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    type(el, 'displayName', 'Alice');
    type(el, 'email', 'a@x.fr');
    type(el, 'password', 'assez-long-1');
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    ctrl
      .expectOne('/api/auth/register')
      .flush(
        { detail: 'Cette adresse e-mail est déjà utilisée' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();
    expect(el.querySelector('[role="alert"]')?.textContent).toContain('déjà utilisée');
  });
});
