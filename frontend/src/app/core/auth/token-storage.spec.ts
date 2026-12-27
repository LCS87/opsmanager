import { TokenStorage } from './token-storage';

const STORAGE_KEY = 'opsmanager.auth';

describe('TokenStorage', () => {
  let storage: TokenStorage;

  beforeEach(() => {
    localStorage.clear();
    storage = new TokenStorage();
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('mantém o access token apenas em memória', () => {
    storage.setAccessToken('access-1');

    expect(storage.getAccessToken()).toBe('access-1');
    expect(localStorage.getItem(STORAGE_KEY)).toBeNull();
  });

  it('persiste e lê o refresh token em localStorage', () => {
    storage.setRefreshToken('refresh-1');

    expect(storage.getRefreshToken()).toBe('refresh-1');
    expect(localStorage.getItem(STORAGE_KEY)).toBe(JSON.stringify({ refreshToken: 'refresh-1' }));
  });

  it('remove o refresh token ao definir nulo ou limpar a sessão', () => {
    storage.setAccessToken('access-1');
    storage.setRefreshToken('refresh-1');

    storage.setRefreshToken(null);
    expect(storage.getRefreshToken()).toBeNull();
    expect(storage.getAccessToken()).toBe('access-1');

    storage.setRefreshToken('refresh-2');
    storage.clear();
    expect(storage.getAccessToken()).toBeNull();
    expect(storage.getRefreshToken()).toBeNull();
    expect(localStorage.getItem(STORAGE_KEY)).toBeNull();
  });

  it('tolera JSON corrompido ou estrutura inesperada no armazenamento', () => {
    localStorage.setItem(STORAGE_KEY, '{invalido');
    expect(storage.getRefreshToken()).toBeNull();

    localStorage.setItem(STORAGE_KEY, JSON.stringify({ refreshToken: 123 }));
    expect(storage.getRefreshToken()).toBeNull();

    localStorage.setItem(STORAGE_KEY, JSON.stringify({ refreshToken: '' }));
    expect(storage.getRefreshToken()).toBeNull();
  });
});
