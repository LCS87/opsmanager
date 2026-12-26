# ADR-0003 — Multi-tenancy com schema compartilhado e `organization_id`

- **Status:** aceito
- **Data:** 2026-12-26
- **Decisores:** Leandro Costa

## Contexto

O OpsManager é um SaaS onde cada empresa cliente (organização) deve ter seus dados completamente isolados. O multi-tenancy precisa ser:

- barato de operar (dezenas/centenas de organizações pequenas e médias);
- simples de migrar (Flyway aplica uma vez por versão, não por tenant);
- seguro por construção, com testes que comprovem o isolamento.

## Decisão

- **Um banco, um schema, tabelas compartilhadas** com coluna `organization_id NOT NULL` em toda tabela de negócio.
- O tenant da requisição vem **exclusivamente do claim `org` do access token**. Não há header ou parâmetro que possa sobrescrevê-lo.
- `TenantContext` (ThreadLocal) é populado no filtro de segurança e limpo ao final da requisição.
- As entidades JPA usam `@TenantId` (Hibernate 6) com `CurrentTenantIdentifierResolver` ligado ao `TenantContext`: o Hibernate filtra `SELECT`/`UPDATE`/`DELETE` e preenche `INSERT` automaticamente.
- Consultas analíticas com `JdbcTemplate` recebem `:orgId` sempre do `TenantContext`.
- Recursos de outro tenant respondem `404`.
- **Row Level Security (RLS)** no PostgreSQL fica planejada como defesa em profundidade para evolução pós-MVP.

## Consequências

### Positivas

- Uma única migração Flyway e um único pool de conexões para todos os tenants.
- Isolamento automático para operações via Hibernate, reduzindo o risco de esquecimento em queries.
- Onboarding de nova organização é apenas um `INSERT` (barato e rápido).
- Testes de isolamento com duas organizações validam o comportamento de ponta a ponta.

### Negativas / trade-offs

- Dados de tenants compartilham as mesmas tabelas: um bug de query sem filtro pode vazar dados (mitigado por `@TenantId`, revisão e testes obrigatórios).
- Backup/restauração por tenant é mais complexo (exportação lógica por `organization_id`).
- Noisy neighbor: uma organização com volume muito alto compete pelos mesmos recursos (mitigável com limites/índices; extração futura se necessário).
- `@TenantId` não cobre SQL nativo; consultas `JdbcTemplate` dependem de disciplina e teste.

## Alternativas consideradas

| Alternativa | Por que não foi escolhida |
| --- | --- |
| Schema por tenant | Migrações multiplicadas por tenant, centenas de schemas para gerenciar, complexidade operacional alta para o porte |
| Banco por tenant | Custo e operação proibitivos no estágio atual; backup e upgrades complexos |
| RLS como única estratégia | Excelente defesa em profundidade, mas exige gerenciar `SET LOCAL app.tenant_id` por conexão e complica o desenvolvimento; será adicionada sobre a estratégia atual |

## Referências

- [03-modelo-de-dominio.md](../03-modelo-de-dominio.md)
- [05-seguranca-e-multi-tenancy.md](../05-seguranca-e-multi-tenancy.md)
