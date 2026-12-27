/** Fusos horários comuns no Brasil e UTC para o formulário de organização. */
export const COMMON_TIMEZONES: readonly { value: string; label: string }[] = [
  { value: 'America/Sao_Paulo', label: '(GMT-3) Brasília, São Paulo, Rio de Janeiro' },
  { value: 'America/Bahia', label: '(GMT-3) Salvador' },
  { value: 'America/Fortaleza', label: '(GMT-3) Fortaleza, Recife' },
  { value: 'America/Belem', label: '(GMT-3) Belém' },
  { value: 'America/Manaus', label: '(GMT-4) Manaus, Cuiabá' },
  { value: 'America/Porto_Velho', label: '(GMT-4) Porto Velho' },
  { value: 'America/Rio_Branco', label: '(GMT-5) Rio Branco' },
  { value: 'America/Noronha', label: '(GMT-2) Fernando de Noronha' },
  { value: 'UTC', label: '(GMT+0) UTC' },
];
