# 01 — Visão do produto

## 1. Contexto e problema

Empresas de médio porte (100 a 2.000 colaboradores) mantêm operações internas críticas — manutenção predial, facilities, suporte de TI, logística interna, frotas — controladas por planilhas, caixas de e-mail e mensagens instantâneas.

Consequências comuns:

- **Sem rastreabilidade:** não se sabe quem abriu, quem atendeu, quando e o que foi feito.
- **Prazos invisíveis:** acordos de nível de serviço (SLA) existem no discurso, mas não são medidos.
- **Gestão por percepção:** supervisores não têm indicadores confiáveis de volume, produtividade e atraso.
- **Retrabalho e duplicidade:** solicitações se perdem em canais diferentes.
- **Falta de auditoria:** alterações de prioridade, responsável ou prazo não deixam trilha.

## 2. Proposta de valor

> **OpsManager:** uma plataforma SaaS multi-tenant onde cada organização estrutura sua operação, atende solicitações com prazo e responsável definidos, mede desempenho com indicadores confiáveis e mantém trilha de auditoria de tudo que muda.**

Pilares:

1. **Operação rastreável** — toda solicitação vira uma ordem de serviço com número, responsável, prazo e histórico.
2. **Gestão por indicadores** — dashboards com pendências, tempo médio de atendimento, aderência ao SLA e tendências.
3. **Governança e auditoria** — papéis e permissões claros, isolamento entre empresas e registro imutável de alterações.

## 3. Personas

| Persona | Papel no sistema | Objetivos principais |
| --- | --- | --- |
| **Administrador da organização** (gestor de operações) | `ORG_ADMIN` | Configurar a empresa, departamentos, membros, papéis e políticas de SLA |
| **Gestor / supervisor** | `MANAGER` | Triar solicitações, priorizar, distribuir ordens, acompanhar prazos e desempenho |
| **Agente / técnico** | `AGENT` | Atender as ordens do seu departamento, registrar andamento e resolver |
| **Solicitante** | `REQUESTER` | Abrir solicitações, acompanhar o próprio pedido e confirmar a resolução |
| **Auditor** (interno ou externo) | `AUDITOR` | Consultar dados, relatórios e trilha de auditoria em modo somente leitura |

## 4. Escopo

### 4.1 Dentro do MVP

- Cadastro de empresas (organizações) com primeiro administrador.
- Multi-tenancy com isolamento lógico e papéis por organização.
- Departamentos, membros, convites e perfis de permissão.
- Autenticação JWT com refresh token rotativo e troca de organização ativa.
- Cadastro de ativos e equipamentos com ciclo de vida e vínculo a departamento e responsável.
- Abertura de solicitações e ordens de serviço com número sequencial por organização.
- Triagem, atribuição de responsável, máquina de estados, comentários (públicos/internos) e histórico.
- Políticas de SLA por prioridade, cálculo de prazos e sinalização de atraso.
- Dashboards: pendências, tempo médio de primeira resposta e resolução, aderência ao SLA, tendências, carga por responsável, top ativos.
- Exportação CSV de ordens de serviço respeitando filtros e visibilidade.
- Auditoria de alterações com estado anterior e posterior, consulta paginada.
- Frontend Angular completo para todos os fluxos acima.

### 4.2 Fora do escopo do MVP (evoluções)

- Notificações por e-mail, push ou WhatsApp.
- Anexos de arquivos (armazenamento S3/MinIO).
- Recuperação de senha por e-mail e login social/SSO (OIDC/SAML).
- SLA em horário comercial com calendário de feriados.
- Exportação XLSX/PDF e relatórios agendados.
- Faturamento, planos e assinaturas.
- Aplicativo mobile nativo.
- Importação em massa (CSV) de ativos e usuários.
- Row Level Security no PostgreSQL e particionamento da tabela de auditoria.
- Triagem assistida por IA, webhooks e API pública.

## 5. Requisitos funcionais

### 5.1 Identidade, organizações e acesso

| ID | Requisito |
| --- | --- |
| RF-01 | Um visitante pode cadastrar uma organização informando nome, documento (opcional) e dados do primeiro administrador; a organização nasce com políticas de SLA padrão. |
| RF-02 | O sistema autentica por e-mail e senha e emite access token (JWT, curta duração) e refresh token (opaco, rotativo, armazenado no Redis). |
| RF-03 | O sistema permite logout com revogação do refresh token e detecta reutilização de refresh token revogando a sessão. |
| RF-04 | Um usuário que pertence a mais de uma organização pode alternar a organização ativa, recebendo novos tokens. |
| RF-05 | Administradores gerenciam membros: listar, alterar papel e departamento, desativar e reativar. |
| RF-06 | Administradores criam convites com papel e departamento definidos; o convite gera link de uso único com validade de 72 horas, e o convidado define sua senha ao aceitar. |
| RF-07 | Administradores e gestores gerenciam departamentos (criar, editar, ativar/desativar). |
| RF-08 | Administradores editam as configurações da organização (nome, documento, fuso horário) e as políticas de SLA por prioridade. |
| RF-09 | Cada requisição é autorizada conforme o papel do usuário na organização ativa e regras de propriedade do recurso. |
| RF-10 | Toda escrita relevante gera registro de auditoria com ator, ação, entidade, estado anterior, estado posterior, IP e data/hora. |

### 5.2 Ativos

| ID | Requisito |
| --- | --- |
| RF-11 | Membros autorizados cadastram ativos com código, nome, tipo, criticidade, número de série, localização, departamento, responsável, data de aquisição e garantia. |
| RF-12 | Código e número de série são únicos dentro da organização. |
| RF-13 | Ativos possuem ciclo de vida: `ACTIVE`, `IN_MAINTENANCE`, `INACTIVE`, `RETIRED`. |
| RF-14 | Um ativo com ordens de serviço em andamento não pode ser baixado (`RETIRED`); a exclusão física não é permitida quando existe histórico. |
| RF-15 | A listagem de ativos suporta busca textual, filtros (tipo, status, criticidade, departamento), paginação e ordenação. |

### 5.3 Solicitações e ordens de serviço

| ID | Requisito |
| --- | --- |
| RF-16 | Solicitantes abrem solicitações; gestores e administradores podem abrir ordens diretamente com qualquer tipo. |
| RF-17 | Toda ordem recebe número sequencial por organização e ano (ex.: `OS-2026-000042`). |
| RF-18 | Gestores e administradores triam a ordem: tipo, categoria, prioridade, departamento, ativo e responsável. |
| RF-19 | O ciclo de vida segue a máquina de estados: `OPEN → IN_PROGRESS ⇄ WAITING`, `IN_PROGRESS → RESOLVED → CLOSED`, `RESOLVED → IN_PROGRESS` (reabertura) e cancelamento a partir de estados não terminais. |
| RF-20 | Apenas membros ativos com papel `AGENT`, `MANAGER` ou `ORG_ADMIN` podem ser responsáveis; o agente só executa transições em ordens atribuídas a si. |
| RF-21 | Ordens aceitam comentários públicos (visíveis ao solicitante) e internos (apenas gestão e agentes). |
| RF-22 | Toda transição, atribuição e alteração relevante gera evento no histórico da ordem (timeline visível). |
| RF-23 | Ao criar a ordem, o sistema calcula prazo de primeira resposta e de resolução a partir da política de SLA da prioridade. |
| RF-24 | A listagem de ordens suporta filtros (status, prioridade, tipo, responsável, departamento, ativo, solicitante, período, atraso, texto), paginação e ordenação. |
| RF-25 | A visibilidade das ordens respeita o papel: solicitante vê as próprias; agente vê as do seu departamento e as atribuídas a si; gestão e auditoria veem todas da organização. |

### 5.4 Indicadores, relatórios e auditoria

| ID | Requisito |
| --- | --- |
| RF-26 | O dashboard de visão geral exibe ordens pendentes por status e prioridade, ordens em atraso, tempo médio de primeira resposta, tempo médio de resolução e aderência ao SLA no período. |
| RF-27 | O dashboard de tendências exibe abertas versus resolvidas e aderência ao SLA por dia, semana ou mês. |
| RF-28 | O sistema exibe carga ativa por responsável e por departamento, e o ranking de ativos com mais ordens no período. |
| RF-29 | Usuários autorizados exportam ordens de serviço em CSV respeitando os filtros aplicados e a visibilidade do papel. |
| RF-30 | Administradores e auditores consultam a trilha de auditoria com filtros por ator, ação, tipo de entidade, entidade, período e paginação, incluindo o detalhe das alterações. |

## 6. Requisitos não funcionais

| Categoria | Requisito |
| --- | --- |
| **Desempenho** | Endpoints de listagem paginada com p95 ≤ 300 ms; dashboard em cache ≤ 200 ms e sem cache ≤ 800 ms, para uma organização com 50 mil ordens. |
| **Escalabilidade** | Backend stateless (escala horizontal); conexões e cache externalizados em PostgreSQL e Redis. |
| **Segurança** | Senhas com BCrypt (custo 12); JWT assinado HS256 com segredo ≥ 256 bits; refresh tokens armazenados como hash; RBAC + verificação de propriedade; isolamento por tenant em todas as camadas; proteção contra força bruta no login. |
| **Privacidade (LGPD)** | Coleta mínima de dados pessoais (nome, e-mail); sem dados sensíveis; logs sem tokens ou senhas; política de retenção e exportação/anonimização de dados pessoais planejada para evolução. |
| **Confiabilidade** | Escritas transacionais no PostgreSQL; auditoria gravada na mesma transação da operação; indisponibilidade do Redis degrada para o banco em vez de derrubar a API (exceto autenticação). |
| **Observabilidade** | Logs estruturados com correlation id, métricas via Actuator/Micrometer (Prometheus) e health checks de banco, Redis e disco. |
| **Acessibilidade** | Frontend com navegação por teclado, contraste adequado, foco visível e rótulos ARIA (meta WCAG 2.1 AA nos fluxos principais). |
| **Usabilidade** | Interface em pt-BR, responsiva (desktop-first, adaptável a tablet), com feedback de carregamento, erro e vazio em todas as telas. |
| **Manutenibilidade** | Regras de dependência verificadas com ArchUnit; cobertura mínima de 80% em domínio e aplicação; migrações versionadas. |
| **Portabilidade** | Ambiente reproduzível via Docker Compose; configuração por variáveis de ambiente (12-factor). |

## 7. Regras de negócio

| ID | Regra |
| --- | --- |
| RN-01 | E-mail de usuário é único globalmente; um usuário pode pertencer a várias organizações por meio de memberships. |
| RN-02 | Toda organização possui ao menos um `ORG_ADMIN` ativo; o último administrador não pode ser rebaixado nem desativado. |
| RN-03 | Papéis e permissões são sempre avaliados no contexto da organização ativa. |
| RN-04 | Recursos de outra organização respondem `404` (não `403`), evitando enumeração de identificadores. |
| RN-05 | Prazos de SLA são calculados em minutos corridos a partir da abertura, com base na política vigente da prioridade. |
| RN-06 | Uma ordem `RESOLVED` dentro do prazo de resolução é considerada dentro do SLA; após o prazo, é violação. Ordens ativas com prazo de resolução vencido são consideradas em atraso. |
| RN-07 | Reabertura mantém o prazo original de resolução para fins de SLA (o prazo não é recalculado). |
| RN-08 | Ordens `CLOSED` e `CANCELED` são imutáveis; cancelamento exige justificativa. |
| RN-09 | Solicitante só pode editar a própria ordem enquanto ela estiver `OPEN` e apenas título, descrição e categoria. |
| RN-10 | Ao alterar a prioridade de uma ordem ativa, o prazo de resolução é recalculado a partir do momento da alteração usando a política da nova prioridade, mantendo o prazo de primeira resposta original. A alteração é registrada no histórico e na auditoria. |
| RN-11 | Registros de auditoria são somente inserção; não existe atualização nem exclusão pela aplicação. |

## 8. Premissas e restrições

- Desenvolvimento individual (dev solo), em meio período, com foco em portfólio — o escopo foi dimensionado para ~18 a 20 semanas (ver [roadmap](08-roadmap.md)).
- Orçamento de infraestrutura próximo de zero: execução local via Docker e, na entrega, ambiente de demonstração em plano gratuito ou de baixo custo.
- Idioma padrão pt-BR; código e banco em inglês.
- Sem integrações externas obrigatórias no MVP (e-mail, pagamento, SSO), para reduzir dependências operacionais.

## 9. Critérios de sucesso

1. Fluxo ponta a ponta funcional: cadastro → convite de membro → cadastro de ativo → abertura de solicitação → triagem → atendimento → resolução → indicadores e auditoria atualizados.
2. Pipeline de CI verde na `main` com testes de backend, frontend e regras arquiteturais.
3. Cobertura ≥ 80% em domínio e aplicação no backend, com testes de integração contra PostgreSQL e Redis reais.
4. Ambiente de demonstração público com dados fictícios e README com screenshots/GIFs.
5. Histórico Git limpo, com decisões registradas em ADRs e backlog rastreável em issues/milestones.
