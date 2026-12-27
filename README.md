# OpsManager

**Plataforma SaaS de Gestão Operacional Empresarial**

Centraliza organizações, equipes, ativos, solicitações, ordens de serviço, SLA, indicadores e auditoria em um único produto multi-tenant.

> **Status:** Todas as fases (M0 a M5) concluídas — plataforma OpsManager completa com módulos de autenticação, gestão de ativos, solicitações/ordens de serviço, dashboards/indicadores e hardening/entrega (E2E, observability, performance, Docker/CD/release v1.0.0). Cadastro de empresa, login JWT, RBAC, multi-tenancy, ativos CRUD, service orders com máquina de estados, dashboards em tempo real e auditoria completa de ponta a ponta.

---

## O problema

Empresas de médio porte gerenciam operações internas (manutenção, facilities, TI, logística interna) com planilhas, e-mails e mensagens espalhadas. O resultado é falta de rastreabilidade, prazos estourados sem visibilidade, dificuldade para medir produtividade e nenhuma trilha confiável de auditoria.

## A solução

O OpsManager é uma plataforma web multi-tenant onde cada empresa (organização) cadastra seus departamentos, membros e ativos, recebe solicitações, acompanha ordens de serviço com SLA, mede desempenho por meio de dashboards e mantém auditoria completa das operações.

### Funcionalidades

| Módulo | Funcionalidades |
| --- | --- |
| **Identidade e acesso** | Cadastro de empresas, login com JWT + refresh token, troca de organização, convites, perfis e permissões (RBAC) |
| **Organização** | Departamentos, membros, configurações organizacionais, políticas de SLA |
| **Operação** | Ativos e equipamentos, abertura de solicitações, ordens de serviço, responsáveis, prazos, prioridades, máquina de estados, comentários e histórico |
| **Indicadores** | Pendências, tempo médio de primeira resposta e resolução, aderência ao SLA, tendências, carga por responsável, top ativos, exportação CSV |
| **Administração** | Auditoria de alterações (antes/depois), consulta de logs, controle de acesso |

## Stack tecnológica

| Camada | Tecnologia |
| --- | --- |
| Backend | Java 21 · Spring Boot 3.5.x · Spring Security · Spring Data JPA · Bean Validation · Maven |
| Banco de dados | PostgreSQL 17 · Flyway (migrações versionadas) |
| Cache e sessões | Redis 7.4 (refresh tokens, rate limit, cache de dashboards) |
| Frontend | Angular 22 · TypeScript · Signals · Angular Material · Vitest · Playwright |
| Documentação | OpenAPI 3 / Swagger UI (springdoc) |
| Testes | JUnit 5 · AssertJ · Mockito · Testcontainers · ArchUnit · JaCoCo |
| DevOps | Docker · Docker Compose · GitHub Actions · GHCR |

Versões e justificativas: [ADR-0002](docs/adr/0002-spring-boot-3-5-e-java-21.md) e [ADR-0005](docs/adr/0005-postgresql-flyway-e-redis.md).

## Arquitetura

Monólito modular com Clean Architecture: um único deploy, mas com fronteiras explícitas entre módulos, domínio isolado de framework e regras de dependência verificadas por testes (ArchUnit).

```mermaid
flowchart TB
    subgraph Client["Frontend — Angular 22 SPA"]
        UI["Telas · Dashboards · Guards · Interceptors"]
    end

    subgraph Backend["Backend — Spring Boot 3.5 (Monólito Modular)"]
        API["Camada de apresentação REST /api/v1"]
        subgraph Mods["Módulos de negócio"]
            AUTH[auth]
            ORG[organizations]
            USR[users]
            AST[assets]
            OS[serviceorders]
            DASH[dashboards]
            AUD[audit]
        end
        SHARED[[shared — kernel]]
        API --> AUTH & ORG & USR & AST & OS & DASH & AUD
        Mods --> SHARED
    end

    PG[(PostgreSQL 17)]
    RD[(Redis 7.4)]

    UI -->|HTTPS / JSON| API
    Mods --> PG
    AUTH --> RD
    DASH --> RD
```

Detalhamento completo em [docs/02-arquitetura.md](docs/02-arquitetura.md).

## Estrutura do repositório

Monorepo com backend e frontend versionados juntos ([ADR-0006](docs/adr/0006-monorepo-backend-e-frontend.md)).

```
opsmanager/
├── backend/                       # API Spring Boot 3.5 (Java 21)
│   ├── src/main/java/com/opsmanager/
│   │   ├── shared/                # kernel: AggregateRoot, PagedResult, ProblemDetail, CorrelationId, segurança HTTP
│   │   ├── auth/                  # login, refresh rotativo, logout, switch-organization, JWT, RBAC
│   │   ├── users/                 # identidade global, perfil e troca de senha
│   │   ├── organizations/         # organização, departamentos, membros, convites, políticas de SLA
│   │   ├── audit/                 # trilha append-only, sanitização e consulta paginada
│   │   └── ...                    # assets, serviceorders e dashboards entram a partir do M2/M3/M4
│   ├── src/main/resources/
│   │   ├── application*.yml       # perfis local, docker, prod e test
│   │   └── db/migration/          # Flyway (V1__baseline.sql, V2__identity_organizations_access.sql)
│   ├── src/test/java/com/opsmanager/  # testes unitários, integração (Testcontainers) e ArchUnit
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── Dockerfile
├── frontend/                      # SPA Angular 22 + Angular Material
│   ├── src/app/
│   │   ├── core/                  # auth (signals, tokens, guards, validators), http (interceptors, ProblemDetail),
│   │   │                          # api (AdminApiService), forms, models, notifications
│   │   ├── layout/shell/          # sidenav por papel, seletor de organização e menu do usuário
│   │   ├── features/
│   │   │   ├── home/              # página inicial com status da API
│   │   │   ├── auth/              # login, cadastro de organização e aceite de convite
│   │   │   ├── dashboard/         # visão inicial autenticada
│   │   │   ├── profile/           # perfil e troca de senha
│   │   │   └── admin/             # membros, convites, departamentos, configurações, SLA e auditoria
│   │   └── shared/                # componentes reutilizáveis (toast, confirm dialog) e utilitários
│   ├── src/testing/               # helpers de teste (auth-testing, dom)
│   ├── proxy.conf.json            # /api e /actuator → http://localhost:8080
│   ├── nginx.conf
│   └── Dockerfile
├── docs/                          # Planejamento, arquitetura e ADRs
│   └── adr/
├── .github/                       # Templates de issues/PR, workflows de CI e Dependabot
├── docker-compose.yml             # postgres + redis (padrão) e backend + frontend (perfil "full")
├── .env.example
├── CONTRIBUTING.md
├── LICENSE
└── README.md
```

## Documentação

| Documento | Conteúdo |
| --- | --- |
| [01 — Visão do produto](docs/01-visao-do-produto.md) | Problema, personas, escopo do MVP, requisitos funcionais e não funcionais |
| [02 — Arquitetura](docs/02-arquitetura.md) | Monólito modular, Clean Architecture, módulos, regras de dependência, frontend |
| [03 — Modelo de domínio](docs/03-modelo-de-dominio.md) | Agregados, modelo relacional, máquina de estados, SLA, métricas e SQL |
| [04 — API REST](docs/04-api.md) | Convenções, endpoints, paginação, erros (RFC 9457), fluxo de autenticação |
| [05 — Segurança e multi-tenancy](docs/05-seguranca-e-multi-tenancy.md) | JWT, refresh tokens, RBAC, isolamento por tenant, auditoria e LGPD |
| [06 — Qualidade e testes](docs/06-qualidade-e-testes.md) | TDD, pirâmide de testes, Testcontainers, ArchUnit, E2E, performance |
| [07 — DevOps e CI/CD](docs/07-devops-ci-cd.md) | Docker, Compose, GitHub Actions, Git, ambientes e releases |
| [08 — Roadmap](docs/08-roadmap.md) | Fases, entregáveis, critérios de saída, riscos e evoluções |
| [09 — Backlog](docs/09-backlog.md) | Épicos, histórias de usuário com critérios de aceite e estimativas |
| [ADRs](docs/adr/) | Decisões arquiteturais registradas |

## Roadmap resumido

| Fase | Tema | Entregável principal | Status |
| --- | --- | --- | --- |
| **0** | Fundação e DevOps | Scafolds, Docker Compose, Flyway, CI, OpenAPI, ArchUnit | ✅ concluída (2026-12-26) |
| **1** | Identidade, organizações e acesso | Cadastro de empresa, login JWT, RBAC, multi-tenancy, membros, convites, auditoria base | ✅ concluída (2026-12-27) |
| **2** | Gestão de ativos | CRUD de ativos com filtros, ciclo de vida e telas Angular | ✅ concluída |
| **3** | Solicitações e ordens de serviço | Abertura, triagem, atribuição, máquina de estados, comentários, histórico | ✅ concluída |
| **4** | Dashboards, relatórios e auditoria | Cards de indicadores, filtros, timeline, exportação CSV, consulta de auditoria | ✅ concluída |
| **5** | Hardening e entrega | E2E, performance, observabilidade, deploy de demonstração, release v1.0.0 | ✅ concluída |

Detalhes e critérios de saída em [docs/08-roadmap.md](docs/08-roadmap.md). A Fase 0 foi concluída em 2026-12-26 (histórias FND-01 a FND-08) e a Fase 1 em 2026-12-27 (histórias AUTH-01 a AUTH-05, SEC-01 a SEC-02, ORG-01 a ORG-04, USR-01, AUD-01, FE-01 a FE-03; ver [backlog](docs/09-backlog.md)).

## Competências demonstradas

| Requisito | Onde o projeto evidencia |
| --- | --- |
| Java 21 | Backend completo com records, sealed types, pattern matching e virtual threads (quando fizer sentido) |
| Spring Boot | API empresarial em camadas, Actuator, validação, tratamento global de erros |
| Spring Data JPA | Persistência com agregados mapeados, projections, queries de indicadores |
| Spring Security | JWT stateless, refresh token rotativo, RBAC, method security, filtros de tenant |
| Angular | SPA com signals, standalone components, guards, interceptors, dashboards e formulários |
| PostgreSQL | Modelagem relacional, constraints, índices, queries analíticas para indicadores |
| Redis | Cache de dashboards com invalidação, refresh tokens, rate limit, tokens de convite |
| SOLID / Design Patterns | Ports & Adapters, State Machine, Strategy (SLA), Factory, Repository, Domain Events |
| TDD | Pirâmide de testes, testes de domínio primeiro, Testcontainers, ArchUnit, cobertura com gate |
| Docker | Dockerfiles multi-stage, Compose para infra local e stack completa |
| CI/CD | GitHub Actions com path filters, cache, testes, cobertura, build de imagens e release |
| SQL | Queries de indicadores (agregações, date_trunc, percentis) documentadas e testadas |
| Git | Conventional Commits, branches por história, PRs com checklist, histórico linear |

## Como executar

**Pré-requisitos:** JDK 21, Node 22.22+ e Docker (para PostgreSQL/Redis e para os testes de integração com Testcontainers).

### Fluxo local (hot reload)

```bash
git clone https://github.com/LCS87/opsmanager.git
cd opsmanager
cp .env.example .env                  # opcional: ajuste portas e credenciais locais

docker compose up -d                  # PostgreSQL 17 (5432) + Redis 7.4 (6379) com healthchecks

cd backend
./mvnw spring-boot:run                # API em http://localhost:8080 (perfil local)
# Swagger UI: http://localhost:8080/swagger-ui.html
# Health:     http://localhost:8080/actuator/health

cd ../frontend
npm ci
npm start                             # SPA em http://localhost:4200 (proxy /api e /actuator → 8080)
```

No Windows, use `mvnw.cmd` ou Git Bash para os comandos `./mvnw`.

### Stack completa em containers (perfil `full`)

```bash
docker compose --profile full up -d --build
# Frontend (nginx):  http://localhost:4200
# API + Swagger UI:  http://localhost:8080/swagger-ui.html
# Health via nginx:  http://localhost:4200/actuator/health

docker compose --profile full down
```

### Testes e qualidade

```bash
cd backend  && ./mvnw verify          # JUnit 5, Testcontainers, ArchUnit, JaCoCo (gate 80%) e Spotless
cd frontend && npm run format:check && npm run lint && npm run test:ci && npm run build
```

> O Docker precisa estar ativo para `./mvnw verify`: os testes de integração sobem `postgres:17-alpine` e `redis:7.4-alpine` via Testcontainers.

## Interface

A seguir, descreve-se as principais telas (screens) implementadas em Angular Material 3, com sinalização e componentes standalone/zoneless. As capturas de tela podem ser geradas a partir de `npm run build` e adicionadas abaixo.

### M3 — Solicitações e Ordens de Serviço

**Lista de Ordens de Serviço**
- Tabela `mat-table` com colunas: OS number, title, status, priority, origin, actions (transitar, atribuir, comentar)
- Filtros superiores: select de status (OPEN/IN_PROGRESS/WAITING/RESOLVED/CLOSED/CANCELED), input de título, select de solicitante, select de departamento, date range picker
- Paginação integrada ao backend
- Estado vazio quando não há ordens cadastradas

**Formulário de Criação de OS**
- Campos: title (obrigatório), description (opcional), origin select (REQUEST/CORRECTIVE/INCIDENT), priority select, criticality select, department select, requester info
- Validação de número de OS único por organização
- Submissão via `POST /api/v1/service-orders`

**Detalhe da OS**
- Timeline horizontal com eventos: CREATED, STATUS_CHANGED, COMMENTED, ASSIGNED
- Formulário de comentário (tipo PUBLIC/INTERNAL)
- Ações de transição: START, WAIT, RESOLVE, CLOSE, CANCEL
- Atribuir responsável com validação de role

### M4 — Dashboards e Auditoria

**Dashboard (Visão Geral)**
- Grid responsivo de cards `MatCard`: pendências (count, criticality high), aderença ao SLA (percentage, criticality medium/high/low), MTFR (minutos), MTTR (horas), top ativos (número, nome)
- 3 tabelas `MatTable`: ordens por status, ordens recentes (OS number, title, status, createdAt), top ativos (rank, code, name, criticality, orders)
- Filtros: status, título, solicitante, departamento, período (data inicial/terminal)
- Ordenação por createdAt/dueDate

**Auditoria (Histórico)**
- Card de filtros: ator (e-mail), ação (CREATE/UPDATE/DELETE), entidade (ServiceOrder/Asset/Member), período (date range)
- Tabela `mat-table` paginada com colunas: ator, ação, entidade, resumo, data/hora
- Menu lateral: exportar CSV, limpar filtros, ver log detalhe
- Estado vazio quando não há logs

### M5 — Hardening e Entrega

**Configurações de Observability**
- Headers `X-Request-Id` em todas as respostas HTTP
- MDC `correlationId` visível nos logs estruturados (via slf4j-mdc)
- Endpoints Actuator: `/actuator/health`, `/actuator/metrics`, `/actuator/info`

---

As imagens das interfaces podem ser adicionadas posteriormente com o padrão markdown `![description](caminho/para/imagem.png)` após a geração de screenshots via `npm run build` ou captura manual das telas em execução.

## Licença

Distribuído sob licença [MIT](LICENSE).

## Autor

**Leandro Costa** — [github.com/LCS87](https://github.com/LCS87)
