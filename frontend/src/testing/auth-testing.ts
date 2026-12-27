import { HttpTestingController } from '@angular/common/http/testing';
import { AuthService } from '../app/core/auth/auth.service';
import {
  AuthResponse,
  OrganizationSummary,
  Role,
  UserSummary,
} from '../app/core/models/api.models';

export const TEST_USER: UserSummary = {
  id: '11111111-1111-1111-1111-111111111111',
  name: 'Ana Souza',
  email: 'ana@example.com',
};

export const TEST_ORG: OrganizationSummary = {
  id: '22222222-2222-2222-2222-222222222222',
  name: 'Ação & Cia.',
  slug: 'acao-cia',
  role: 'ORG_ADMIN',
};

export const AUTH_RESPONSE: AuthResponse = {
  accessToken: 'access-token-1',
  refreshToken: 'refresh-token-1',
  expiresIn: 900,
  user: TEST_USER,
  activeOrganization: TEST_ORG,
  organizations: [TEST_ORG],
};

export interface SignInOptions {
  user?: UserSummary;
  role?: Role;
  activeOrganization?: OrganizationSummary;
  organizations?: OrganizationSummary[];
}

/** Autentica o AuthService real via POST /auth/login respondido pelo HttpTestingController. */
export function signIn(
  http: HttpTestingController,
  auth: AuthService,
  options: SignInOptions = {},
): AuthResponse {
  const role = options.role ?? 'ORG_ADMIN';
  const activeOrganization = options.activeOrganization ?? { ...TEST_ORG, role };
  const response: AuthResponse = {
    accessToken: 'access-token-1',
    refreshToken: 'refresh-token-1',
    expiresIn: 900,
    user: options.user ?? TEST_USER,
    activeOrganization,
    organizations: options.organizations ?? [activeOrganization],
  };
  auth.login(TEST_USER.email, 'Password#1').subscribe();
  http.expectOne('/api/v1/auth/login').flush(response);
  return response;
}

export function pageOf<T>(content: T[], page = 0, size = 20, totalElements = content.length) {
  return {
    content,
    page,
    size,
    totalElements,
    totalPages: Math.ceil(totalElements / size),
  };
}
