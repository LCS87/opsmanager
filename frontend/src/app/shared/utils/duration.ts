/** Formata minutos como duração legível em pt-BR (ex.: 30 min, 4 h, 1 d 2 h, 1 d). */
export function formatDuration(totalMinutes: number | null | undefined): string {
  if (totalMinutes === null || totalMinutes === undefined || !Number.isFinite(totalMinutes)) {
    return '—';
  }
  const minutes = Math.max(0, Math.round(totalMinutes));
  if (minutes === 0) {
    return '0 min';
  }
  if (minutes < 60) {
    return `${minutes} min`;
  }
  const days = Math.floor(minutes / 1440);
  const hours = Math.floor((minutes % 1440) / 60);
  const rest = minutes % 60;
  if (days > 0) {
    const parts = [`${days} d`];
    if (hours > 0) {
      parts.push(`${hours} h`);
    }
    return parts.join(' ');
  }
  const parts = [`${hours} h`];
  if (rest > 0) {
    parts.push(`${rest} min`);
  }
  return parts.join(' ');
}
