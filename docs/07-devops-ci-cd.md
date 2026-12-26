# 07 — DevOps e CI/CD

## 1. Ambiente local

### 1.1 Infraestrutura (Docker Compose)

`docker-compose.yml` na raiz sobe a infraestrutura de desenvolvimento:

| Serviço | Imagem | Porta | Observações |
| --- | --- | --- | --- |
| `postgres` | `postgres:17-alpine` | 5432 | Volume nomeado `pgdata`, healthcheck `pg_isready`, usuário/banco via `.env` |
| `redis` | `redis:7.4-alpine` | 6379 | `appendonly yes`, volume `redisdata`, healthcheck `redis-cli ping` |

Perfil opcional `full` (Fase 0, história FND-08) sobe também `backend` e `frontend` em containers, reproduzindo produção.

### 1.2 Fluxo diário

```bash
cp .env.example .env                 # ajustar segredos locais
docker compose up -d postgres redis  # infraestrutura

cd backend  && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
cd frontend && npm install && npm start   # http://localhost:4200 (proxy /api → 8080)
```

No Windows, usar `mvnw.cmd` ou Git Bash.

### 1.3 Perfis de configuração (12-factor)

| Perfil | Uso | Particularidades |
| --- | --- | --- |
| `local` | Desenvolvimento | Swagger UI habilitado, logs legíveis, CORS para `http://localhost:4200`, dados seed opcionais (`app.seed.enabled`) |
| `test` | Testes automáticos | Configurado via Testcontainers; sem seed; logging reduzido |
| `docker` | Stack completa local | Configuração vinda 100% de variáveis de ambiente |
| `prod` | Ambiente de demonstração/deploy | Swagger UI desabilitado, Actuator restrito, logs JSON, HSTS, CORS restrito à origem do frontend |

Configuração em `application.yml` + `application-{profile}.yml`; segredos **nunca** versionados (apenas placeholders e defaults seguros para desenvolvimento).

## 2. Imagens Docker

### 2.1 Backend (`backend/Dockerfile`)

- Multi-stage: estágio `build` com `maven:3.9-eclipse-temurin-21` (cache de dependências com `dependency:go-offline` e `-Dmaven.test.skip=true package`) → extração em camadas → estágio final `eclipse-temurin:21-jre-alpine`.
- JAR em camadas com `java -Djarmode=tools -jar app.jar extract --layers --launcher` para melhor aproveitamento de cache.
- Usuário não-root (`opsmanager`), `EXPOSE 8080`, healthcheck em `/actuator/health/readiness`.
- `JAVA_OPTS` configurável (ex.: `-XX:MaxRAMPercentage=75`).

### 2.2 Frontend (`frontend/Dockerfile`)

- Multi-stage: `node:22-alpine` (build de produção) → `nginx:1.31-alpine`.
- Nginx com fallback de SPA (`try_files $uri $uri/ /index.html`), compressão gzip, cache dos assets com hash e proxy `/api` → `backend:8080`.
- Cabeçalhos de segurança (CSP compatível com Angular Material, `X-Content-Type-Options`, `Referrer-Policy`).

### 2.3 Convenções

- `.dockerignore` em cada contexto (exclui `target`, `node_modules`, `.git`, relatórios).
- Tags: `ghcr.io/lcs87/opsmanager-backend:<sha>`, `:latest` e `:vX.Y.Z` em tags de release.
- Imagens escaneadas com Trivy no CI (falha em vulnerabilidades `HIGH`/`CRITICAL` corrigíveis).

## 3. Integração e entrega contínua (GitHub Actions)

### 3.1 Workflows

| Workflow | Gatilhos | Jobs |
| --- | --- | --- |
| `backend-ci.yml` | `pull_request` (sempre) e `push` na `main` com `paths: backend/**`, workflow | job `backend-ci`: setup-java 21 Temurin, cache Maven, pré-pull das imagens dos Testcontainers, `./mvnw spotless:check` e `./mvnw verify` (Testcontainers usa o Docker do runner `ubuntu-latest`), publica surefire e JaCoCo como artefatos |
| `frontend-ci.yml` | `pull_request` (sempre) e `push` na `main` com `paths: frontend/**`, workflow | job `frontend-ci`: setup-node 22 com cache npm, `npm ci`, `npm run format:check`, `npm run lint`, `npm run test:ci`, `npm run build`, publica `dist` como artefato |
| `e2e.yml` | `pull_request` para `main` (labels `e2e` ou sempre a partir da Fase 5) | Sobe stack com `docker compose`, executa Playwright, publica relatório e traces em falha |
| `docker-publish.yml` | `push` em tags `v*` e `push` na `main` (branch) | Build e push das imagens para GHCR; assinatura de imagem avaliada na Fase 5 |
| `release.yml` | tag `v*` | Cria GitHub Release com notas geradas (changelog de commits) e anexa sumário de testes |

Os workflows de CI rodam em **todo** pull request (sem filtro de path no evento `pull_request`) para que os checks obrigatórios `backend-ci` e `frontend-ci` sempre reportem; no `push` da `main`, os filtros de path evitam execuções redundantes. Na Fase 0 apenas `backend-ci.yml` e `frontend-ci.yml` estão ativos; `e2e.yml`, `docker-publish.yml` e `release.yml` entram nas fases seguintes.

### 3.2 Portões de qualidade na `main`

- Pull request obrigatório (mesmo para o mantenedor), com CI verde (`backend-ci`, `frontend-ci`).
- Histórico linear (squash merge), branches atualizadas por rebase.
- Branch protection: sem force push, sem deleção da `main`.
- Dependabot semanal (Maven, npm, GitHub Actions e Docker) com agrupamento por ecossistema, configurado em `.github/dependabot.yml`. Upgrades de versão **major** são ignorados de propósito (a stack é fixada pelos ADRs — Java 21, Spring Boot 3.5, Angular 22, Node 22, PostgreSQL 17) e avaliados manualmente; security updates continuam ativos.

### 3.3 Cache e desempenho do CI

- Maven: `actions/setup-java` com `cache: maven`.
- npm: `actions/setup-node` com `cache: npm` e `cache-dependency-path: frontend/package-lock.json`.
- Docker layer cache (`docker/build-push-action` com `cache-from/to: type=gha`).
- Testcontainers: containers reutilizados entre classes de teste; imagem do Postgres pré-pull no job.

### 3.4 Segredos e permissões

- `GITHUB_TOKEN` com permissões mínimas por workflow (`contents: read`, `packages: write` apenas no publish).
- Secrets de deploy (Fase 5) configurados em *Environments* (`demo`) com proteção.
- Nenhum segredo em logs; mascaramento automático do GitHub.

## 4. Git e colaboração

### 4.1 Branches

| Branch | Papel |
| --- | --- |
| `main` | Sempre verde e implantável; histórico linear |
| `feat/<ID>-<slug>` | Nova funcionalidade (ex.: `feat/OS-03-maquina-de-estados`) |
| `fix/<ID>-<slug>` | Correção de bug |
| `docs/<slug>`, `chore/<slug>`, `ci/<slug>` | Documentação, manutenção e pipeline |

Branches curtas (idealmente ≤ 3 dias). Commits seguem [Conventional Commits](../CONTRIBUTING.md) e referenciam a história no rodapé quando aplicável (`Refs: OS-03`).

### 4.2 Pull Requests

- Template em `.github/PULL_REQUEST_TEMPLATE.md`: contexto, o que mudou, como testar, checklist (testes, auditoria, tenant, docs, migração).
- Revisão própria com foco no checklist de segurança ([05](05-seguranca-e-multi-tenancy.md#8-checklist-de-segurança-para-prs)).
- Descrição referencia a issue (`Closes #12`).

### 4.3 Issues, labels e projeto

- Templates: `user-story` (história com critérios de aceite) e `bug-report`.
- Labels: `type: feature|bug|docs|chore|test`, `area: backend|frontend|infra|security`, `priority: p0..p3`, `size: xs|s|m|l`.
- GitHub Projects (quadro Kanban): `Backlog → Ready → In Progress → In Review → Done`.
- Milestones por fase: `M0 Fundação`, `M1 Identidade & Acesso`, `M2 Ativos`, `M3 Ordens de Serviço`, `M4 Dashboards & Auditoria`, `M5 Hardening & Entrega`, `v1.0.0`.

## 5. Ambientes

| Ambiente | Infraestrutura | Banco | Deploy |
| --- | --- | --- | --- |
| **Local** | Docker Compose | PostgreSQL/Redis em containers | Manual (`mvnw`, `npm start`) |
| **CI** | Runners GitHub (efêmeros) | Testcontainers | Automático por PR/push |
| **Demo** (Fase 5) | A definir: PaaS gratuito/baixo custo (ex.: Fly.io, Render) ou VPS com Docker Compose | PostgreSQL e Redis gerenciados/containers com volume | Automático a partir de tag `v*` ou `main`, com smoke test pós-deploy (`/actuator/health` + login seed) |

O ambiente de demonstração terá dados fictícios (seed `demo`), acesso de leitura público via usuário `auditor@demo` e proteção por rate limit. Credenciais de demonstração divulgadas no README apenas para esse ambiente.

## 6. Operação e resposta a incidentes

- **Health checks:** `/actuator/health/liveness` e `/actuator/health/readiness` (DB + Redis) usados pelo orquestrador.
- **Logs:** JSON estruturado com `correlationId`, nível, logger, mensagem e campos de contexto; retenção conforme provedor.
- **Métricas:** Micrometer + Prometheus (latência HTTP, taxa de erros, pool de conexões, hit ratio do cache, contadores de negócio como ordens criadas/resolvidas).
- **Backups do demo:** dump diário do PostgreSQL; Redis sem persistência obrigatória (cache/refresh tokens).
- **Runbook resumido:** falha de Redis → refresh/login retornam 503, dashboards seguem para o banco; falha de DB → readiness falha e tráfego é removido; rollback de deploy → retag da imagem anterior ou revert do commit na `main`.

## 7. Versionamento e releases

- [SemVer](https://semver.org/lang/pt-BR/): `MAJOR.MINOR.PATCH`; durante o MVP, `0.y.z` até a `v1.0.0` na Fase 5.
- Tags anotadas (`v1.0.0`) disparam `release.yml` e `docker-publish.yml`.
- Notas de release agrupadas por tipo de commit (feat, fix, docs, chore) com link para PRs e agradecimentos.
