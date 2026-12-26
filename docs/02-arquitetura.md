# 02 — Arquitetura

## 1. Visão geral

O OpsManager adota um **monólito modular com Clean Architecture**: um único artefato implantável (API Spring Boot) e uma SPA Angular, mas com módulos de negócio com fronteiras explícitas, domínio isolado de frameworks e regras de dependência verificadas automaticamente.

Essa escolha é deliberada: o domínio ainda está em evolução e um monólito bem estruturado entrega transações fortes, simplicidade operacional e velocidade de entrega, sem abrir mão da possibilidade de extrair um módulo para serviço próprio no futuro ([ADR-0001](adr/0001-monolito-modular-com-clean-architecture.md)).

### 1.1 Contexto (C4 — nível 1)

```mermaid
flowchart LR
    U["Usuário do navegador<br/>(admin, gestor, agente, solicitante, auditor)"]
    SPA["OpsManager Web<br/>Angular 22 SPA"]
    API["OpsManager API<br/>Spring Boot 3.5"]
    DB[("PostgreSQL 17")]
    RD[("Redis 7.4")]

    U -->|HTTPS| SPA
    SPA -->|REST / JSON / JWT| API
    API -->|JDBC| DB
    API -->|RESP| RD
```

### 1.2 Contêineres (C4 — nível 2)

```mermaid
flowchart TB
    subgraph Browser["Navegador"]
        SPA["Angular SPA<br/>features + core + shared"]
    end

    subgraph Backend["backend — Spring Boot 3.5"]
        SEC["Filtros: CorrelationId → JWT → TenantContext"]
        REST["Controllers REST /api/v1"]
        subgraph Modules["Módulos"]
            AUTH[auth]
            ORG[organizations]
            USR[users]
            AST[assets]
            OS[serviceorders]
            DASH[dashboards]
            AUD[audit]
        end
        DB_LAYER["Adapters JPA / JdbcTemplate"]
    end

    PG[("PostgreSQL 17<br/>schema opsmanager")]
    RD[("Redis 7.4<br/>cache · refresh · rate limit · convites")]

    SPA --> SEC --> REST --> Modules --> DB_LAYER --> PG
    AUTH --> RD
    DASH --> RD
    AUD --> PG
```

## 2. Estrutura do backend

```
backend/src/main/java/com/opsmanager/
├── OpsManagerApplication.java
├── shared/                     # Kernel compartilhado, sem dependência de módulos
│   ├── domain/                 # AggregateRoot, DomainEvent
│   ├── application/            # PagedResult e exceções base (ResourceNotFoundException, BusinessRuleException, ConflictException)
│   ├── infrastructure/         # Configuração de infraestrutura técnica (ex.: OpenAPI/springdoc)
│   └── presentation/           # GlobalExceptionHandler (ProblemDetail), CorrelationIdFilter, segurança HTTP baseline, OpenAPI
├── auth/                       # Login, refresh, logout, switch-organization, JWT
├── users/                      # Identidade global, perfil, senha
├── organizations/              # Organizações, departamentos, membros, convites, SLA policies
├── assets/                     # Ativos e equipamentos
├── serviceorders/              # Solicitações, ordens de serviço, transições, comentários, histórico
├── dashboards/                 # Consultas de indicadores, cache e exportação CSV
└── audit/                      # Gravação e consulta de trilha de auditoria
```

### 2.1 Anatomia de um módulo

Cada módulo tem as mesmas quatro camadas, com pacotes espelhando a responsabilidade:

```
serviceorders/
├── domain/
│   ├── model/                  # ServiceOrder (agregado), ServiceOrderComment, OrderHistoryEntry
│   ├── vo/                     # OrderNumber, SlaDeadlines, OrderStatus, Priority, OrderType
│   ├── exception/              # InvalidOrderTransitionException, ...
│   └── port/                   # ServiceOrderRepository (porta de saída, interface)
├── application/
│   ├── port/in/                # Casos de uso (interfaces): OpenServiceOrder, TransitionServiceOrder, ...
│   ├── port/out/               # Portas de saída adicionais: SequenceGenerator, AuditPublisher, ...
│   ├── usecase/                # Implementação dos casos de uso (@Service, @Transactional)
│   ├── command/ e query/       # Commands, queries e resultados (records)
│   └── exception/              # NotFoundException, ForbiddenException, BusinessRuleException
├── infrastructure/
│   ├── persistence/            # Entidades JPA, Spring Data repositories, adapters, mappers
│   └── config/                 # Beans específicos do módulo
└── presentation/
    ├── controller/             # @RestController
    ├── request/ e response/    # DTOs de entrada/saída com Bean Validation
    └── assembler/              # Conversão DTO ⇄ application
```

### 2.2 Regra de dependência (Clean Architecture)

```mermaid
flowchart LR
    P["presentation<br/>Controllers, DTOs"] --> A["application<br/>Use cases, ports"]
    I["infrastructure<br/>JPA, Redis, adapters"] --> A
    I --> D
    A --> D["domain<br/>Entidades, VOs, regras, portas"]
```

- **domain** não conhece application, infrastructure, presentation, Spring, JPA ou Jackson. É Java puro (exceto anotações de validação quando estritamente necessário — preferimos validar nos commands/DTOs).
- **application** depende apenas de domain. Orquestra casos de uso, transações, autorização de domínio e publicação de eventos. Define portas de saída que a infraestrutura implementa.
- **infrastructure** implementa as portas de saída (persistência, cache, sequências).
- **presentation** depende de application (interfaces de casos de uso), nunca de repositórios ou entidades JPA diretamente.

> **Pragmatismo:** o domínio é rico onde existe regra relevante (máquina de estados da ordem de serviço, cálculo de SLA, ciclo de vida do ativo, convites). Operações puramente CRUD (ex.: departamentos) ainda seguem a mesma estrutura de camadas, mas com mapeamentos diretos.

### 2.3 Regras entre módulos (verificadas com ArchUnit)

| # | Regra |
| --- | --- |
| R1 | `domain` de qualquer módulo não acessa `application`, `infrastructure`, `presentation` nem tipos de frameworks. |
| R2 | `application` não acessa `infrastructure` nem `presentation`. |
| R3 | `presentation` não acessa `infrastructure` nem `domain` diretamente (apenas `application`). |
| R4 | Um módulo só pode importar de outro módulo o que estiver em `application.port` (interfaces públicas) e tipos de eventos em `shared`. Nenhum módulo acessa `*.infrastructure.*` ou `*.presentation.*` de outro. |
| R5 | `shared` não depende de nenhum módulo de negócio. |
| R6 | Entidades JPA (`@Entity`) não saem da camada `infrastructure.persistence`; nunca são retornadas por controllers. |
| R7 | Controllers não usam repositórios Spring Data diretamente. |

### 2.4 Comunicação entre módulos

| Origem → Destino | Mecanismo | Exemplo |
| --- | --- | --- |
| `serviceorders` → `assets` | Porta de saída `AssetLookup` (implementada por adapter em `serviceorders.infrastructure` que chama o caso de uso/porta pública de `assets`) | Validar que o ativo existe e pertence à organização ativa |
| `serviceorders` → `organizations` | Porta `MemberLookup` / `DepartmentLookup` | Validar responsável ativo e departamento |
| `serviceorders` → `users` | Porta `UserLookup` | Obter dados do solicitante para notificações/relatórios |
| `auth` → `users`, `organizations` | Portas `CredentialVerifier`, `MembershipResolver` | Autenticar e montar claims (org ativa, papel) |
| `organizations` → `users` | Porta `UserDirectory` | Criar usuário ao aceitar convite |
| Todos → `audit` | Evento de aplicação `AuditEvent` publicado via `AuditPublisher` (porta em `shared.application`), consumido por `audit` com `@TransactionalEventListener(phase = BEFORE_COMMIT)` | Registrar criação/alteração/exclusão com antes/depois |
| `dashboards` → dados de OS/ativos | Queries SQL dedicadas (read model) via `JdbcTemplate`/`NamedParameterJdbcTemplate`, somente leitura | Agregações de indicadores |

Cada adapter que cruza módulos é uma **porta explícita**, o que mantém o grafo de dependências acíclico e permitiria extrair um módulo no futuro.

### 2.5 Ciclo de vida de uma requisição

```mermaid
sequenceDiagram
    autonumber
    participant C as Cliente (Angular)
    participant F as Filtros (CorrelationId, JWT, TenantContext)
    participant CT as Controller
    participant UC as Caso de uso (@Transactional)
    participant DM as Domínio
    participant RP as Repositório (adapter JPA)
    participant DB as PostgreSQL
    participant EV as Eventos → Audit / Cache

    C->>F: POST /api/v1/service-orders (Bearer JWT)
    F->>F: valida JWT, extrai userId, orgId, role, jti
    F->>F: abre TenantContext (orgId) e MDC (correlationId, userId)
    F->>CT: requisição autenticada
    CT->>CT: valida DTO (@Valid)
    CT->>UC: comando (ator, tenant, dados)
    UC->>UC: autoriza (papel + regra de propriedade)
    UC->>DM: executa regra de negócio
    DM-->>UC: agregado/eventos
    UC->>RP: persiste
    RP->>DB: INSERT/UPDATE com organization_id
    UC->>EV: publica AuditEvent / evento de domínio
    EV->>DB: INSERT audit_logs (mesma transação)
    UC-->>CT: resultado
    CT-->>C: 201 Created + Location + corpo
```

Pontos importantes:

- **Transações:** uma transação por caso de uso (`@Transactional` em `application.usecase`). Eventos de auditoria são persistidos **na mesma transação** (`BEFORE_COMMIT`); eventos de cache/invalidação rodam `AFTER_COMMIT`.
- **Autenticação e tenant:** um filtro dedicado lê o JWT, valida assinatura e expiração e popula `SecurityContext` + `TenantContext` (ThreadLocal limpo em `finally`). O `TenantContext` alimenta o `CurrentTenantIdentifierResolver` do Hibernate.
- **Autorização:** em duas camadas — `@PreAuthorize` no controller/use case para o papel (ex.: `hasAuthority('order:write')`) e regras de propriedade no caso de uso/domínio (ex.: agente só resolve ordem atribuída a si).
- **Erros:** exceções de domínio/aplicação são traduzidas para `ProblemDetail` (RFC 9457) no `shared.presentation.GlobalExceptionHandler`.

### 2.6 Persistência e multi-tenancy

- **Banco:** PostgreSQL; schema único; toda tabela de negócio possui `organization_id NOT NULL` com FK para `organizations`.
- **Isolamento:** Hibernate 6 `@TenantId` nas entidades multi-tenant + `CurrentTenantIdentifierResolver` lendo o `TenantContext`. Isso faz o Hibernate filtrar automaticamente os `SELECT` por tenant e preencher o `organization_id` em `INSERT`. Testes de integração garantem que consultas por id de outro tenant resultam em `404`.
- **Flyway** gerencia o schema (`backend/src/main/resources/db/migration`). Nenhum `ddl-auto` em runtime — apenas `validate`.
- **Auditoria** é append-only. A aplicação não expõe update/delete.

Detalhes do modelo em [03-modelo-de-dominio.md](03-modelo-de-dominio.md) e do isolamento em [05-seguranca-e-multi-tenancy.md](05-seguranca-e-multi-tenancy.md).

### 2.7 Cache e Redis

| Uso | Chave | TTL | Invalidação |
| --- | --- | --- | --- |
| Refresh token | `auth:refresh:{sha256(token)}` | 7 dias | Removido no logout, na rotação e na detecção de reuso |
| Rate limit de login | `auth:login-attempts:{email}` / `{ip}` | 15 min | Contador incrementado a cada falha |
| Token de convite | Persistido em tabela `invitations` (hash) | 72 h | Uso único, revogação ou expiração |
| Cache de dashboard | `dash:{orgId}:v{version}:{metrica}:{hashParams}` | 60 s (overview) a 5 min (tendências) | Invalidação por versão: mutações em ordens fazem `INCR dash:{orgId}:version` |
| Cache de lookup (políticas SLA, departamentos) | `org:{orgId}:sla-policies` | 10 min | Evict na alteração |

**Estratégia:** cache-aside com chaves versionadas, evitando `KEYS`/`SCAN` em produção. Se o Redis estiver indisponível, o cache de dashboards falha de forma aberta (consulta o banco); autenticação retorna `503` para refresh/login, pois depende de estado seguro.

### 2.8 Observabilidade

- `spring-boot-starter-actuator`: `/actuator/health` (liveness/readiness com checagens de DB e Redis), `/actuator/prometheus` (Micrometer), `/actuator/info`.
- Logs estruturados em JSON (recurso nativo de structured logging do Spring Boot 3.4+) com `correlationId`, `organizationId`, `userId` via MDC.
- Cabeçalho `X-Request-Id` aceito do cliente ou gerado no filtro e devolvido na resposta.
- Exposição restrita: apenas `health` e `info` públicos; métricas protegidas ou restritas à rede interna.

## 3. Arquitetura do frontend

```
frontend/src/app/
├── app.config.ts               # Providers: router, http, zoneless, material
├── app.routes.ts               # Rotas lazy por feature
├── core/
│   ├── auth/                   # AuthService (signals), token storage, guards (authGuard, roleGuard, orgGuard)
│   ├── http/                   # authInterceptor, errorInterceptor (ProblemDetail), apiBaseUrl
│   ├── config/                 # environment, app settings
│   └── models/                 # Tipos compartilhados (User, Role, PageResponse, ProblemDetail)
├── shared/
│   ├── ui/                     # Componentes reutilizáveis: page-header, empty-state, confirm-dialog, data-table
│   ├── pipes/ e directives/
│   └── utils/                  # formatadores de data, telefone, documento
├── layout/
│   ├── shell/                  # Sidenav + topbar + seletor de organização + menu do usuário
│   └── auth-layout/            # Layout de telas públicas (login, cadastro, convite)
└── features/
    ├── auth/                   # login, register-organization, accept-invitation
    ├── dashboard/              # overview, trends, workload, assets
    ├── assets/                 # lista, formulário, detalhe
    ├── service-orders/         # lista/kanban, abertura, detalhe, timeline, comentários
    └── admin/                  # membros, convites, departamentos, SLA, configurações, auditoria
```

Decisões de frontend:

| Tema | Decisão |
| --- | --- |
| Componentes | Standalone + `ChangeDetectionStrategy.OnPush`, sem NgModules |
| Estado | Signals + services com `providedIn: 'root'`; sem NgRx no MVP (estado local e de servidor simples) |
| Change detection | Zoneless |
| UI | Angular Material (tema M3 customizado) + SCSS com design tokens |
| HTTP | `HttpClient` + interceptors: `authInterceptor` (Bearer), `errorInterceptor` (mapeia `ProblemDetail` para mensagens amigáveis), `loadingInterceptor` opcional |
| Rotas | Lazy loading por feature; guards funcionais (`CanActivateFn`) |
| Sessão | Access token em memória; refresh token e dados do usuário persistidos conforme estratégia definida no ADR-0004 (com mitigação de XSS) |
| Testes | Vitest + Angular Testing Library para unidade/componentes; Playwright para E2E |
| Tipos da API | Modelos TypeScript escritos à mão e alinhados ao OpenAPI; geração automática de cliente avaliada na Fase 5 |

```mermaid
flowchart LR
    subgraph Angular["Angular 22"]
        R[Router + Guards] --> F[Feature Components]
        F --> S[Feature Services / API clients]
        S --> I[Interceptors]
        I --> A[HttpClient]
        S --> ST[Signals / estado local]
    end
    A -->|/api/v1| BE[Backend]
```

## 4. Decisões registradas (ADRs)

| ADR | Decisão |
| --- | --- |
| [0001](adr/0001-monolito-modular-com-clean-architecture.md) | Monólito modular com Clean Architecture em vez de microsserviços |
| [0002](adr/0002-spring-boot-3-5-e-java-21.md) | Java 21 + Spring Boot 3.5.x, sem Lombok |
| [0003](adr/0003-multi-tenancy-shared-schema-com-tenant-id.md) | Multi-tenancy com schema compartilhado e `organization_id` |
| [0004](adr/0004-autenticacao-jwt-com-refresh-token-em-redis.md) | JWT de acesso curto + refresh token opaco rotativo no Redis |
| [0005](adr/0005-postgresql-flyway-e-redis.md) | PostgreSQL 17 + Flyway e Redis 7.4 |
| [0006](adr/0006-monorepo-backend-e-frontend.md) | Monorepo com `backend/` e `frontend/` |
| [0007](adr/0007-dashboard-com-read-models-e-cache.md) | Dashboards com read models SQL e cache versionado no Redis |
