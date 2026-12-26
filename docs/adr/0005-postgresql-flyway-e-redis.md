# ADR-0005 — PostgreSQL 17 + Flyway e Redis 7.4

- **Status:** aceito
- **Data:** 2026-12-26
- **Decisores:** Leandro Costa

## Contexto

Precisamos de um banco relacional robusto para modelagem multi-tenant, constraints, índices parciais e consultas analíticas (agregações, `FILTER`, `date_trunc`), com migrações versionadas e testáveis. Também precisamos de armazenamento em memória com TTL para refresh tokens, rate limit e cache de dashboards.

## Decisão

- **PostgreSQL 17** (imagem `postgres:17-alpine` no Docker Compose; Testcontainers nos testes de integração). Recursos usados: `jsonb` (auditoria), índices parciais, `FILTER`, `ON CONFLICT ... RETURNING`, `timestamptz`.
- **Flyway** (`flyway-core` + `flyway-database-postgresql`, versão gerenciada pelo BOM do Spring Boot) com migrações em `backend/src/main/resources/db/migration`, nomenclatura `V{n}__{descricao}.sql`. `spring.jpa.hibernate.ddl-auto=validate` em todos os ambientes; migrações aplicadas são imutáveis.
- **Redis 7.4** (imagem `redis:7.4-alpine`), com `appendonly yes` no Compose local. Usos: refresh tokens, rate limit de login, cache de dashboards e lookups. Cache é sempre opcional (fallback para o banco); refresh/rate limit são dependências da autenticação.
- Testcontainers usa as mesmas imagens do Compose, garantindo paridade entre teste e runtime. **H2 não é usado** em nenhum teste.

## Consequências

### Positivas

- SQL poderoso para indicadores sem banco analítico dedicado no MVP.
- Flyway dá histórico versionado do schema e testes reais de migração via Testcontainers.
- Redis resolve TTL, contadores atômicos e cache com baixa latência.
- Imagens alpine mantêm o ambiente leve.

### Negativas / trade-offs

- Testcontainers exige Docker disponível no CI e na máquina local; build um pouco mais lento (mitigado com containers reutilizados e cache).
- Redis é mais um componente operacional; indisponibilidade afeta autenticação.
- PostgreSQL 17 é uma versão estável, mas não a mais recente; upgrade é simples com Flyway e Testcontainers.

## Alternativas consideradas

| Alternativa | Por que não foi escolhida |
| --- | --- |
| MySQL/MariaDB | Recursos analíticos e `jsonb` menos expressivos que PostgreSQL |
| H2 em testes | Dialeto diferente, esconde problemas reais de SQL/constraints |
| Liquibase | Flyway é mais simples em SQL puro e suficiente para o projeto |
| Caffeine (cache local) | Não compartilha cache entre instâncias e não atende refresh tokens/rate limit |
| Elasticsearch/ClickHouse para indicadores | Complexidade desproporcional ao volume do MVP |

## Referências

- [03-modelo-de-dominio.md](../03-modelo-de-dominio.md)
- [06-qualidade-e-testes.md](../06-qualidade-e-testes.md)
- [07-devops-ci-cd.md](../07-devops-ci-cd.md)
