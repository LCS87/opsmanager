# ADR-0006 — Monorepo com `backend/` e `frontend/`

- **Status:** aceito
- **Data:** 2026-12-26
- **Decisores:** Leandro Costa

## Contexto

O esboço inicial do projeto previa a árvore do backend na raiz do repositório (`src/main/java/com/opsmanager/...`, `pom.xml`, `Dockerfile`) e não detalhava onde o frontend Angular ficaria. O repositório precisa acomodar backend, frontend, documentação, Docker Compose e workflows de CI de forma clara para quem avalia o projeto.

## Decisão

Organizar o repositório como **monorepo** com diretórios de primeiro nível por aplicação:

```
opsmanager/
├── backend/          # API Spring Boot (pom.xml, src/main/java/com/opsmanager/..., Dockerfile)
├── frontend/         # SPA Angular (package.json, src/app/..., Dockerfile)
├── docs/             # Planejamento, arquitetura, ADRs
├── .github/          # Workflows e templates
├── docker-compose.yml
├── README.md
└── CONTRIBUTING.md
```

- O pacote Java continua sendo `com.opsmanager` com os módulos `auth`, `users`, `organizations`, `assets`, `serviceorders`, `dashboards`, `audit`, `shared`.
- O `Dockerfile` do backend vive em `backend/Dockerfile`; o Compose na raiz referencia os dois contextos.
- Workflows de CI usam `paths` para rodar apenas o que mudou (`backend/**`, `frontend/**`, `docs/**`).
- A documentação de planejamento permanece na raiz (`docs/`) por ser transversal às duas aplicações.

## Consequências

### Positivas

- Separação inequívoca de ferramentas (Maven vs npm), sem `node_modules` misturado ao código Java.
- Clonar um repositório e ter contrato, backend, frontend, infra e documentação na mesma versão.
- PRs de feature full-stack ficam coesos e rastreáveis a uma única história.
- CI com filtros de caminho evita builds desnecessários.

### Negativas / trade-offs

- Difere da árvore sugerida originalmente (que posicionava o backend na raiz); a mudança é intencional e documentada aqui.
- Um clone inclui histórico das duas aplicações (irrelevante para o porte do projeto).
- Exige disciplina para não acoplar configurações de frontend e backend.

## Alternativas consideradas

| Alternativa | Por que não foi escolhida |
| --- | --- |
| Backend na raiz + `frontend/` | Funciona, mas mistura `pom.xml`/`src` Java com a aplicação Angular e confunde ferramentas e Docker |
| Dois repositórios separados | Contrato e mudanças full-stack ficariam dessincronizados; pior rastreabilidade para portfólio |
| Monorepo com Nx/Turborepo | Ferramentas voltadas a múltiplos projetos JS; desnecessárias para um backend Maven e um frontend Angular |

## Referências

- [README](../../README.md)
- [02-arquitetura.md](../02-arquitetura.md)
- [07-devops-ci-cd.md](../07-devops-ci-cd.md)
