# 03 — Modelo de domínio

## 1. Linguagem ubíqua

| Termo | Definição |
| --- | --- |
| **Organização** (tenant) | Empresa cliente do SaaS. Todos os dados de negócio pertencem a exatamente uma organização. |
| **Membro** | Vínculo de um usuário com uma organização, com papel, departamento e status próprios. |
| **Usuário** | Identidade global de acesso (e-mail único), que pode ser membro de várias organizações. |
| **Departamento** | Agrupamento organizacional de membros e ativos (ex.: Manutenção, TI, Facilities). |
| **Ativo** | Equipamento, veículo, instalação ou software sob responsabilidade da organização. |
| **Solicitação** | Pedido de atendimento aberto por um solicitante. No modelo, é uma ordem de serviço do tipo `REQUEST` aberta por um usuário com papel `REQUESTER`. |
| **Ordem de serviço (OS)** | Unidade de trabalho da operação: tem número, tipo, prioridade, responsável, prazo e ciclo de vida. |
| **Responsável** (`assignee`) | Membro ativo que atende a OS. |
| **Solicitante** (`requester`) | Membro que abriu a OS. |
| **Política de SLA** | Tempos-alvo de primeira resposta e de resolução para cada prioridade. |
| **Histórico da OS** | Linha do tempo de negócio visível aos usuários (mudanças de status, atribuição, comentários). |
| **Auditoria** | Registro técnico imutável de quem alterou o quê, quando, de onde, com estado anterior e posterior. |

> **Decisão de modelagem:** solicitação e ordem de serviço são o **mesmo agregado**. Uma solicitação é apenas uma OS criada por um solicitante (`origin = REQUESTER`, tipo inicial `REQUEST`). Isso evita dois ciclos de vida paralelos e retrabalho de conversão; a triagem é a edição dos campos pela gestão.

## 2. Agregados e invariantes

### 2.1 Organization (raiz)

- Contém `Department`, `Membership`, `SlaPolicy` e `Invitation` como entidades dependentes.
- **Invariantes:**
  - `slug` único global; `name` obrigatório.
  - Toda organização tem ao menos um `ORG_ADMIN` ativo (RN-02).
  - Uma organização nasce com as quatro políticas de SLA padrão.
  - `email` de usuário é único globalmente; a unicidade de membership é por `(organization_id, user_id)`.

### 2.2 Asset (raiz)

- Referencia `Department` e `User` (responsável/custodiante) por identificador.
- **Invariantes:**
  - `(organization_id, code)` único.
  - `serial_number` único dentro da organização quando informado.
  - Ativo `RETIRED` não pode retornar a `ACTIVE` (baixa definitiva).
  - Não pode ir para `RETIRED` com OS em andamento (`OPEN`, `IN_PROGRESS`, `WAITING`).
  - Ativo só pode ser referenciado por OS da mesma organização.

### 2.3 ServiceOrder (raiz)

- Contém `ServiceOrderComment` e `ServiceOrderHistory` como entidades filhas.
- **Invariantes:**
  - `number` único por organização, no formato `OS-{ano}-{sequencial:6}`.
  - `resolution_due_at` e `first_response_due_at` sempre definidos na abertura.
  - `assignee`, quando definido, é membro ativo da organização com papel `AGENT`, `MANAGER` ou `ORG_ADMIN`. O responsável pode pertencer a outro departamento (colaboração entre equipes), mas a visibilidade do agente continua restrita às ordens do seu departamento ou atribuídas a si.
  - `asset`, quando definido, pertence à organização.
  - Só existem transições previstas na máquina de estados.
  - Ordens `CLOSED` e `CANCELED` não aceitam alteração, comentário ou transição.
  - Transição para `CANCELED` exige `cancel_reason`; `WAIT` exige motivo; `RESOLVE` exige descrição da solução.
  - `first_response_at` é preenchido na primeira entrada em `IN_PROGRESS`.
  - `resolved_at` é limpo em `REOPEN` e preenchido em `RESOLVE`.
  - `sla_breached` **não é coluna**: é derivado (`resolved_at > resolution_due_at` para ordens resolvidas/fechadas; `now() > resolution_due_at` para ordens ativas).

### 2.4 AuditLog (append-only)

- Sem alteração ou exclusão pela aplicação (RN-11).
- Guarda `before_state` e `after_state` em JSONB para ações de alteração.

### 2.5 Value objects e enums

| Tipo | Valores |
| --- | --- |
| `Role` | `ORG_ADMIN`, `MANAGER`, `AGENT`, `REQUESTER`, `AUDITOR` |
| `Permission` | `org:settings:write`, `members:manage`, `departments:manage`, `invitations:manage`, `assets:read`, `assets:write`, `orders:read:all`, `orders:read:own`, `orders:create`, `orders:triage`, `orders:assign`, `orders:work`, `orders:cancel`, `orders:close`, `comments:internal`, `dashboards:read`, `reports:export`, `audit:read` |
| `AssetStatus` | `ACTIVE`, `IN_MAINTENANCE`, `INACTIVE`, `RETIRED` |
| `AssetType` | `EQUIPMENT`, `VEHICLE`, `FACILITY`, `SOFTWARE`, `OTHER` |
| `Criticality` | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `OrderType` | `REQUEST`, `INCIDENT`, `CORRECTIVE`, `PREVENTIVE`, `INSTALLATION`, `INSPECTION` |
| `Priority` | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `OrderStatus` | `OPEN`, `IN_PROGRESS`, `WAITING`, `RESOLVED`, `CLOSED`, `CANCELED` |
| `CommentVisibility` | `PUBLIC`, `INTERNAL` |
| `SlaDeadlines` | `firstResponseDueAt`, `resolutionDueAt` (calculado a partir de `openedAt` + política) |
| `OrderNumber` | `OS-{year}-{sequence}` |

## 3. Modelo relacional

Convenções: tabelas em `snake_case` plural; PKs `uuid` (UUID time-ordered gerado pelo Hibernate, `@UuidGenerator(style = TIME)`) exceto tabelas append-only de alto volume (`bigint generated always as identity`); timestamps `timestamptz` em UTC; `version bigint` para optimistic locking; enums persistidos como `varchar` com `CHECK`.

```mermaid
erDiagram
    ORGANIZATIONS ||--o{ DEPARTMENTS : has
    ORGANIZATIONS ||--o{ MEMBERSHIPS : has
    USERS ||--o{ MEMBERSHIPS : joins
    DEPARTMENTS ||--o{ MEMBERSHIPS : groups
    ORGANIZATIONS ||--o{ INVITATIONS : issues
    ORGANIZATIONS ||--o{ SLA_POLICIES : defines
    ORGANIZATIONS ||--o{ ASSETS : owns
    DEPARTMENTS ||--o{ ASSETS : allocates
    USERS ||--o{ ASSETS : custodian
    ORGANIZATIONS ||--o{ SERVICE_ORDERS : owns
    ASSETS ||--o{ SERVICE_ORDERS : referenced_by
    DEPARTMENTS ||--o{ SERVICE_ORDERS : receives
    USERS ||--o{ SERVICE_ORDERS : requests
    USERS ||--o{ SERVICE_ORDERS : assigned
    SERVICE_ORDERS ||--o{ SERVICE_ORDER_COMMENTS : has
    SERVICE_ORDERS ||--o{ SERVICE_ORDER_HISTORY : has
    USERS ||--o{ SERVICE_ORDER_COMMENTS : authors
    ORGANIZATIONS ||--o{ ORDER_SEQUENCES : tracks
    ORGANIZATIONS ||--o{ AUDIT_LOGS : records
```

### 3.1 Tabelas

#### `organizations`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | uuid | PK |
| `name` | varchar(120) | not null |
| `slug` | varchar(140) | not null, unique |
| `document` | varchar(20) | null (CNPJ/CPF, validado quando presente) |
| `timezone` | varchar(64) | not null, default `'America/Sao_Paulo'` |
| `status` | varchar(20) | not null, check in (`ACTIVE`,`SUSPENDED`) |
| `created_at`, `updated_at` | timestamptz | not null |
| `version` | bigint | not null |

#### `departments`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | uuid | PK |
| `organization_id` | uuid | not null, FK → organizations |
| `name` | varchar(100) | not null |
| `active` | boolean | not null default true |
| `created_at`, `updated_at` | timestamptz | not null |
| `version` | bigint | not null |

Unique: `(organization_id, name)`.

#### `users`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | uuid | PK |
| `name` | varchar(120) | not null |
| `email` | varchar(160) | not null, unique (armazenado em minúsculas) |
| `password_hash` | varchar(100) | not null |
| `status` | varchar(20) | not null, check in (`ACTIVE`,`DISABLED`) |
| `last_login_at` | timestamptz | null |
| `created_at`, `updated_at` | timestamptz | not null |
| `version` | bigint | not null |

#### `memberships`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | uuid | PK |
| `organization_id` | uuid | not null, FK → organizations |
| `user_id` | uuid | not null, FK → users |
| `department_id` | uuid | null, FK → departments |
| `role` | varchar(20) | not null, check in papéis |
| `status` | varchar(20) | not null, check in (`ACTIVE`,`DISABLED`) |
| `created_at`, `updated_at` | timestamptz | not null |
| `version` | bigint | not null |

Unique: `(organization_id, user_id)`. Índice: `(user_id)`.

#### `invitations`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | uuid | PK |
| `organization_id` | uuid | not null, FK → organizations |
| `email` | varchar(160) | not null |
| `role` | varchar(20) | not null |
| `department_id` | uuid | null, FK → departments |
| `token_hash` | varchar(64) | not null, unique (SHA-256 do token) |
| `invited_by` | uuid | null, FK → users |
| `expires_at` | timestamptz | not null |
| `accepted_at` | timestamptz | null |
| `revoked_at` | timestamptz | null |
| `created_at` | timestamptz | not null |

Índice: `(organization_id, email)`.

#### `sla_policies`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | uuid | PK |
| `organization_id` | uuid | not null, FK → organizations |
| `priority` | varchar(10) | not null, check in prioridades |
| `response_minutes` | integer | not null, check > 0 |
| `resolution_minutes` | integer | not null, check >= `response_minutes` |
| `updated_at` | timestamptz | not null |
| `updated_by` | uuid | null, FK → users |

Unique: `(organization_id, priority)`.

Valores padrão criados no registro da organização:

| Prioridade | Primeira resposta | Resolução |
| --- | --- | --- |
| `CRITICAL` | 15 min | 4 h (240 min) |
| `HIGH` | 30 min | 8 h (480 min) |
| `MEDIUM` | 2 h (120 min) | 24 h (1.440 min) |
| `LOW` | 8 h (480 min) | 72 h (4.320 min) |

#### `assets`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | uuid | PK |
| `organization_id` | uuid | not null, FK → organizations |
| `department_id` | uuid | null, FK → departments |
| `custodian_id` | uuid | null, FK → users (responsável pelo ativo) |
| `code` | varchar(40) | not null |
| `name` | varchar(120) | not null |
| `type` | varchar(20) | not null |
| `criticality` | varchar(10) | not null |
| `serial_number` | varchar(80) | null |
| `location` | varchar(160) | null |
| `status` | varchar(20) | not null |
| `acquired_on` | date | null |
| `warranty_until` | date | null |
| `notes` | text | null |
| `created_by` | uuid | null, FK → users |
| `created_at`, `updated_at` | timestamptz | not null |
| `version` | bigint | not null |

Unique parciais: `(organization_id, code)`; `(organization_id, serial_number) WHERE serial_number IS NOT NULL`. Índices: `(organization_id, status)`, `(organization_id, department_id)`.

#### `service_orders`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | uuid | PK |
| `organization_id` | uuid | not null, FK → organizations |
| `number` | varchar(20) | not null |
| `title` | varchar(160) | not null |
| `description` | text | not null |
| `type` | varchar(20) | not null |
| `category` | varchar(60) | null |
| `priority` | varchar(10) | not null |
| `status` | varchar(20) | not null |
| `origin` | varchar(20) | not null (`REQUESTER`,`AGENT`,`MANAGER`,`ADMIN`) |
| `asset_id` | uuid | null, FK → assets |
| `department_id` | uuid | null, FK → departments |
| `requester_id` | uuid | not null, FK → users |
| `assignee_id` | uuid | null, FK → users |
| `first_response_due_at` | timestamptz | not null |
| `resolution_due_at` | timestamptz | not null |
| `opened_at` | timestamptz | not null |
| `first_response_at` | timestamptz | null |
| `started_at` | timestamptz | null |
| `resolved_at` | timestamptz | null |
| `closed_at` | timestamptz | null |
| `canceled_at` | timestamptz | null |
| `cancel_reason` | text | null |
| `created_at`, `updated_at` | timestamptz | not null |
| `version` | bigint | not null |

Unique: `(organization_id, number)`.
Índices: `(organization_id, status, priority)`, `(organization_id, assignee_id, status)`, `(organization_id, department_id, status)`, `(organization_id, resolution_due_at) WHERE status IN ('OPEN','IN_PROGRESS','WAITING')` (índice parcial para atrasos), `(organization_id, opened_at)`, `(organization_id, resolved_at)`.

#### `order_sequences`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `organization_id` | uuid | FK → organizations |
| `year` | integer | |
| `last_value` | bigint | not null |

PK composta: `(organization_id, year)`.

Geração do número (atômica, sem `SELECT ... FOR UPDATE` explícito):

```sql
INSERT INTO order_sequences (organization_id, year, last_value)
VALUES (:orgId, :year, 1)
ON CONFLICT (organization_id, year)
DO UPDATE SET last_value = order_sequences.last_value + 1
RETURNING last_value;
```

#### `service_order_comments`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | uuid | PK |
| `organization_id` | uuid | not null, FK → organizations |
| `service_order_id` | uuid | not null, FK → service_orders (on delete restrict) |
| `author_id` | uuid | not null, FK → users |
| `visibility` | varchar(10) | not null, check in (`PUBLIC`,`INTERNAL`) |
| `body` | text | not null |
| `created_at` | timestamptz | not null |
| `edited_at` | timestamptz | null |

Índice: `(service_order_id, created_at)`.

#### `service_order_history`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | bigint | PK identity |
| `organization_id` | uuid | not null |
| `service_order_id` | uuid | not null, FK → service_orders |
| `event_type` | varchar(40) | not null (`CREATED`, `STATUS_CHANGED`, `ASSIGNED`, `UNASSIGNED`, `PRIORITY_CHANGED`, `FIELD_CHANGED`, `COMMENTED`…) |
| `field` | varchar(40) | null |
| `from_value` | varchar(160) | null |
| `to_value` | varchar(160) | null |
| `note` | text | null |
| `actor_id` | uuid | null, FK → users |
| `created_at` | timestamptz | not null |

Índice: `(service_order_id, created_at)`.

#### `audit_logs`

| Coluna | Tipo | Restrições |
| --- | --- | --- |
| `id` | bigint | PK identity |
| `organization_id` | uuid | null (nulo apenas em eventos sem tenant, ex.: falha de login de e-mail desconhecido) |
| `actor_id` | uuid | null |
| `actor_email` | varchar(160) | null (snapshot) |
| `action` | varchar(60) | not null (`ORGANIZATION_CREATED`, `USER_LOGGED_IN`, `LOGIN_FAILED`, `ASSET_UPDATED`, `ORDER_STATUS_CHANGED`, `MEMBER_ROLE_CHANGED`, `INVITATION_CREATED`, …) |
| `entity_type` | varchar(60) | not null |
| `entity_id` | varchar(64) | null |
| `summary` | varchar(255) | null (descrição legível) |
| `before_state` | jsonb | null |
| `after_state` | jsonb | null |
| `ip_address` | varchar(45) | null |
| `user_agent` | varchar(300) | null |
| `correlation_id` | varchar(64) | null |
| `occurred_at` | timestamptz | not null default now() |

Índices: `(organization_id, occurred_at DESC)`, `(organization_id, entity_type, entity_id)`, `(organization_id, actor_id, occurred_at DESC)`, `(organization_id, action)`.

> **Evolução planejada:** particionamento mensal por `occurred_at`, `REVOKE UPDATE, DELETE` para o role da aplicação e retenção configurável (ver [05-seguranca-e-multi-tenancy.md](05-seguranca-e-multi-tenancy.md)).

## 4. Máquina de estados da ordem de serviço

```mermaid
stateDiagram-v2
    [*] --> OPEN : abrir
    OPEN --> IN_PROGRESS : START
    OPEN --> CANCELED : CANCEL
    IN_PROGRESS --> WAITING : WAIT (motivo)
    WAITING --> IN_PROGRESS : RESUME
    IN_PROGRESS --> RESOLVED : RESOLVE (solucao)
    IN_PROGRESS --> CANCELED : CANCEL (motivo)
    WAITING --> CANCELED : CANCEL (motivo)
    RESOLVED --> CLOSED : CLOSE
    RESOLVED --> IN_PROGRESS : REOPEN (motivo)
    CLOSED --> [*]
    CANCELED --> [*]
```

| Ação | Transição | Quem pode executar | Pré-condições e efeitos |
| --- | --- | --- | --- |
| `START` | `OPEN → IN_PROGRESS` | `MANAGER`, `ORG_ADMIN`; `AGENT` apenas se a ordem **não atribuída** e do seu departamento (auto-atribuição) | `assignee` deve estar definido ao final; define `started_at` se nulo; define `first_response_at` se nulo |
| `WAIT` | `IN_PROGRESS → WAITING` | Responsável, `MANAGER`, `ORG_ADMIN` | Exige motivo (nota) |
| `RESUME` | `WAITING → IN_PROGRESS` | Responsável, `MANAGER`, `ORG_ADMIN` | — |
| `RESOLVE` | `IN_PROGRESS → RESOLVED` | Responsável, `MANAGER`, `ORG_ADMIN` | Exige descrição da solução; define `resolved_at`; define `first_response_at` se nulo |
| `CLOSE` | `RESOLVED → CLOSED` | `MANAGER`, `ORG_ADMIN` ou o solicitante da ordem | Define `closed_at` |
| `REOPEN` | `RESOLVED → IN_PROGRESS` | `MANAGER`, `ORG_ADMIN` ou o solicitante da ordem | Exige motivo; limpa `resolved_at` e `closed_at`; prazos de SLA permanecem os originais |
| `CANCEL` | `OPEN`, `IN_PROGRESS`, `WAITING → CANCELED` | `MANAGER`, `ORG_ADMIN`; o solicitante apenas enquanto a ordem está `OPEN` | Exige motivo; define `canceled_at` e `cancel_reason` |

Ações independentes da máquina (enquanto a ordem não estiver `CLOSED`/`CANCELED`):

| Ação | Quem pode | Regras |
| --- | --- | --- |
| `ASSIGN` | `MANAGER`, `ORG_ADMIN` | Novo responsável deve ser membro ativo com papel `AGENT`/`MANAGER`/`ORG_ADMIN`; registra `ASSIGNED` no histórico e auditoria |
| `UNASSIGN` | `MANAGER`, `ORG_ADMIN` | Permitido em `OPEN` e `IN_PROGRESS` (não em `WAITING`) |
| `TRIAGE` (editar tipo, categoria, prioridade, departamento, ativo) | `MANAGER`, `ORG_ADMIN` | Prioridade alterada recalcula `resolution_due_at` a partir de agora com a nova política (RN-10); se a ordem já estava em atraso, o novo prazo pode voltar a ficar no futuro — a mudança fica registrada |
| `EDIT` (título, descrição, categoria) | Solicitante enquanto `OPEN` (apenas os próprios); `MANAGER`, `ORG_ADMIN` sempre | Campos alterados geram histórico e auditoria |
| `COMMENT` | `MANAGER`, `ORG_ADMIN`, `AGENT` (ordens visíveis) | `INTERNAL` apenas para gestão/agentes; solicitante só cria e lê comentários `PUBLIC` |

Implementação: o agregado `ServiceOrder` expõe métodos de transição (`start`, `wait`, `resume`, `resolve`, `close`, `reopen`, `cancel`) que validam estado + ator e retornam/registram os eventos de histórico. Não existe `setStatus`. A tabela de transições é coberta por teste parametrizado (todas as combinações ação × estado).

## 5. Regras de cálculo de SLA

- `first_response_due_at = opened_at + response_minutes`
- `resolution_due_at = opened_at + resolution_minutes`
- Tempos em minutos corridos (UTC). Horário comercial/feriados é evolução pós-MVP (o cálculo ficará atrás de uma interface `SlaCalculator` para permitir nova estratégia).
- **Aderência ao SLA (ordem resolvida):** `resolved_at <= resolution_due_at`.
- **Em atraso (ordem ativa):** `status ∈ {OPEN, IN_PROGRESS, WAITING} AND now() > resolution_due_at`.
- **Reabertura:** mantém `resolution_due_at` original (RN-07).
- **Alteração de prioridade:** recalcula apenas `resolution_due_at = now() + resolution_minutes(nova prioridade)` (RN-10).

## 6. Indicadores e consultas SQL

Todas as consultas são filtradas por `organization_id` e executadas em modo somente leitura (`@Transactional(readOnly = true)` / `JdbcTemplate`). Período padrão do dashboard: últimos 30 dias.

**Pendências por status e prioridade**

```sql
SELECT status, priority, COUNT(*) AS total
FROM service_orders
WHERE organization_id = :orgId
  AND status IN ('OPEN', 'IN_PROGRESS', 'WAITING')
GROUP BY status, priority;
```

**Ordens em atraso**

```sql
SELECT COUNT(*) AS overdue
FROM service_orders
WHERE organization_id = :orgId
  AND status IN ('OPEN', 'IN_PROGRESS', 'WAITING')
  AND resolution_due_at < now();
```

**Tempo médio de primeira resposta (TFR) e de resolução (MTTR)**

```sql
SELECT
  COALESCE(AVG(first_response_at - opened_at) FILTER (WHERE first_response_at IS NOT NULL), INTERVAL '0') AS avg_first_response,
  COALESCE(AVG(resolved_at - opened_at) FILTER (WHERE resolved_at IS NOT NULL), INTERVAL '0') AS avg_resolution,
  COUNT(*) FILTER (WHERE resolved_at IS NOT NULL) AS resolved_total
FROM service_orders
WHERE organization_id = :orgId
  AND opened_at >= :from AND opened_at < :to;
```

**Aderência ao SLA (ordens resolvidas no período)**

```sql
SELECT
  COUNT(*) AS resolved_total,
  COUNT(*) FILTER (WHERE resolved_at <= resolution_due_at) AS within_sla,
  COALESCE(ROUND(100.0 * COUNT(*) FILTER (WHERE resolved_at <= resolution_due_at) / NULLIF(COUNT(*), 0), 1), 0) AS sla_percent
FROM service_orders
WHERE organization_id = :orgId
  AND resolved_at >= :from AND resolved_at < :to;
```

**Tendência (abertas e resolvidas por bucket)**

```sql
WITH opened AS (
  SELECT date_trunc(:granularity, opened_at) AS bucket, COUNT(*) AS opened_count, 0 AS resolved_count
  FROM service_orders
  WHERE organization_id = :orgId AND opened_at >= :from AND opened_at < :to
  GROUP BY 1
), resolved AS (
  SELECT date_trunc(:granularity, resolved_at) AS bucket, 0 AS opened_count, COUNT(*) AS resolved_count
  FROM service_orders
  WHERE organization_id = :orgId AND resolved_at >= :from AND resolved_at < :to
  GROUP BY 1
)
SELECT bucket, SUM(opened_count) AS opened, SUM(resolved_count) AS resolved
FROM (SELECT * FROM opened UNION ALL SELECT * FROM resolved) t
GROUP BY bucket
ORDER BY bucket;
```

`:granularity` é validado em whitelist (`day`, `week`, `month`) antes de interpolar no `date_trunc`.

**Carga por responsável**

```sql
SELECT u.id AS assignee_id, u.name AS assignee_name,
       COUNT(*) AS active_orders,
       COUNT(*) FILTER (WHERE so.resolution_due_at < now()) AS overdue_orders
FROM service_orders so
JOIN users u ON u.id = so.assignee_id
WHERE so.organization_id = :orgId
  AND so.status IN ('OPEN', 'IN_PROGRESS', 'WAITING')
GROUP BY u.id, u.name
ORDER BY active_orders DESC, assignee_name
LIMIT 20;
```

**Top ativos por volume de ordens**

```sql
SELECT a.id AS asset_id, a.code, a.name, COUNT(*) AS orders,
       AVG(so.resolved_at - so.opened_at) FILTER (WHERE so.resolved_at IS NOT NULL) AS avg_resolution
FROM service_orders so
JOIN assets a ON a.id = so.asset_id
WHERE so.organization_id = :orgId
  AND so.asset_id IS NOT NULL
  AND so.opened_at >= :from AND so.opened_at < :to
GROUP BY a.id, a.code, a.name
ORDER BY orders DESC, a.name
LIMIT 10;
```

Todas essas consultas terão teste de integração contra PostgreSQL real (Testcontainers) com massa conhecida e resultado esperado, e serão cacheadas com chaves versionadas ([ADR-0007](adr/0007-dashboard-com-read-models-e-cache.md)).

## 7. Histórico da OS × Auditoria

| Aspecto | `service_order_history` | `audit_logs` |
| --- | --- | --- |
| Propósito | Timeline de negócio da OS | Trilha técnica de todas as escritas relevantes |
| Visível para | Todos que enxergam a ordem | `ORG_ADMIN` e `AUDITOR` |
| Escopo | Apenas ordens de serviço | Todos os recursos (organização, membros, ativos, SLA, convites, login) |
| Conteúdo | Evento, de/para, nota, ator, data | Ação, entidade, estado antes/depois em JSON, IP, user agent, correlation id |
| Alterável | Não (inserção apenas) | Não (inserção apenas) |
