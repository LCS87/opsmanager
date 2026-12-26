# Guia de contribuição

Este guia define como o trabalho é organizado no OpsManager, mesmo com um único desenvolvedor no momento. O objetivo é manter o histórico rastreável e o padrão de qualidade estável.

## Pré-requisitos

| Ferramenta | Versão mínima |
| --- | --- |
| JDK | 21 (Temurin) |
| Maven | 3.9 (usar o wrapper `./mvnw` no backend) |
| Node.js | 22.22+ |
| Docker | 24+ com Compose v2 |
| Git | 2.40+ |

O código-fonte e os identificadores são escritos em **inglês**. Documentação, mensagens de erro para o usuário final e UI são em **português (pt-BR)**.

## Fluxo de trabalho

1. A história sai de `Backlog` para `Ready` quando atende ao **Definition of Ready**.
2. Crie uma branch curta a partir de `main`: `feat/OS-03-maquina-de-estados`, `fix/AUTH-02-refresh-expirado`, `docs/...`, `chore/...`.
3. Escreva o teste que falha (TDD), implemente, refatore.
4. Abra um Pull Request preenchendo o template. O CI precisa estar verde.
5. Use **Squash and merge** para manter o histórico linear na `main`.
6. Atualize o quadro do GitHub Projects.

Commits seguem [Conventional Commits](https://www.conventionalcommits.org/pt-br/):

```
feat(serviceorders): adiciona transicao RESOLVE com avaliacao de SLA
fix(auth): revoga refresh token reutilizado
test(assets): cobre unicidade de codigo por organizacao
docs(adr): registra decisao de cache versionado
```

Tipos permitidos: `feat`, `fix`, `docs`, `test`, `refactor`, `perf`, `chore`, `ci`, `build`.

## Definition of Ready (DoR)

- História com objetivo e critérios de aceite verificáveis.
- Regras de negócio e permissões claras.
- Impacto em API, banco e UI mapeado.
- Estimada e sem dependências bloqueantes.

## Definition of Done (DoD)

- Código segue as regras de dependência entre camadas/módulos (ArchUnit verde).
- Testes de domínio e integração relevantes escritos; gate de cobertura atendido.
- Migração Flyway nova (quando houver) testada em PostgreSQL real via Testcontainers.
- Contrato da API refletido no OpenAPI e no documento [04-api](docs/04-api.md), se alterado.
- Auditoria contemplada para operações de escrita relevantes.
- Testes de isolamento entre tenants verdes quando o recurso é multi-tenant.
- CI verde (backend + frontend) e PR revisado.
- Documentação atualizada (README, docs ou ADR quando for decisão arquitetural).

## Estilo de código

- **Backend:** Java 21, sem Lombok (usar `record` e código explícito). Domínio sem dependência de frameworks. Formatação via `mvn spotless:apply` (a configurar na Fase 0). Nomes de classes e métodos em inglês.
- **Frontend:** Angular style guide, standalone components, signals para estado local, `ChangeDetectionStrategy.OnPush`, Prettier + ESLint (`npm run lint`).
- **SQL:** migrações imutáveis depois de aplicadas em `main`; toda nova alteração vira uma nova migração `V{n}__descricao.sql`.
- **Commits e PRs:** um assunto por PR, descrição com contexto, "como testar" e evidências (screenshots quando houver UI).

## Decisões arquiteturais

Toda decisão relevante e difícil de reverter vira um ADR em [`docs/adr/`](docs/adr/) usando o template [0000-template.md](docs/adr/0000-template.md).
