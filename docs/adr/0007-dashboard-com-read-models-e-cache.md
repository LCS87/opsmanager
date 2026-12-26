# ADR-0007 — Dashboards com read models SQL e cache versionado no Redis

- **Status:** aceito
- **Data:** 2026-12-26
- **Decisores:** Leandro Costa

## Contexto

Os dashboards agregam dados de ordens de serviço e ativos (contagens por status/prioridade, atrasos, TFR, MTTR, aderência ao SLA, tendências por período, carga por responsável, top ativos). Fazer isso com repositórios de domínio carregando entidades em memória seria lento e custoso. Além disso, o dashboard é a tela mais acessada por gestores e tende a repetir a mesma consulta em curtos intervalos.

## Decisão

- O módulo `dashboards` é **somente leitura** e usa **read models SQL** via `NamedParameterJdbcTemplate`, com consultas dedicadas documentadas em [03-modelo-de-dominio.md](../03-modelo-de-dominio.md#6-indicadores-e-consultas-sql), sempre filtradas por `:orgId` obtido do `TenantContext`.
- `sort` e `granularity` (`day`, `week`, `month`) passam por whitelist antes de qualquer interpolação; valores de filtro são sempre parâmetros.
- **Cache-aside no Redis** com chaves versionadas por organização:
  - chave: `dash:{orgId}:v{version}:{metrica}:{hashDosParametros}`;
  - TTL: 60 s para `overview`, 5 min para `trends`, `workload` e `assets`;
  - versão: `dash:{orgId}:version` incrementada (`INCR`) por qualquer mutação em ordens de serviço (criar, triar, atribuir, transicionar, comentar não invalida);
  - invalidação = incremento de versão, sem `KEYS`/`SCAN` e sem exclusão em massa.
- **Falha aberta:** erro de conexão/timeout no Redis é registrado em log e a consulta segue para o PostgreSQL.
- O campo `cacheHit` da resposta de overview indica se o resultado veio do cache (útil em testes e depuração).

## Consequências

### Positivas

- Consultas performáticas com agregação no banco, usando índices existentes.
- Invalidação correta e barata: a versão elimina respostas desatualizadas sem varredura de chaves.
- Resiliência: indisponibilidade do Redis degrada desempenho, não disponibilidade do dashboard.
- Fácil de testar: TTL, hit/miss, invalidação e fallback são verificáveis com Testcontainers.

### Negativas / trade-offs

- SQL específico de PostgreSQL acopla o módulo ao banco (aceito: não há plano de troca).
- Mutações em ordens incrementam a versão de toda a organização: dashboards de todos os usuários são recalculados na próxima leitura (adequado ao volume do MVP; agregações incrementais ou materialized views são evolução se necessário).
- O TTL curto pode gerar mais idas ao banco em horários de pico.
- Chaves antigas expiram pelo TTL, sem necessidade de limpeza ativa.

## Alternativas consideradas

| Alternativa | Por que não foi escolhida |
| --- | --- |
| Consultas JPA carregando entidades e agregando em memória | Lento e com uso de memória proporcional ao volume de ordens |
| Views materializadas com `REFRESH` agendado | Dados desatualizados por janela fixa e refresh concorrente; complexidade maior para o MVP |
| Sem cache (só SQL) | Simples, mas desperdiça o requisito de Redis e penaliza a tela mais acessada |
| Cache com invalidação por `SCAN`/`DEL` de padrão | Lento e arriscado em produção; desnecessário com versionamento |
| Tabela de agregados atualizada por evento | Complexidade de consistência e backfill desproporcional ao MVP |

## Referências

- [02-arquitetura.md](../02-arquitetura.md)
- [03-modelo-de-dominio.md](../03-modelo-de-dominio.md)
- [ADR-0005](0005-postgresql-flyway-e-redis.md)
