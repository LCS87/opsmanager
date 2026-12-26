# 05 — Segurança e multi-tenancy

## 1. Modelo de ameaças (resumo)

| Ameaça | Vetor | Mitigação |
| --- | --- | --- |
| Acesso entre tenants (BOLA/IDOR) | Alterar IDs de recursos na requisição | Tenant extraído do JWT, filtro obrigatório por `organization_id` no Hibernate, testes de isolamento; recurso de outro tenant responde `404` |
| Escalonamento de privilégio | Alterar o próprio papel, promover a `ORG_ADMIN`, editar outro membro | Autorização por papel no caso de uso; `ORG_ADMIN` só é atribuído por `ORG_ADMIN`; regra do último admin; auditoria |
| Roubo de access token | XSS, logs, interceptação | Access token de 15 min apenas em memória; sem token em logs; HTTPS obrigatório em produção; CSP no host do frontend |
| Reutilização de refresh token | Vazamento do refresh token | Refresh opaco de 256 bits, armazenado como hash SHA-256 no Redis, rotação a cada uso, revogação da família em caso de reuso |
| Força bruta / credential stuffing | Múltiplas tentativas de login | Rate limit por e-mail e por IP no Redis, bloqueio temporário progressivo (`423`), senha forte, mensagens de erro genéricas |
| Injeção SQL | Entrada maliciosa em filtros | JPA/Criteria com parâmetros; `JdbcTemplate` com `NamedParameterJdbcTemplate`; whitelist para `sort` e `granularity` |
| XSS | Conteúdo do usuário renderizado | Angular escapa por padrão; proibido `innerHTML` com conteúdo do usuário; sanitização de campos ricos (não há HTML no MVP) |
| CSRF | Sessão em cookie | API stateless com `Authorization: Bearer`; refresh token não é enviado automaticamente pelo navegador em cookies (armazenado no cliente), eliminando CSRF |
| Violação de auditoria | Alterar ou apagar logs | Aplicação sem endpoints de update/delete; `REVOKE UPDATE, DELETE` no role da aplicação (evolução); auditoria na mesma transação da operação |
| Vazamento de segredos | Segredos no repositório | `.env` ignorado, `JWT_SECRET` e senhas só via variáveis de ambiente, GitHub Secrets no CI |
| Enumeração de usuários | Mensagens distintas de login/registro | Login sempre retorna `INVALID_CREDENTIALS`; convite para e-mail já cadastrado é tratado no aceite, não na criação |

## 2. Autenticação

### 2.1 Senhas

- Hash com **BCrypt** (força 12).
- Política mínima: 10 caracteres, ao menos uma letra minúscula, uma maiúscula, um dígito e um caractere especial; validada no cadastro, convite e troca de senha (Bean Validation customizada).
- Nunca retornadas em respostas, logs ou auditoria.

### 2.2 Access token (JWT)

- Assinatura **HS256** com segredo de no mínimo 256 bits vindo de `JWT_SECRET`.
- Validade: **15 minutos** (`JWT_ACCESS_TOKEN_TTL`).
- Claims: `iss`, `aud`, `sub` (userId), `org` (organizationId ativa), `role`, `name`, `jti`, `iat`, `exp` ([04-api](04-api.md#42-claims-do-access-token)).
- Validação: assinatura, expiração, `iss`, `aud`, e existência/estado da membership (`ACTIVE`) — memberships desativadas têm o acesso negado mesmo com token válido (checagem no `JwtAuthenticationFilter` com cache curto ou consulta leve). Quando um membro é desativado ou muda de papel, suas sessões são revogadas.
- Não há refresh automático no servidor: o Angular usa o interceptor para renovar no `401` e repetir a requisição original uma vez.

### 2.3 Refresh token e sessões

- Token opaco aleatório (32 bytes, Base64 URL-safe), enviado ao cliente apenas uma vez.
- No Redis: chave `auth:refresh:{sha256(token)}` → `{ userId, orgId, role, familyId, issuedAt }`, TTL 7 dias.
- **Rotação:** cada refresh bem-sucedido apaga o token usado e grava um novo na mesma família.
- **Detecção de reuso:** se um token já rotacionado for apresentado, todos os tokens da família (`familyId`) são revogados e o evento `REFRESH_TOKEN_REUSE_DETECTED` é auditado.
- **Logout:** remove o token apresentado e os demais tokens da família.
- **Troca de organização:** revoga o refresh atual e emite um novo par com o novo `org`/`role`.
- **Troca de senha / desativação / mudança de papel:** revoga todas as famílias do usuário (índice `auth:user-families:{userId}`).

### 2.4 Rate limit de login

- Contadores no Redis: `auth:login-fail:{email}` e `auth:login-fail-ip:{ip}` com janela de 15 minutos.
- 5 falhas por e-mail → bloqueio de 15 minutos (`423 ACCOUNT_LOCKED`); 20 falhas por IP → bloqueio de 15 minutos (`429`).
- Login bem-sucedido zera o contador do e-mail.

## 3. Autorização (RBAC + propriedade)

### 3.1 Papéis × permissões

| Permissão | ORG_ADMIN | MANAGER | AGENT | REQUESTER | AUDITOR |
| --- | :---: | :---: | :---: | :---: | :---: |
| Configurações da organização (`org:settings:write`) | ✅ | — | — | — | — |
| Gerenciar membros e papéis (`members:manage`) | ✅ | — | — | — | — |
| Gerenciar departamentos (`departments:manage`) | ✅ | parcial (criar) | — | — | — |
| Gerenciar convites (`invitations:manage`) | ✅ | — | — | — | — |
| Ver ativos (`assets:read`) | ✅ | ✅ | ✅ | — | ✅ |
| Criar/editar ativos (`assets:write`) | ✅ | ✅ | ✅ | — | — |
| Baixar ativo (`assets:retire`) | ✅ | ✅ | — | — | — |
| Ver todas as ordens (`orders:read:all`) | ✅ | ✅ | — | — | ✅ |
| Ver próprias ordens (`orders:read:own`) | ✅ | ✅ | ✅ (escopo agent) | ✅ | ✅ |
| Abrir solicitação/ordem (`orders:create`) | ✅ | ✅ | ✅ | ✅ | — |
| Triar ordem (`orders:triage`) | ✅ | ✅ | — | — | — |
| Atribuir responsável (`orders:assign`) | ✅ | ✅ | — | — | — |
| Executar transições de trabalho (`orders:work`) | ✅ | ✅ | ✅ (atribuídas / auto-atribuição) | — | — |
| Fechar/reabrir ordem (`orders:close`) | ✅ | ✅ | — | ✅ (fechar/reabrir a própria) | — |
| Cancelar ordem (`orders:cancel`) | ✅ | ✅ | — | ✅ (própria, se `OPEN`) | — |
| Comentário interno (`comments:internal`) | ✅ | ✅ | ✅ | — | — |
| Ver dashboards (`dashboards:read`) | ✅ | ✅ | ✅ | — | ✅ |
| Exportar relatórios (`reports:export`) | ✅ | ✅ | — | — | ✅ |
| Consultar auditoria (`audit:read`) | ✅ | — | — | — | ✅ |

### 3.2 Regras de propriedade (aplicadas nos casos de uso/domínio)

- `REQUESTER` só enxerga e comenta ordens que abriu; só edita enquanto `OPEN`; só fecha/reabre/cancela as próprias.
- `AGENT` só executa transições em ordens atribuídas a si; pode auto-atribuir (`START`) ordem sem responsável do seu departamento; vê comentários internos (visíveis a gestão e agentes, nunca ao solicitante).
- `MANAGER` não altera configurações organizacionais nem membros.
- Ninguém altera o próprio papel nem o próprio status de membership.
- O último `ORG_ADMIN` ativo não pode ser rebaixado, desativado ou removido.

### 3.3 Implementação

- Autoridades concedidas no `JwtAuthenticationFilter` a partir do papel: `ROLE_<PAPEL>` + authorities de permissão (`order:work`, `asset:write`…), conforme a matriz.
- `@PreAuthorize` nos casos de uso/controllers para a permissão.
- Regras de propriedade no agregado/caso de uso (ex.: `ServiceOrder.assertCanTransition(actor)`).
- `AccessDeniedException` → `403 ACCESS_DENIED`; recurso invisível ao papel → `404 RESOURCE_NOT_FOUND`.

## 4. Multi-tenancy

### 4.1 Estratégia

**Schema compartilhado com discriminador `organization_id`** ([ADR-0003](adr/0003-multi-tenancy-shared-schema-com-tenant-id.md)). Escolhida por custo operacional baixo, simplicidade de migrações e adequação ao porte do produto. RLS no PostgreSQL fica como camada adicional planejada para evolução.

### 4.2 Camadas de isolamento

1. **Token:** `org` do JWT é a única fonte do tenant da requisição; não há header ou parâmetro que possa sobrescrevê-lo.
2. **TenantContext:** filtro popula `TenantContext` (ThreadLocal) com o `organizationId`; limpo em `finally`. `CurrentTenantIdentifierResolver` do Hibernate lê esse contexto.
3. **Hibernate `@TenantId`:** todas as entidades de negócio anotam o campo `organizationId` com `@TenantId`; o Hibernate adiciona `organization_id = :tenant` em toda consulta e preenche o valor em toda inserção. Atualizações por id também são filtradas.
4. **Queries analíticas (`JdbcTemplate`):** obrigatoriamente recebem `:orgId` vindo do `TenantContext` — nunca de entrada do usuário. Revisão de código e teste dedicado para cada consulta.
5. **Redis:** todas as chaves de dados de tenant incluem `{orgId}`; não existe cache compartilhado entre organizações.
6. **Auditoria:** `organization_id` gravado a partir do `TenantContext`.

### 4.3 Regras de resposta e casos de borda

- Recurso de outro tenant → `404 RESOURCE_NOT_FOUND` (não `403`), evitando enumeração.
- Membership desativada ou removida → token rejeitado (`401`) na próxima requisição; refresh revogado.
- Usuário em várias organizações → cada sessão tem uma organização ativa; dados nunca se misturam entre tokens.
- Registro de organização é público, mas protegido por rate limit por IP e verificação de e-mail único.

### 4.4 Testes obrigatórios de isolamento

Para cada recurso multi-tenant, um teste de integração com duas organizações (A e B) garantindo que:

- usuário de A não lê, lista, atualiza, transiciona nem referencia recurso de B (`404`/`422`);
- listagens de A nunca retornam dados de B;
- dashboards e exportações de A contam apenas dados de A;
- chaves de cache e contadores de rate limit não colidem entre tenants.

## 5. Auditoria

### 5.1 Eventos auditados (mínimo)

| Categoria | Ações |
| --- | --- |
| Autenticação | `USER_REGISTERED`, `USER_LOGGED_IN`, `LOGIN_FAILED`, `ACCOUNT_LOCKED`, `USER_LOGGED_OUT`, `TOKEN_REFRESHED`, `REFRESH_TOKEN_REUSE_DETECTED`, `ORGANIZATION_SWITCHED`, `PASSWORD_CHANGED` |
| Organização | `ORGANIZATION_UPDATED`, `SLA_POLICY_UPDATED`, `DEPARTMENT_CREATED`, `DEPARTMENT_UPDATED`, `DEPARTMENT_DEACTIVATED` |
| Membros | `INVITATION_CREATED`, `INVITATION_REVOKED`, `INVITATION_ACCEPTED`, `MEMBER_ROLE_CHANGED`, `MEMBER_DEPARTMENT_CHANGED`, `MEMBER_DISABLED`, `MEMBER_REACTIVATED` |
| Ativos | `ASSET_CREATED`, `ASSET_UPDATED`, `ASSET_STATUS_CHANGED`, `ASSET_RETIRED` |
| Ordens | `ORDER_CREATED`, `ORDER_UPDATED`, `ORDER_TRIAGED`, `ORDER_ASSIGNED`, `ORDER_UNASSIGNED`, `ORDER_STATUS_CHANGED`, `ORDER_COMMENTED` (interno), `ORDER_EXPORTED` |

### 5.2 Garantias

- **Mesma transação:** o caso de uso publica `AuditEvent` via `AuditPublisher`; o módulo `audit` persiste com `@TransactionalEventListener(phase = BEFORE_COMMIT)`. Se a persistência da auditoria falhar, a operação é revertida.
- **Imutabilidade:** não há `UPDATE`/`DELETE` em `audit_logs` pela aplicação; na Fase 4/5, migração revoga esses privilégios do role da aplicação no banco.
- **Sanitização:** `before_state`/`after_state` montados por allowlist de campos por entidade; nunca incluem senha, hash, tokens ou segredos.
- **Contexto:** ator (`actorId`, `actorEmail`), tenant, IP (primeiro valor de `X-Forwarded-For` confiável ou `remoteAddr`), user agent, `correlationId` e timestamp UTC.

## 6. Proteção de dados e LGPD

- **Minimização:** apenas nome e e-mail como dados pessoais; IP e user agent em logs de auditoria com finalidade de segurança.
- **Base legal e transparência:** dados tratados para execução do contrato (operação da plataforma) e segurança; documentação no README do produto (evolução).
- **Direitos do titular (evolução pós-MVP):** exportação dos dados pessoais do usuário e anonimização em caso de exclusão (substituição de nome/e-mail por marcadores, mantendo integridade da auditoria e do histórico).
- **Retenção:** logs de auditoria retidos por 24 meses (configurável); logs de aplicação por 30 dias.
- **Terceiros:** nenhum no MVP; quando houver e-mail transacional, provedor será documentado.

## 7. Cabeçalhos, CORS e transporte

- CORS restrito à origem do frontend (`app.cors.allowed-origins`), métodos e cabeçalhos necessários; credenciais não são usadas em cookies.
- Cabeçalhos de segurança do Spring Security: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, HSTS em produção (HTTPS obrigatório).
- Swagger UI e Actuator detalhado habilitados apenas em perfis de desenvolvimento; em produção, apenas `/actuator/health` público.
- Limite de tamanho de payload (ex.: 256 KB para JSON) e timeout de requisição no proxy.

## 8. Checklist de segurança para PRs

- [ ] O caso de uso valida permissão **e** propriedade?
- [ ] Consultas e comandos estão limitados à organização do token?
- [ ] Novas chaves Redis incluem o tenant quando aplicável?
- [ ] Entradas usadas em SQL dinâmico (`sort`, `granularity`) passam por whitelist?
- [ ] Escritas relevantes publicam `AuditEvent` sem dados sensíveis?
- [ ] Mensagens de erro não revelam existência de recursos de outro tenant?
- [ ] Testes de isolamento e de autorização foram adicionados/atualizados?
