## Contexto

<!-- Qual história/issue este PR atende? Ex.: Closes #12 (OS-03) -->

Closes #

## O que mudou

<!-- Resumo objetivo das alterações e decisões relevantes. -->

-

## Como testar

<!-- Passos para validar localmente, comandos executados ou evidências. -->

-

## Checklist

- [ ] Commits seguem Conventional Commits e a branch segue `feat/<ID>-<slug>`
- [ ] Testes adicionados/atualizados (TDD: teste falhando antes da implementação)
- [ ] Regras de dependência (ArchUnit) verdes e gate de cobertura atendido
- [ ] Autorização por papel **e** propriedade validada no caso de uso
- [ ] Isolamento por tenant garantido (queries, cache, chaves Redis) e testado quando aplicável
- [ ] Escritas relevantes publicam `AuditEvent` sem dados sensíveis
- [ ] Migração Flyway nova (se houver) testada em PostgreSQL real
- [ ] Contrato OpenAPI / `docs/04-api.md` atualizado (se a API mudou)
- [ ] Documentação/ADR atualizado (se houve decisão arquitetural)
- [ ] CI verde (backend + frontend)
- [ ] Sem segredos, tokens ou dados pessoais reais no diff

## Evidências (UI)

<!-- Screenshots ou GIFs antes/depois, quando houver mudança visual. -->
