import { formatDate, formatDateTime } from './date';
import { formatDuration } from './duration';

describe('formatDuration', () => {
  it('formata minutos, horas e dias', () => {
    expect(formatDuration(0)).toBe('0 min');
    expect(formatDuration(30)).toBe('30 min');
    expect(formatDuration(59)).toBe('59 min');
    expect(formatDuration(60)).toBe('1 h');
    expect(formatDuration(240)).toBe('4 h');
    expect(formatDuration(90)).toBe('1 h 30 min');
    expect(formatDuration(1440)).toBe('1 d');
    expect(formatDuration(2880)).toBe('2 d');
    expect(formatDuration(1560)).toBe('1 d 2 h');
  });

  it('trata valores ausentes e negativos', () => {
    expect(formatDuration(null)).toBe('—');
    expect(formatDuration(undefined)).toBe('—');
    expect(formatDuration(Number.NaN)).toBe('—');
    expect(formatDuration(-10)).toBe('0 min');
    expect(formatDuration(59.6)).toBe('1 h');
  });
});

describe('formatDate e formatDateTime', () => {
  it('retorna travessão para valores ausentes ou inválidos', () => {
    expect(formatDate(null)).toBe('—');
    expect(formatDate('')).toBe('—');
    expect(formatDate('nao-e-data')).toBe('—');
    expect(formatDateTime(null)).toBe('—');
    expect(formatDateTime('invalido')).toBe('—');
  });

  it('formata datas ISO válidas no padrão brasileiro', () => {
    expect(formatDate('2026-12-26T14:30:00Z')).toMatch(/^\d{2}\/\d{2}\/\d{4}$/);
    expect(formatDateTime('2026-12-26T14:30:00Z')).toMatch(/^\d{2}\/\d{2}\/\d{4},? \d{2}:\d{2}$/);
  });
});
