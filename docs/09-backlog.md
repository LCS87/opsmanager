# 09 — Backlog

## 1. Como o backlog é organizado

- **Épicos** agrupam histórias por área; cada épico corresponde a um marco (milestone) do GitHub.
- **Histórias** têm identificador (`FND-01`, `AUTH-02`, …) usado em branches, commits e PRs.
- **Estimativas** em story points (Fibonacci: 1, 2, 3, 5, 8) representam esforço relativo de um dev solo, já incluindo testes e documentação.
- **Quadro (GitHub Projects):** `Backlog → Ready → In Progress → In Review → Done`. Uma história só entra em `Ready` quando atende ao Definition of Ready ([CONTRIBUTING](../CONTRIBUTING.md)).
- **Labels:** `type: feature|bug|docs|chore|test`, `area: backend|frontend|infra|security`, `priority: p0..p3`, `size: xs|s|m|l`.
- **Milestones:** `M0 Fundação`, `M1 Identidade & Acesso`, `M2 Ativos`, `M3 Ordens de Serviço`, `M4 Dashboards & Auditoria`, `M5 Hardening & Entrega`, `v1.0.0`.

## 2. Épico E0 — Fundação e DevOps (M0)

| ID | História | Critérios de aceite (resumo) | Est. |
| --- | --- | --- | :---: |
| FND-01 | Scaffold do backend Spring Boot 3.5 | Projeto Maven com wrapper, Java 21, starters (web, security, data-jpa, validation, actuator, cache, data-redis, flyway, postgresql), springdoc, perfis `local`/`test`/`docker`/`prod`; aplicação sobe e `/actuator/health` responde | 3 |
| FND-02 | Scaffold do frontend Angular 22 | Projeto com standalone, zoneless, signals, Angular Material, ESLint + Prettier, Vitest, proxy `/api` → `http://localhost:8080`, build de produção funcionando | 3 |
| FND-03 | Infraestrutura local com Docker Compose | Serviços PostgreSQL 17 e Redis 7.4 com healthchecks, volumes nomeados e variáveis vindas do `.env`; `docker compose config` válido; `.env.example` documentado | 2 |
| FND-04 | Flyway baseline e convenções de migração | Migração inicial aplicada em PostgreSQL real via Testcontainers; `ddl-auto=validate`; convenções de nomes documentadas | 3 |
| FND-05 | Erros padronizados, correlation id e OpenAPI | `ProblemDetail` (RFC 9457) com `code`/`traceId`/`errors`; filtro de `X-Request-Id` com MDC; Swagger UI em `local`; teste de controller cobrindo 400/404/500 | 3 |
| FND-06 | CI de backend e frontend | Workflows com path filters, cache, `mvnw verify` com Testcontainers e `npm ci && lint && test && build`; artefatos de cobertura e build; branch protection na `main` | 3 |
| FND-07 | Regras arquiteturais e cobertura | Testes ArchUnit para R1–R7; JaCoCo com gate de 80% em domínio/aplicação; Spotless configurado; falha de regra quebra o build | 3 |
| FND-08 | Imagens Docker e perfil `full` | Dockerfiles multi-stage (backend com layered jar e usuário não-root; frontend com nginx e fallback de SPA); `docker compose --profile full up` sobe a stack e a UI acessa a API | 3 |

**Total E0: 23 pontos.**

**Status (2026-12-26):** ✅ concluído — FND-01 a FND-08 implementados na Fase 0.

## 3. Épico E1 — Identidade, Organizações e Acesso (M1)

| ID | História | Critérios de aceite (resumo) | Est. |
| --- | --- | --- | :---: |
| AUTH-01 | Cadastro de organização e primeiro administrador | `POST /auth/register` cria organização (slug único), usuário, membership `ORG_ADMIN` e as 4 políticas de SLA padrão em uma transação; e-mail duplicado retorna `409`; senha validada pela política; evento `USER_REGISTERED` auditado | 5 |
| AUTH-02 | Login com JWT e refresh token rotativo | Credenciais válidas retornam access token (15 min, claims definidas) e refresh opaco (7 dias, hash no Redis); credenciais inválidas retornam `401` genérico; refresh rotaciona o token; usuário/membership desativados não autenticam | 5 |
| AUTH-03 | Logout e detecção de reuso de refresh | Logout revoga a família de tokens; reutilizar token já rotacionado revoga toda a família e audita `REFRESH_TOKEN_REUSE_DETECTED`; testes de integração com Redis real | 3 |
| AUTH-04 | Troca de organização e `/auth/me` | `switch-organization` só aceita organização em que o usuário tem membership ativa, emite novo par de tokens e revoga o refresh anterior; `/auth/me` retorna usuário, organização ativa e lista de organizações | 3 |
| AUTH-05 | Rate limit de login e política de senha | 5 falhas por e-mail bloqueiam por 15 min (`423`); 20 falhas por IP bloqueiam (`429`); sucesso zera contador; política de senha aplicada em cadastro, convite e troca | 3 |
| SEC-01 | RBAC com permissões por papel | Autoridades derivadas do papel conforme matriz do doc 05; `@PreAuthorize` nos casos de uso; teste parametrizado de matriz endpoint × papel | 5 |
| SEC-02 | Isolamento multi-tenant | `TenantContext` + `JwtAuthenticationFilter` + `@TenantId` nas entidades; `CurrentTenantIdentifierResolver`; recurso de outro tenant retorna `404`; testes com duas organizações para leitura, lista, escrita e cache | 5 |
| ORG-01 | Configurações da organização | `GET`/`PATCH /organization` (nome, documento, fuso) com validação; somente `ORG_ADMIN` altera; auditoria com antes/depois | 2 |
| ORG-02 | Departamentos | CRUD com desativação soft; nome único por organização (`409`); desativação bloqueada com membros ou ativos ativos vinculados; listagem disponível a todos autenticados | 3 |
| ORG-03 | Gestão de membros | Listagem paginada com filtros; alteração de papel/departamento e ativação/desativação; `ORG_ADMIN` só é concedido por `ORG_ADMIN`; último admin protegido; desativação revoga sessões; auditoria | 5 |
| ORG-04 | Convites de membros | Criar convite (token aleatório exibido uma única vez, hash persistido, validade 72 h); listar com status derivado; revogar; aceite público cria usuário se necessário e membership, respeitando e-mail do convite; convite expirado/revogado/aceito retorna erro claro | 5 |
| USR-01 | Perfil e troca de senha | `GET`/`PATCH /users/me`; troca de senha exige senha atual, aplica política e revoga as demais sessões; auditoria | 3 |
| AUD-01 | Auditoria base | `AuditPublisher` + listener `BEFORE_COMMIT` gravando na mesma transação; sanitização por allowlist; consulta paginada com filtros e detalhe (restrita a `ORG_ADMIN`/`AUDITOR`); rollback da operação não deixa log órfão | 5 |
| FE-01 | Shell autenticado do Angular | Layout com sidenav por papel, topbar com seletor de organização e menu do usuário; `authGuard`, `roleGuard`, `authInterceptor` (Bearer + refresh em 401) e `errorInterceptor` (ProblemDetail → toast); tema Material; rotas lazy | 5 |
| FE-02 | Telas públicas de autenticação | Login, cadastro de organização e aceite de convite com validação reativa, mensagens de erro do backend, estados de carregamento e redirecionamento pós-login | 5 |
| FE-03 | Telas de administração | Membros (tabela, edição de papel/departamento, ativar/desativar), convites (criar com link copiável, revogar), departamentos, configurações e políticas de SLA | 5 |

**Total E1: 67 pontos.**

## 4. Épico E2 — Gestão de Ativos (M2)

| ID | História | Critérios de aceite (resumo) | Est. |
| --- | --- | --- | :---: |
| AST-01 | CRUD de ativos | Criar, detalhar, atualizar ativo com os campos do doc 03; código único por organização e série única quando informada (`409`); departamento e responsável devem pertencer à organização; somente `ORG_ADMIN`, `MANAGER`, `AGENT` escrevem | 5 |
| AST-02 | Listagem de ativos com filtros | Busca textual (código, nome, série, localização), filtros por tipo, status, criticidade e departamento; paginação e ordenação com whitelist; `size` máximo 100 | 3 |
| AST-03 | Ciclo de vida do ativo | Transições conforme tabela do doc 04; `RETIRED` é definitivo; baixa bloqueada com OS em `OPEN`/`IN_PROGRESS`/`WAITING` (`409` com mensagem); histórico auditado | 3 |
| AST-04 | Telas de ativos no Angular | Listagem com filtros e paginação, formulário de criação/edição, detalhe com status, responsável e ordens vinculadas; feedback de erro/sucesso | 5 |
| AST-05 | Testes de integração de ativos | Isolamento entre tenants, unicidade, RBAC, transições persistidas e bloqueio de baixa com OS aberta | 2 |

**Total E2: 18 pontos.**

## 5. Épico E3 — Solicitações e Ordens de Serviço (M3)

| ID | História | Critérios de aceite (resumo) | Est. |
| --- | --- | --- | :---: |
| OS-01 | Abertura de solicitação/ordem | `POST /service-orders` cria a OS em `OPEN` com origin conforme papel, número `OS-{ano}-{seq}` único (teste concorrente), prazos de SLA calculados e entrada `CREATED` no histórico; requester tem tipo forçado para `REQUEST` | 5 |
| OS-02 | Máquina de estados no domínio | Agregado com ações `start`, `wait`, `resume`, `resolve`, `close`, `reopen`, `cancel`; validações de estado, ator e pré-condições (notas obrigatórias); efeitos em timestamps e histórico; teste parametrizado da matriz completa `ação × estado × ator` | 8 |
| OS-03 | Triagem e edição | `PATCH` (título, descrição, categoria: solicitante só enquanto `OPEN` e só as próprias) e `POST /triage` (tipo, prioridade, categoria, departamento, ativo) restrito a gestão; mudança de prioridade recalcula `resolution_due_at` e registra no histórico e auditoria | 5 |
| OS-04 | Atribuição de responsável | `PUT`/`DELETE /assignee` restritos a gestão; responsável deve ser membro ativo com papel `AGENT`/`MANAGER`/`ORG_ADMIN`; `UNASSIGN` bloqueado em `WAITING`; histórico `ASSIGNED`/`UNASSIGNED` e auditoria | 3 |
| OS-05 | Comentários | Comentários `PUBLIC` e `INTERNAL`; solicitante só cria/lê `PUBLIC`; ordens terminais não aceitam comentários; edição registra `edited_at`; entrada `COMMENTED` no histórico (sem duplicar o conteúdo na auditoria) | 3 |
| OS-06 | Timeline da ordem | `GET /{id}/history` retorna eventos em ordem cronológica com ator, tipo, de/para e nota; paginado quando necessário | 2 |
| OS-07 | SLA: cálculo e sinalização | `SlaCalculator` como estratégia; prazos na abertura; `slaBreached` e `overdue` derivados corretamente em respostas e filtros; testes de unidade para todas as prioridades e cenários de reabertura/mudança de prioridade | 5 |
| OS-08 | Visibilidade, filtros e paginação de ordens | Listagem aplica escopo por papel (tabela do doc 04); filtros por status, prioridade, tipo, responsável, departamento, ativo, solicitante, atraso e período; busca textual; ordenação com whitelist; ordens fora da visibilidade retornam `404` | 5 |
| OS-09 | Telas de ordens no Angular | Lista (tabela e alternância para kanban por status) com filtros; formulário de abertura de solicitação; detalhe com dados, prazos, timeline, comentários, ações de transição permitidas ao papel, atribuição e triagem | 8 |
| OS-10 | Testes de integração de ordens | Persistência e transições, RBAC e propriedade, isolamento entre tenants, concorrência de numeração, histórico e auditoria em cada operação de escrita | 5 |

**Total E3: 49 pontos.**

## 6. Épico E4 — Dashboards, Relatórios e Auditoria (M4)

| ID | História | Critérios de aceite (resumo) | Est. |
| --- | --- | --- | :---: |
| DASH-01 | Consultas de indicadores | Implementar as consultas do doc 03 (overview, tendências, carga, top ativos) com `NamedParameterJdbcTemplate`, `:orgId` sempre do `TenantContext`; testes de integração com massa conhecida; `granularity` em whitelist | 8 |
| DASH-02 | Cache Redis versionado | Cache-aside com chaves `dash:{orgId}:v{version}:…`; TTL por métrica; mutações em ordens incrementam a versão; indisponibilidade do Redis faz fallback ao banco sem erro; testes de hit, miss, invalidação e fallback | 5 |
| DASH-03 | Endpoints de dashboard | `GET` de overview, trends, workload e assets com validação de período (máx. 366 dias, padrão 30 dias); resposta documentada no OpenAPI; RBAC conforme matriz | 3 |
| REP-01 | Exportação CSV de ordens | `GET /reports/service-orders/export?format=csv` com os mesmos filtros e visibilidade da listagem; escaping RFC 4180; cabeçalhos em pt-BR; `Content-Disposition`; auditoria `ORDER_EXPORTED`; stream sem carregar tudo em memória | 3 |
| AUD-02 | Consulta de auditoria completa | Filtros por ator, ação, tipo/ID de entidade e período; paginação; detalhe com `beforeState`/`afterState`; teste garantindo que não há segredo nos estados; nenhum endpoint de alteração/exclusão | 3 |
| FE-DASH-01 | Dashboard no Angular | Cards de pendências, atraso, TFR, MTTR e aderência; gráficos de tendência, carga e top ativos; filtro de período; estados de carregamento, erro e vazio; acessível por teclado | 8 |
| FE-AUD-01 | Tela de auditoria no Angular | Tabela paginada com filtros, modal de detalhe com diff antes/depois legível; acesso restrito a `ORG_ADMIN`/`AUDITOR` | 3 |
| FE-REP-01 | Exportação pela interface | Ação "Exportar CSV" na lista de ordens com os filtros atuais, respeitando papéis autorizados e feedback de erro | 2 |

**Total E4: 35 pontos.**

## 7. Épico E5 — Hardening, Qualidade e Entrega (M5)

| ID | História | Critérios de aceite (resumo) | Est. |
| --- | --- | --- | :---: |
| QUA-01 | E2E Playwright dos fluxos críticos | Os 6 fluxos do doc 06 automatizados; job no CI sobe a stack via Compose e executa Playwright; relatório e trace publicados em falha | 8 |
| QUA-02 | Testes de performance com k6 | Cenários e thresholds do doc 06 executados contra a stack local; resultados registrados em `docs/performance.md` | 3 |
| QUA-03 | Observabilidade | Métricas de negócio via Micrometer (ordens criadas/resolvidas, aderência); logs JSON com MDC em `prod`; liveness/readiness separados; endpoint Prometheus restrito | 3 |
| QUA-04 | Revisão de segurança e dependências | Checklist OWASP/ASVS-lite revisado; Dependabot ativo; Trivy nas imagens sem `HIGH`/`CRITICAL` corrigíveis; headers e CORS revisados em `prod`; correções documentadas | 3 |
| QUA-05 | Seed de demonstração | Perfil `demo` cria organização fictícia com usuários de cada papel, ativos e ~200 ordens em estados e datas variados; idempotente; apenas em perfil autorizado | 3 |
| QUA-06 | Deploy do ambiente de demonstração | Stack publicada (frontend + backend + PostgreSQL + Redis) com HTTPS; smoke test automatizado pós-deploy; credenciais de demo no README | 5 |
| QUA-07 | README e documentação finais | README com link da demo, screenshots/GIFs, diagramas atualizados, resultados de testes/performance, e docs revisados sem placeholders | 3 |
| QUA-08 | Release v1.0.0 | Imagens publicadas no GHCR, tag anotada `v1.0.0`, GitHub Release com notas geradas dos commits e pacote de evidências | 2 |

**Total E5: 30 pontos.**

## 8. Resumo por épico

| Épico | Marco | Histórias | Pontos |
| --- | --- | ---: | ---: |
| E0 — Fundação e DevOps | M0 | 8 | 23 |
| E1 — Identidade, Organizações e Acesso | M1 | 16 | 67 |
| E2 — Gestão de Ativos | M2 | 5 | 18 |
| E3 — Solicitações e Ordens de Serviço | M3 | 10 | 49 |
| E4 — Dashboards, Relatórios e Auditoria | M4 | 8 | 35 |
| E5 — Hardening, Qualidade e Entrega | M5 | 8 | 30 |
| **Total** | | **55** | **222** |

## 9. Backlog futuro

Itens fora do MVP, sem estimativa, priorizados após a `v1.0.0` conforme feedback:

| Área | Item |
| --- | --- |
| Notificações | E-mail transacional (convite, atribuição, prazo próximo, violação de SLA), notificações in-app e webhooks |
| Conta | Recuperação de senha por e-mail, MFA (TOTP), login social/SSO (OIDC/SAML) |
| SLA | Horário comercial configurável com calendário de feriados; pausa do relógio em `WAITING` |
| Ordens | Anexos (S3/MinIO), sub-tarefas/checklists, ordens recorrentes (manutenção preventiva), vínculo entre ordens |
| Relatórios | Exportação XLSX/PDF, relatórios agendados por e-mail, comparativo entre períodos |
| Ativos | Importação CSV, QR Code/etiquetas, depreciação |
| Segurança | Row Level Security no PostgreSQL, particionamento e retenção de `audit_logs`, MFA, alertas de anomalia |
| Plataforma | Faturamento/assinaturas, multi-idioma (en/es), aplicativo mobile, API pública com chaves, triagem assistida por IA |
| DevOps | Infra como código (Terraform), ambientes de staging, canary/blue-green no deploy |
