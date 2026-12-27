import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { signIn } from '../../../testing/auth-testing';
import { byTestId, clickTestId, queryByTestId, setInputValue, textOf } from '../../../testing/dom';
import { AuthService } from '../../core/auth/auth.service';
import { UserProfile } from '../../core/models/api.models';
import { NotificationService } from '../../core/notifications/notification.service';
import { Profile } from './profile';

const PROFILE: UserProfile = {
  id: '11111111-1111-1111-1111-111111111111',
  name: 'Ana Souza',
  email: 'ana@example.com',
  status: 'ACTIVE',
  lastLoginAt: '2026-12-26T10:00:00Z',
  createdAt: '2026-01-10T09:00:00Z',
  updatedAt: '2026-12-26T10:00:00Z',
};

function setup() {
  TestBed.configureTestingModule({
    imports: [Profile],
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  const http = TestBed.inject(HttpTestingController);
  const auth = TestBed.inject(AuthService);
  const router = TestBed.inject(Router);
  const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
  signIn(http, auth);
  const fixture = TestBed.createComponent(Profile);
  fixture.detectChanges();
  return {
    fixture,
    root: fixture.nativeElement as HTMLElement,
    http,
    auth,
    navigate,
    notifications: TestBed.inject(NotificationService),
  };
}

describe('Profile', () => {
  it('carrega o perfil e preenche os dados da conta', () => {
    const { fixture, root, http } = setup();

    const req = http.expectOne('/api/v1/users/me');
    expect(req.request.method).toBe('GET');
    req.flush(PROFILE);
    fixture.detectChanges();

    expect(byTestId<HTMLInputElement>(root, 'profile-name-input').value).toBe('Ana Souza');
    expect(root.textContent).toContain('ana@example.com');
    expect(root.textContent).toContain('Ativa');
    expect(root.textContent).not.toContain('Carregando perfil');
  });

  it('exibe erro de carregamento e permite tentar novamente', () => {
    const { fixture, root, http } = setup();

    http
      .expectOne('/api/v1/users/me')
      .flush(
        { detail: 'Não foi possível carregar o perfil.' },
        { status: 500, statusText: 'Error' },
      );
    fixture.detectChanges();

    expect(root.textContent).toContain('Não foi possível carregar o perfil.');
    const retry = Array.from(root.querySelectorAll('button')).find((button) =>
      button.textContent?.includes('Tentar novamente'),
    );
    retry?.click();
    http.expectOne('/api/v1/users/me').flush(PROFILE);
    fixture.detectChanges();

    expect(byTestId<HTMLInputElement>(root, 'profile-name-input').value).toBe('Ana Souza');
  });

  it('salva o nome, atualiza o AuthService e notifica', () => {
    const { fixture, root, http, auth, notifications } = setup();
    http.expectOne('/api/v1/users/me').flush(PROFILE);
    fixture.detectChanges();

    setInputValue(root, 'profile-name-input', '  Ana Maria  ');
    fixture.detectChanges();
    clickTestId(root, 'save-profile-button');

    const req = http.expectOne('/api/v1/users/me');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ name: 'Ana Maria' });
    req.flush({ ...PROFILE, name: 'Ana Maria' });
    fixture.detectChanges();

    expect(auth.user()?.name).toBe('Ana Maria');
    expect(notifications.notifications().map((n) => n.message)).toContain(
      'Perfil atualizado com sucesso.',
    );
  });

  it('desabilita o salvamento quando o nome fica vazio', () => {
    const { fixture, root, http } = setup();
    http.expectOne('/api/v1/users/me').flush(PROFILE);
    fixture.detectChanges();

    setInputValue(root, 'profile-name-input', '');
    fixture.detectChanges();

    expect(byTestId<HTMLButtonElement>(root, 'save-profile-button').disabled).toBe(true);
    http.expectNone('/api/v1/users/me');
  });

  it('valida política de senha e confirmação antes de trocar a senha', () => {
    const { fixture, root, http } = setup();
    http.expectOne('/api/v1/users/me').flush(PROFILE);
    fixture.detectChanges();

    setInputValue(root, 'current-password-input', 'Atual#1234');
    setInputValue(root, 'new-password-input', 'fraca');
    setInputValue(root, 'confirm-password-input', 'fraca');
    fixture.detectChanges();

    expect(byTestId<HTMLButtonElement>(root, 'change-password-button').disabled).toBe(true);
    expect(root.textContent).toContain('A nova senha não atende à política de segurança.');

    setInputValue(root, 'new-password-input', 'NovaSenha#1');
    setInputValue(root, 'confirm-password-input', 'Diferente#1');
    fixture.detectChanges();

    expect(byTestId<HTMLButtonElement>(root, 'change-password-button').disabled).toBe(true);
    expect(root.textContent).toContain('As senhas não coincidem.');
    http.expectNone('/api/v1/users/me/change-password');
  });

  it('troca a senha, limpa a sessão e volta ao login com aviso', () => {
    const { fixture, root, http, auth, navigate } = setup();
    http.expectOne('/api/v1/users/me').flush(PROFILE);
    fixture.detectChanges();

    setInputValue(root, 'current-password-input', 'Atual#1234');
    setInputValue(root, 'new-password-input', 'NovaSenha#1');
    setInputValue(root, 'confirm-password-input', 'NovaSenha#1');
    fixture.detectChanges();
    clickTestId(root, 'change-password-button');

    const req = http.expectOne('/api/v1/users/me/change-password');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      currentPassword: 'Atual#1234',
      newPassword: 'NovaSenha#1',
    });
    req.flush(null, { status: 204, statusText: 'No Content' });

    expect(auth.isAuthenticated()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { passwordChanged: 1 } });
  });

  it('exibe erro de negócio na troca de senha', () => {
    const { fixture, root, http } = setup();
    http.expectOne('/api/v1/users/me').flush(PROFILE);
    fixture.detectChanges();

    setInputValue(root, 'current-password-input', 'Errada#1234');
    setInputValue(root, 'new-password-input', 'NovaSenha#1');
    setInputValue(root, 'confirm-password-input', 'NovaSenha#1');
    fixture.detectChanges();
    clickTestId(root, 'change-password-button');

    http
      .expectOne('/api/v1/users/me/change-password')
      .flush(
        { detail: 'Senha atual incorreta.', code: 'BUSINESS_RULE_VIOLATION' },
        { status: 400, statusText: 'Bad Request' },
      );
    fixture.detectChanges();

    expect(textOf(root, 'password-error')).toContain('Senha atual incorreta.');
    expect(queryByTestId(root, 'change-password-button')).not.toBeNull();
  });
});
