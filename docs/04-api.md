# 04 — API REST

## 1. Convenções

| Tema | Convenção |
| --- | --- |
| Base URL | `{host}/api/v1` |
| Versionamento | Prefixo de versão no caminho (`/v1`); mudanças incompatíveis geram `/v2` |
| Formato | JSON (`application/json; charset=utf-8`); CSV em endpoints de exportação (`text/csv`) |
| Autenticação | `Authorization: Bearer <accessToken>` em todas as rotas, exceto registro, login, refresh e aceite de convite |
| Tenant | Extraído do claim `org` do access token. Não há header de tenant — troca de organização emite novos tokens |
| IDs | UUID em string |
| Datas | ISO-8601 em UTC (`2026-12-26T14:30:00Z`) |
| Nomes de campos | `camelCase`; recursos em `kebab-case` plural |
| Correlation | Header opcional `X-Request-Id` na entrada; sempre retornado na resposta |
| Documentação | OpenAPI 3 gerado por springdoc em `/v3/api-docs` e Swagger UI em `/swagger-ui.html` (perfis local/dev) |

## 2. Formato de erro (RFC 9457 — Problem Details)

```json
{
  "type": "https://opsmanager.dev/problems/validation-error",
  "title": "Erro de validação",
  "status": 400,
  "detail": "Um ou mais campos estão inválidos.",
  "instance": "/api/v1/service-orders",
  "code": "VALIDATION_ERROR",
  "traceId": "0f8fad5b-d9cb-469f-a165-70867728950e",
  "errors": [
    { "field": "title", "message": "não deve estar em branco" },
    { "field": "priority", "message": "deve ser um valor entre LOW, MEDIUM, HIGH, CRITICAL" }
  ]
}
```

| Status | `code` | Quando ocorre |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | DTO ou parâmetro inválido (Bean Validation) |
| 400 | `INVALID_REQUEST_BODY` | Corpo ausente, JSON malformado ou tipo incompatível |
| 400 | `INVALID_TRANSITION` | Transição de estado não permitida |
| 400 | `BUSINESS_RULE_VIOLATION` | Regra de negócio violada (ex.: baixar ativo com OS aberta) |
| 401 | `UNAUTHENTICATED` | Token ausente, inválido ou expirado |
| 401 | `INVALID_CREDENTIALS` | E-mail ou senha incorretos |
| 403 | `ACCESS_DENIED` | Papel sem permissão para a operação |
| 404 | `RESOURCE_NOT_FOUND` | Recurso inexistente **ou de outra organização** |
| 405 | `METHOD_NOT_ALLOWED` | Método HTTP não suportado para o recurso |
| 409 | `CONFLICT` | Unicidade violada (ex.: código de ativo duplicado, e-mail já cadastrado) |
| 422 | `UNPROCESSABLE_ENTITY` | Payload sintaticamente válido, mas semanticamente inválido (ex.: referência a departamento inativo) |
| 423 | `ACCOUNT_LOCKED` | Muitas tentativas de login (rate limit) |
| 429 | `TOO_MANY_REQUESTS` | Limite de requisições excedido |
| 503 | `SERVICE_UNAVAILABLE` | Dependência essencial indisponível (ex.: Redis durante autenticação) |
| 500 | `INTERNAL_ERROR` | Erro inesperado (sem vazar stack trace) |

Implementação: `ProblemDetail` do Spring 6 + `GlobalExceptionHandler` em `shared.presentation.error`. O campo `traceId` corresponde ao `X-Request-Id` da requisição (gerado quando ausente ou inválido). Mensagens em pt-BR para o usuário final.

## 3. Paginação, ordenação e filtros

Requisição: `?page=0&size=20&sort=openedAt,desc&status=OPEN,IN_PROGRESS&q=impressora`

- `page` (0-based, padrão 0), `size` (padrão 20, máximo 100), `sort=campo,direção`.
- Campos de ordenação em **whitelist** por recurso; valores inválidos retornam `400`.
- Resposta paginada:

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

## 4. Autenticação

### 4.1 Fluxo

```mermaid
sequenceDiagram
    autonumber
    participant SPA as Angular
    participant API as API
    participant RD as Redis
    participant DB as PostgreSQL

    SPA->>API: POST /auth/login {email, password}
    API->>DB: busca usuário + memberships ativas
    API->>API: verifica BCrypt + rate limit
    API->>RD: SET auth:refresh:{sha256(token)} {userId, orgId, familyId} EX 7d
    API-->>SPA: 200 {accessToken, refreshToken, user, organizations, activeOrganization}
    SPA->>API: GET /assets (Bearer accessToken)
    Note over SPA: accessToken expira (15 min)
    SPA->>API: POST /auth/refresh {refreshToken}
    API->>RD: valida hash; se já rotacionado → revoga família (reuso)
    API->>RD: remove token antigo e grava novo (rotação)
    API-->>SPA: 200 {accessToken, refreshToken}
```

### 4.2 Claims do access token

| Claim | Descrição |
| --- | --- |
| `iss` | `opsmanager-api` |
| `aud` | `opsmanager-web` |
| `sub` | `userId` |
| `org` | `organizationId` ativa |
| `role` | papel do usuário na organização ativa |
| `name` | nome do usuário (para exibição) |
| `jti` | identificador único do token |
| `iat`, `exp` | emissão e expiração (15 min) |

### 4.3 Endpoints

| Método | Caminho | Descrição | Acesso |
| --- | --- | --- | --- |
| `POST` | `/auth/register` | Cria organização + primeiro `ORG_ADMIN` + políticas de SLA padrão; retorna tokens | Público |
| `POST` | `/auth/login` | Autentica e retorna tokens | Público |
| `POST` | `/auth/refresh` | Rotaciona refresh token e emite novo access token | Público (refresh token válido) |
| `POST` | `/auth/logout` | Revoga o refresh token informado | Autenticado |
| `POST` | `/auth/switch-organization` | Emite novos tokens para outra organização do usuário | Autenticado |
| `GET` | `/auth/me` | Usuário atual, organizações e papel na organização ativa | Autenticado |

`POST /auth/login` — requisição:

```json
{ "email": "ana@empresa.com", "password": "••••••••" }
```

Resposta `200`:

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIs...",
  "refreshToken": "opaque-random-token",
  "expiresIn": 900,
  "user": { "id": "…", "name": "Ana Souza", "email": "ana@empresa.com" },
  "activeOrganization": { "id": "…", "name": "Acme Ltda", "role": "ORG_ADMIN" },
  "organizations": [
    { "id": "…", "name": "Acme Ltda", "role": "ORG_ADMIN" },
    { "id": "…", "name": "Beta SA", "role": "AGENT" }
  ]
}
```

`POST /auth/register` — requisição:

```json
{
  "organizationName": "Acme Ltda",
  "document": "12345678000199",
  "adminName": "Ana Souza",
  "adminEmail": "ana@empresa.com",
  "password": "SenhaForte!2026"
}
```

## 5. Recursos

Legenda de acesso: **ADMIN** = `ORG_ADMIN`; **MGR** = `MANAGER`; **AGENT** = `AGENT`; **REQ** = `REQUESTER`; **AUD** = `AUDITOR`. A coluna "Acesso" indica os papéis mínimos; regras de propriedade são aplicadas adicionalmente.

### 5.1 Organização e configurações

| Método | Caminho | Descrição | Acesso |
| --- | --- | --- | --- |
| `GET` | `/organization` | Dados da organização ativa | Todos autenticados |
| `PATCH` | `/organization` | Atualiza nome, documento e fuso horário | ADMIN |
| `GET` | `/organization/sla-policies` | Lista políticas de SLA por prioridade | Todos autenticados |
| `PUT` | `/organization/sla-policies/{priority}` | Atualiza tempos de resposta e resolução da prioridade | ADMIN, MGR |

```json
{ "responseMinutes": 20, "resolutionMinutes": 300 }
```

### 5.2 Departamentos

| Método | Caminho | Descrição | Acesso |
| --- | --- | --- | --- |
| `GET` | `/departments?active=&q=` | Lista departamentos | Todos autenticados |
| `POST` | `/departments` | Cria departamento `{ "name": "Manutenção" }` | ADMIN, MGR |
| `PATCH` | `/departments/{id}` | Renomeia ou ativa/desativa | ADMIN |
| `DELETE` | `/departments/{id}` | Desativa (soft) — bloqueado se houver membros ou ativos ativos vinculados | ADMIN |

### 5.3 Membros e convites

| Método | Caminho | Descrição | Acesso |
| --- | --- | --- | --- |
| `GET` | `/members?role=&status=&departmentId=&q=` | Lista membros da organização | ADMIN, MGR, AUD |
| `PATCH` | `/members/{id}` | Altera papel, departamento ou status (`ACTIVE`/`DISABLED`) | ADMIN |
| `GET` | `/invitations?status=` | Lista convites (`PENDING`, `ACCEPTED`, `EXPIRED`, `REVOKED`) | ADMIN |
| `POST` | `/invitations` | Cria convite `{ "email", "role", "departmentId" }` e retorna `token` uma única vez | ADMIN |
| `DELETE` | `/invitations/{id}` | Revoga convite pendente | ADMIN |
| `POST` | `/invitations/{token}/accept` | Público: aceita convite `{ "name", "password" }` (cria usuário se o e-mail não existir) | Público |

Regras: papel `ORG_ADMIN` só pode ser atribuído por `ORG_ADMIN`; o último `ORG_ADMIN` ativo não pode ser rebaixado nem desativado; `role` do convite não pode ser `ORG_ADMIN` (novos admins são promovidos por um admin existente).

### 5.4 Usuário atual

| Método | Caminho | Descrição | Acesso |
| --- | --- | --- | --- |
| `GET` | `/users/me` | Perfil do usuário autenticado | Autenticado |
| `PATCH` | `/users/me` | Atualiza nome | Autenticado |
| `POST` | `/users/me/change-password` | `{ "currentPassword", "newPassword" }`; revoga as demais sessões do usuário | Autenticado |

### 5.5 Ativos

| Método | Caminho | Descrição | Acesso |
| --- | --- | --- | --- |
| `GET` | `/assets?q=&type=&status=&criticality=&departmentId=&page=&size=&sort=` | Lista paginada | ADMIN, MGR, AGENT, AUD |
| `POST` | `/assets` | Cadastra ativo | ADMIN, MGR, AGENT |
| `GET` | `/assets/{id}` | Detalhe | ADMIN, MGR, AGENT, AUD |
| `PUT` | `/assets/{id}` | Atualiza dados cadastrais | ADMIN, MGR, AGENT |
| `PATCH` | `/assets/{id}/status` | Altera status `{ "status": "IN_MAINTENANCE" }` | ADMIN, MGR, AGENT |
| `DELETE` | `/assets/{id}` | Baixa lógica (status `RETIRED`) | ADMIN, MGR |
| `GET` | `/assets/{id}/service-orders?page=&size=` | Ordens de serviço vinculadas ao ativo (respeita visibilidade do papel) | ADMIN, MGR, AGENT, AUD |

`POST /assets` — requisição:

```json
{
  "code": "EQ-0001",
  "name": "Compressor Ar 20HP",
  "type": "EQUIPMENT",
  "criticality": "HIGH",
  "serialNumber": "CMP-99881",
  "location": "Galpão A",
  "departmentId": "…",
  "custodianId": "…",
  "acquiredOn": "2024-03-10",
  "warrantyUntil": "2027-03-10",
  "notes": "Revisão anual em março"
}
```

Status e transições do ativo:

| De → Para | Permitido |
| --- | --- |
| `ACTIVE` → `IN_MAINTENANCE`, `INACTIVE`, `RETIRED` | Sim (RETIRED bloqueado com OS ativas) |
| `IN_MAINTENANCE` → `ACTIVE`, `INACTIVE`, `RETIRED` | Sim (RETIRED bloqueado com OS ativas) |
| `INACTIVE` → `ACTIVE`, `RETIRED` | Sim |
| `RETIRED` → qualquer | Não (baixa definitiva) |

### 5.6 Ordens de serviço

| Método | Caminho | Descrição | Acesso |
| --- | --- | --- | --- |
| `POST` | `/service-orders` | Abre solicitação/OS | ADMIN, MGR, AGENT, REQ |
| `GET` | `/service-orders?status=&priority=&type=&assigneeId=&departmentId=&assetId=&requesterId=&overdue=&openedFrom=&openedTo=&q=&page=&size=&sort=` | Lista paginada respeitando a visibilidade | Todos (visibilidade por papel) |
| `GET` | `/service-orders/{id}` | Detalhe com histórico e comentários visíveis | Conforme visibilidade |
| `PATCH` | `/service-orders/{id}` | Edita título, descrição, categoria (regras de propriedade) | Conforme regra |
| `POST` | `/service-orders/{id}/triage` | Triagem: tipo, prioridade, categoria, departamento, ativo | ADMIN, MGR |
| `PUT` | `/service-orders/{id}/assignee` | Atribui responsável `{ "assigneeId": "…" }` | ADMIN, MGR |
| `DELETE` | `/service-orders/{id}/assignee` | Remove responsável | ADMIN, MGR |
| `POST` | `/service-orders/{id}/transitions` | Executa transição `{ "action": "START", "note": null }` | Conforme máquina de estados |
| `GET` | `/service-orders/{id}/history` | Timeline da ordem | Conforme visibilidade |
| `GET` | `/service-orders/{id}/comments` | Comentários visíveis ao ator | Conforme visibilidade |
| `POST` | `/service-orders/{id}/comments` | Comenta `{ "body": "…", "visibility": "PUBLIC" }` | Conforme visibilidade |

`POST /service-orders` — requisição:

```json
{
  "title": "Compressor não liga",
  "description": "Após queda de energia o compressor não parte.",
  "type": "INCIDENT",
  "priority": "HIGH",
  "category": "Elétrica",
  "assetId": "…",
  "departmentId": "…"
}
```

Regras de criação:

- `REQUESTER`: `type` é forçado para `REQUEST`; prioridade sugerida opcional (padrão `MEDIUM`); `origin = REQUESTER`; `requester = ator`.
- `MANAGER`/`ADMIN`: qualquer tipo; `origin = MANAGER`/`ADMIN`.
- `AGENT`: apenas tipo `INCIDENT` ou `REQUEST`; `origin = AGENT` (pode abrir e já iniciar a ordem).
- A OS nasce `OPEN`, sem responsável (o agente que abre pode se auto-atribuir via `START`).
- `departmentId` padrão: departamento do solicitante, quando não informado.

`POST /service-orders/{id}/transitions` — corpo e resposta:

```json
{ "action": "RESOLVE", "note": "Substituído o relé de partida e testado por 30 minutos." }
```

```json
{
  "id": "…",
  "number": "OS-2026-000042",
  "status": "RESOLVED",
  "assignee": { "id": "…", "name": "Bruno Lima" },
  "openedAt": "2026-12-26T11:00:00Z",
  "firstResponseDueAt": "2026-12-26T11:30:00Z",
  "resolutionDueAt": "2026-12-26T19:00:00Z",
  "firstResponseAt": "2026-12-26T11:10:00Z",
  "startedAt": "2026-12-26T11:10:00Z",
  "resolvedAt": "2026-12-26T15:42:00Z",
  "closedAt": null,
  "slaBreached": false,
  "overdue": false
}
```

Valores de `action`: `START`, `WAIT`, `RESUME`, `RESOLVE`, `CLOSE`, `REOPEN`, `CANCEL`. `note` é obrigatório para `WAIT`, `RESOLVE`, `REOPEN` e `CANCEL`.

**Visibilidade das ordens por papel**

| Papel | Ordens visíveis |
| --- | --- |
| `ORG_ADMIN`, `MANAGER`, `AUDITOR` | Todas da organização |
| `AGENT` | Atribuídas a si **ou** do seu departamento |
| `REQUESTER` | Apenas as que abriu |

Ordem fora da visibilidade responde `404`.

### 5.7 Dashboards e relatórios

| Método | Caminho | Descrição | Acesso |
| --- | --- | --- | --- |
| `GET` | `/dashboards/overview?from=&to=` | Pendências por status/prioridade, em atraso, TFR, MTTR, aderência ao SLA | ADMIN, MGR, AGENT, AUD |
| `GET` | `/dashboards/trends?from=&to=&granularity=day\|week\|month` | Abertas × resolvidas e aderência por bucket | ADMIN, MGR, AGENT, AUD |
| `GET` | `/dashboards/workload` | Carga ativa e atrasos por responsável | ADMIN, MGR, AGENT, AUD |
| `GET` | `/dashboards/assets?from=&to=` | Top ativos por volume de ordens e tempo médio de resolução | ADMIN, MGR, AGENT, AUD |
| `GET` | `/reports/service-orders/export?format=csv&<filtros de /service-orders>` | Exporta CSV com os mesmos filtros e visibilidade | ADMIN, MGR, AUD |

`GET /dashboards/overview` — resposta (exemplo):

```json
{
  "period": { "from": "2026-11-26", "to": "2026-12-26" },
  "pending": {
    "total": 57,
    "byStatus": { "OPEN": 18, "IN_PROGRESS": 27, "WAITING": 12 },
    "byPriority": { "CRITICAL": 3, "HIGH": 14, "MEDIUM": 22, "LOW": 18 }
  },
  "overdue": 6,
  "firstResponseAvgMinutes": 42.5,
  "resolutionAvgMinutes": 530.0,
  "resolvedInPeriod": 143,
  "slaCompliancePercent": 91.6,
  "generatedAt": "2026-12-26T16:00:00Z",
  "cacheHit": false
}
```

Padrões: `from` padrão = hoje − 30 dias; `to` padrão = agora; intervalo máximo de 366 dias. Exportação CSV usa `Content-Disposition: attachment; filename="ordens-servico-2026-12-26.csv"` e escaping correto (RFC 4180).

### 5.8 Auditoria

| Método | Caminho | Descrição | Acesso |
| --- | --- | --- | --- |
| `GET` | `/audit-logs?actorId=&action=&entityType=&entityId=&from=&to=&page=&size=` | Consulta paginada (mais recentes primeiro) | ADMIN, AUD |
| `GET` | `/audit-logs/{id}` | Detalhe com `beforeState` e `afterState` | ADMIN, AUD |

Regras: nunca retornam segredos (senhas, tokens); `beforeState`/`afterState` são sanitizados na gravação (allowlist de campos por tipo de entidade).

## 6. Códigos de resposta por operação

| Operação | Sucesso | Erros comuns |
| --- | --- | --- |
| Criação (`POST` de recurso) | `201 Created` + `Location` | `400`, `401`, `403`, `409`, `422` |
| Consulta / listagem | `200 OK` | `400` (filtro inválido), `401`, `404` |
| Atualização (`PATCH`/`PUT`) | `200 OK` | `400`, `403`, `404`, `409`, `422` |
| Remoção / baixa / revogação | `204 No Content` | `403`, `404`, `409` |
| Transição inválida | — | `400 INVALID_TRANSITION` com `detail` explicando o estado atual e as ações possíveis |
| Rate limit de login | — | `423 ACCOUNT_LOCKED` com tempo restante em `detail` |

## 7. OpenAPI e contrato

- Anotações springdoc nos controllers e DTOs; documentação publicada em `/swagger-ui.html`.
- O JSON OpenAPI gerado (`/v3/api-docs`) é o contrato de referência para o frontend.
- Testes de contrato garantem que os endpoints documentados existem e que os DTOs de resposta correspondem ao schema (validação no CI da Fase 0/1).
