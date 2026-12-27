/** Sanitiza o parâmetro returnUrl para evitar open redirect e loops de autenticação. */
export function safeReturnUrl(url: string | null | undefined): string {
  const fallback = '/app';
  if (!url || !url.startsWith('/') || url.startsWith('//') || url.includes('\\')) {
    return fallback;
  }
  if (url === '/' || url.startsWith('/login') || url.startsWith('/register')) {
    return fallback;
  }
  return url;
}
