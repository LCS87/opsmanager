# 08 — Roadmap

## 1. Visão geral

O roadmap é organizado em **6 fases (M0 a M5)**, cada uma com um entregável demonstrável de ponta a ponta. A partir da Fase 1, cada fase entrega backend + frontend + testes da fatia correspondente, evitando um "big bang" de frontend no final.

```mermaid
flowchart LR
    F0["M0 · Fundação<br/>e DevOps"] --> F1["M1 · Identidade,<br/>Organizações e Acesso"]
    F1 --> F2["M2 · Gestão<br/>de Ativos"]
    F2 --> F3["M3 · Solicitações e<br/>Ordens de Serviço"]
    F3 --> F4["M4 · Dashboards,<br/>Relatórios e Auditoria"]
    F4 --> F5["M5 · Hardening<br/>e Entrega v1.0.0"]
```

**Dimensionamento:** 222 story points no total (ver [09-backlog.md](09-backlog.md)). Com velocidade planejada de 12 pontos por semana em meio período, estima-se **18 a 20 semanas**; em dedicação integral, ~10 semanas. São estimativas de planejamento, reavaliadas ao final de cada fase.

## 2. Fases

### M0 — Fundação e DevOps

**Objetivo:** repositório pronto para desenvolver com qualidade e reprodutibilidade.

**Status:** ✅ concluída em 2026-12-26 (FND-01 a FND-08).

| Frente | Entregáveis |
| --- | --- |
| Backend | Scaffold Spring Boot 3.5 (Java 21, Maven wrapper, perfis), Actuator, springdoc, `GlobalExceptionHandler` (ProblemDetail), `CorrelationIdFilter`, Flyway baseline, ArchUnit + JaCoCo + Spotless |
| Frontend | Scaffold Angular 22 (standalone, zoneless, Material, ESLint/Prettier, Vitest, proxy `/api` e `/actuator`) |
| Infra | `docker-compose.yml` (PostgreSQL 17 + Redis 7.4 com healthchecks), `.env.example`, Dockerfiles multi-stage, perfil `full` |
| CI/CD | `backend-ci.yml` e `frontend-ci.yml` verdes, cache, artefatos, Dependabot, branch protection, templates de issue/PR |

**Critérios de saída**

- `docker compose up -d postgres redis` sobe a infraestrutura saudável.
- `./mvnw verify` e `npm run format:check && npm run lint && npm run test:ci && npm run build` verdes localmente e no CI.
- Aplicação sobe, `/actuator/health` retorna `UP` com DB e Redis, e `/swagger-ui.html` abre no perfil local.
- ArchUnit e gate de cobertura configurados (mesmo que com o conjunto inicial mínimo de testes).

**Estimativa:** ~23 pontos · 2 semanas.

---

### M1 — Identidade, Organizações e Acesso

**Objetivo:** uma empresa consegue se cadastrar, autenticar, convidar membros e operar com papéis e isolamento entre tenants.

| Frente | Entregáveis |
| --- | --- |
| Backend | Registro de organização + admin, login JWT, refresh rotativo com detecção de reuso no Redis, logout, switch-organization, `/auth/me`, rate limit de login, RBAC, `TenantContext` + Hibernate `@TenantId`, configurações da organização, departamentos, membros, convites, perfil/senha, auditoria base + consulta paginada |
| Frontend | Shell autenticado (layout, sidenav por papel, seletor de organização), guards e interceptors, telas de login/cadastro/aceite de convite, telas de administração (membros, convites, departamentos, configurações, SLA) |
| Testes | Autenticação (rotação, reuso, rate limit), RBAC (matriz endpoint × papel), isolamento entre duas organizações, regra do último admin, auditoria na transação |

**Critérios de saída**

- Fluxo: cadastrar empresa → convidar gestor → aceitar convite → login → trocar de organização funciona pela UI.
- Nenhum endpoint multi-tenant acessível sem token ou com token de outra organização.
- Auditoria registra login, convites, mudanças de papel e configurações.

**Estimativa:** ~67 pontos · 5 a 6 semanas.

### M2 — Gestão de Ativos

**Objetivo:** CRUD completo de ativos com ciclo de vida, filtros e telas. Os ativos são equipamentos/recursos pertencentes a uma organização, com código e série únicos, status (ACTIVE/IN_MAINTENANCE/INACTIVE/RETIRED) e SLA associado.

| Frente | Entregáveis |
| --- | --- |
| Backend | CRUD de ativos (criar, detalhar, atualizar, excluir/baixar); unicidade de código e série por organização; transições de status (ATIVE → IN_MAINTENANCE → INACTIVE → RETIRED); baixa bloqueada com OS em OPEN/IN_PROGRESS/WAITING (`409`); filtros, paginação e ordenação; endpoint de ordens por ativo; RBAC (ORG_ADMIN/MANAGER/AGENT escrevem) |
| Frontend | Listagem com busca e filtros (status, busca textual, tipo, criticidade, departamento); formulário de criação/edição com validação; detalhe com status, responsável e ordens vinculadas; feedback de erro/sucesso; paginação e ordenação |
| Testes | Regras de ciclo de vida (unidade), unicidade e isolamento (integração), RBAC, transições persistidas e bloqueio de baixa com OS aberta |

**Critérios de saída**

- Gestor cadastra ativo com código e série únicos; agente altera status para manutenção; admin tenta baixar ativo com OS aberta e recebe `409` com mensagem clara.
- Listagem responde aos filtros e à paginação com testes de integração.

**Estimativa:** ~18 pontos · 1,5 semana.

---

### M3 — Solicitações e Ordens de Serviço

**Objetivo:** CRUD completo de ativos com ciclo de vida, filtros e telas.

| Frente | Entregáveis |
| --- | --- |
| Backend | CRUD de ativos, unicidade de código/série por organização, transições de status, baixa bloqueada com OS ativas, filtros/paginação/ordenação, endpoint de ordens por ativo |
| Frontend | Listagem com busca e filtros, formulário de criação/edição, detalhe com status e ordens vinculadas |
| Testes | Regras de ciclo de vida (unidade), unicidade e isolamento (integração), RBAC |

**Critérios de saída**

- Gestor cadastra ativo, agente altera status para manutenção, admin tenta baixar ativo com OS aberta e recebe `409/400` com mensagem clara.
- Listagem responde aos filtros e à paginação com testes de integração.

**Estimativa:** ~18 pontos · 1,5 semana.

---

### M3 — Solicitações e Ordens de Serviço

**Objetivo:** o coração da operação: abrir, triar, atribuir, atender, resolver, fechar/reabrir e cancelar com histórico e SLA.

| Frente | Entregáveis |
| --- | --- |
| Domínio | Agregado `ServiceOrder` com máquina de estados, `SlaCalculator`, regras de propriedade, eventos de histórico |
| Backend | Abertura de solicitação/OS com numeração concorrente, triagem, atribuição, transições, comentários públicos/internos, timeline, prazos de SLA e flags de atraso/violação, listagens com visibilidade por papel e filtros |
| Frontend | Lista/kanban de ordens com filtros, formulário de abertura de solicitação, detalhe com timeline, ações de transição, atribuição e comentários |
| Testes | Matriz completa `ação × estado × ator`, SLA, concorrência de numeração, visibilidade por papel, isolamento entre tenants |

**Critérios de saída**

- Fluxo completo pela UI: solicitante abre → gestor tria e atribui → agente inicia, comenta e resolve → solicitante fecha.
- Números de OS únicos sob concorrência.
- Prazos de SLA calculados e exibidos; mudança de prioridade registrada no histórico e na auditoria.

**Estimativa:** ~49 pontos · 4 semanas.

**Status: ✅ concluída** — módulo serviceorders implementado no backend com Domain Driven Design, máquina de estados com regras de propriedade por papel, controlador REST completo e testes de integração passando. Início da fase M4 (Dashboards, Relatórios e Auditoria).

### M4 — Dashboards, Relatórios e Auditoria

**Objetivo:** transformar os dados operacionais em indicadores confiáveis, exportação e trilha de auditoria consultável.

| Frente | Entregáveis |
| --- | --- |
| Backend | Consultas SQL de indicadores (overview, tendências, carga, top ativos), cache Redis com chaves versionadas e fallback, endpoints de dashboard, exportação CSV, consulta de auditoria com filtros e detalhe, garantias append-only |
| Frontend | Dashboard com cards, gráficos e filtro de período; tela de auditoria com filtros e modal de detalhe (diff antes/depois); exportação CSV na lista de ordens |
| Testes | Consultas com massa conhecida, cache hit/miss/invalidação/fallback, CSV (escaping, filtros, visibilidade), auditoria |

**Critérios de saída**

- Dashboard da UI reflete exatamente uma massa de teste conhecida (incluindo TFR, MTTR e aderência ao SLA).
- Mutação em ordem invalida o cache (versão incrementada) e o próximo dashboard reflete o novo estado.
- Exportação CSV respeita filtros e papel do usuário.
- Administrador e auditor consultam alterações com estado anterior e posterior.

**Estimativa:** ~35 pontos · 3 semanas.

---

### M5 — Hardening, Qualidade e Entrega

**Objetivo:** transformar os dados operacionais em indicadores confiáveis, exportação e trilha de auditoria consultável.

| Frente | Entregáveis |
| --- | --- |
| Backend | Consultas SQL de indicadores (overview, tendências, carga, top ativos), cache Redis com chaves versionadas e fallback, endpoints de dashboard, exportação CSV, consulta de auditoria com filtros e detalhe, garantias append-only |
| Frontend | Dashboard com cards, gráficos e filtro de período; tela de auditoria com filtros e modal de detalhe (diff antes/depois); exportação CSV na lista de ordens |
| Testes | Consultas com massa conhecida, cache hit/miss/invalidação/fallback, CSV (escaping, filtros, visibilidade), auditoria |

**Critérios de saída**

- Dashboard da UI reflete exatamente uma massa de teste conhecida (incluindo TFR, MTTR e aderência ao SLA).
- Mutação em ordem invalida o cache (versão incrementada) e o próximo dashboard reflete o novo estado.
- Exportação CSV respeita filtros e papel do usuário.
- Administrador e auditor consultam alterações com estado anterior e posterior.

**Estimativa:** ~35 pontos · 3 semanas.

---

### M5 — Hardening, Qualidade e Entrega

**Objetivo:** elevar o projeto ao nível de portfólio: E2E, performance, segurança, observabilidade, deploy de demonstração e release.

| Frente | Entregáveis |
| --- | --- |
| Qualidade | E2E Playwright dos fluxos críticos com job no CI; testes k6 com resultados registrados |
| Segurança | Revisão do checklist OWASP, Dependabot, Trivy nas imagens, revisão de headers/CORS/rate limits |
| Observabilidade | Métricas de negócio (Micrometer), logs JSON, health checks de liveness/readiness |
| Entrega | Seed de demonstração, deploy do ambiente demo com smoke test, README final com screenshots/GIFs e resultados, imagens no GHCR, release `v1.0.0` |

**Critérios de saída**

- Pipeline completo verde (backend, frontend, E2E) e imagens publicadas no GHCR.
- URL pública de demonstração funcionando com dados fictícios.
- README com link da demo, credenciais de demonstração, arquitetura atualizada, resultados de performance e cobertura.
- Tag `v1.0.0` com notas de release.

**Estimativa:** ~30 pontos · 2,5 semanas.

## 3. Resumo

| Marco | Fase | Pontos | Duração estimada (meio período) | Entregável-chave |
| --- | --- | ---: | --- | --- |
| M0 | Fundação e DevOps | 23 | 2 semanas | CI verde + infra local |
| M1 | Identidade, organizações e acesso | 67 | 5,5 semanas | Multi-tenancy e RBAC funcionando |
| M2 | Gestão de ativos | 18 | 1,5 semana | CRUD de ativos |
| M3 | Solicitações e ordens de serviço | 49 | 4 semanas | Ciclo completo da OS com SLA |
| M4 | Dashboards, relatórios e auditoria | 35 | 3 semanas | Indicadores, CSV e auditoria |
| M5 | Hardening e entrega | 30 | 2,5 semanas | Demo pública + v1.0.0 |
| **Total** | | **222** | **~19 semanas** | |

## 4. Riscos e mitigação

| Risco | Prob. | Impacto | Mitigação |
| --- | :---: | :---: | --- |
| Escopo crescer além do MVP | Alta | Médio | Escopo congelado em [01-visao-do-produto](01-visao-do-produto.md); novas ideias vão para o backlog futuro, nunca para a fase corrente |
| Excesso de boilerplate da Clean Architecture | Média | Médio | Domínio rico só onde há regra; mapeamentos diretos em CRUD; revisão ao fim do M1 para calibrar |
| Build lento (Testcontainers + Angular) | Média | Médio | Containers reutilizados, cache de Maven/npm, testes de integração agrupados por contexto |
| Docker/WSL instável no Windows local | Média | Baixo | Docker Desktop atualizado; scripts de verificação de saúde; CI como fonte de verdade |
| Vazamento entre tenants | Baixa | Alto | Testes de isolamento obrigatórios por recurso, revisão de PR com checklist de segurança, `@TenantId` no Hibernate |
| Provedor de demo gratuito instável ou descontinuado | Média | Médio | Escolher provedor com suporte a Docker; manter GIF/vídeo demo como fallback; deploy reprodutível por imagem |
| Perda de ritmo / inconsistência | Média | Médio | Fases verticais curtas com entregável visível; issues pequenas; Definition of Done claro |
| Complexidade de SLA e máquina de estados | Média | Médio | Regras documentadas e testadas por matriz antes da implementação; `SlaCalculator` como estratégia isolada |
| Mudanças de versão (Spring Boot 4.x, Angular) | Baixa | Baixo | Versões fixadas por ADR; upgrade avaliado somente após a v1.0.0 |

## 5. Evoluções pós-MVP

Itens conscientemente adiados (registrados no [backlog futuro](09-backlog.md#9-backlog-futuro)):

- Notificações (e-mail transacional, push, webhooks) e recuperação de senha por e-mail.
- SLA em horário comercial com calendário de feriados.
- Anexos em ordens de serviço (S3/MinIO).
- Exportações XLSX/PDF e relatórios agendados.
- Row Level Security no PostgreSQL, particionamento e retenção de `audit_logs`.
- Login social/SSO (OIDC/SAML), MFA.
- Faturamento/assinaturas, multi-idioma, aplicativo mobile, importação CSV, triagem assistida por IA.
- Extração de módulo para serviço próprio apenas se houver necessidade real de escala ou times independentes.
