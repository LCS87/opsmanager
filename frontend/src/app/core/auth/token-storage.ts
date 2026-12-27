import { Injectable } from '@angular/core';

const STORAGE_KEY = 'opsmanager.auth';

interface PersistedAuth {
  refreshToken: string;
}

/**
 * Access token fica apenas em memória (mitigação de XSS); o refresh token é opaco e persistido em
 * localStorage conforme ADR-0004, sempre acompanhado de rotação e detecção de reuso no servidor.
 */
@Injectable({ providedIn: 'root' })
export class TokenStorage {
  private accessToken: string | null = null;

  getAccessToken(): string | null {
    return this.accessToken;
  }

  setAccessToken(token: string | null): void {
    this.accessToken = token;
  }

  getRefreshToken(): string | null {
    const value = this.readPersisted();
    return value?.refreshToken || null;
  }

  setRefreshToken(token: string | null): void {
    if (!token) {
      this.removePersisted();
      return;
    }
    const payload: PersistedAuth = { refreshToken: token };
    try {
      globalThis.localStorage?.setItem(STORAGE_KEY, JSON.stringify(payload));
    } catch {
      // Armazenamento indisponível (modo privado/quota): a sessão continua válida em memória.
    }
  }

  clear(): void {
    this.accessToken = null;
    this.removePersisted();
  }

  private readPersisted(): PersistedAuth | null {
    try {
      const raw = globalThis.localStorage?.getItem(STORAGE_KEY);
      if (!raw) {
        return null;
      }
      const parsed: unknown = JSON.parse(raw);
      if (
        typeof parsed === 'object' &&
        parsed !== null &&
        typeof (parsed as Record<string, unknown>)['refreshToken'] === 'string'
      ) {
        return parsed as PersistedAuth;
      }
      return null;
    } catch {
      return null;
    }
  }

  private removePersisted(): void {
    try {
      globalThis.localStorage?.removeItem(STORAGE_KEY);
    } catch {
      // Ignora falhas de armazenamento.
    }
  }
}
