# ADR-0004 — Autenticação JWT de acesso curto com refresh token rotativo no Redis

- **Status:** aceito
- **Data:** 2026-12-26
- **Decisores:** Leandro Costa

## Contexto

A API é consumida por uma SPA Angular e precisa ser stateless para escalar horizontalmente. O usuário pode pertencer a várias organizações e trocar a organização ativa. Sessões precisam ser revogáveis (logout, desativação de membro, mudança de papel, troca de senha) e resistentes a roubo de token.

## Decisão

- **Access token JWT** assinado com HS256 (segredo ≥ 256 bits via `JWT_SECRET`), validade de 15 minutos, claims `sub`, `org`, `role`, `name`, `jti`, `iss`, `aud`, `iat`, `exp`. Fica apenas em memória no Angular.
- **Refresh token opaco** (32 bytes aleatórios, Base64 URL-safe), validade de 7 dias, armazenado no Redis como hash SHA-256 (`auth:refresh:{hash}`) com `userId`, `orgId`, `role`, `familyId`. Retornado no corpo do login e persistido pelo frontend em `localStorage`.
- **Rotação** a cada uso: o token usado é removido e um novo é emitido na mesma família. A apresentação de um token já rotacionado revoga **toda a família** e gera evento de auditoria.
- **Troca de organização** emite um novo par de tokens e revoga o refresh anterior.
- Desativação de membro, mudança de papel e troca de senha revogam todas as famílias do usuário (índice `auth:user-families:{userId}`).
- Logout revoga a família do token apresentado.
- A checagem de membership ativa é refeita a cada requisição autenticada.

### Trade-off assumido: refresh token em `localStorage`

Armazenar o refresh token em `localStorage` simplifica o fluxo (API 100% stateless, sem cookies, sem CSRF) e mantém a SPA compatível com qualquer host. O risco de leitura por XSS é mitigado por: CSP restritiva no host do frontend, ausência de `innerHTML` com conteúdo do usuário, sanitização de entradas renderizadas, validade de 7 dias, rotação com detecção de reuso e revogação em massa. A migração para cookie `HttpOnly` + `SameSite=Strict` fica registrada como evolução pós-MVP.

## Consequências

### Positivas

- API stateless para acesso; Redis guarda apenas sessões de refresh (removíveis).
- Revogação efetiva de sessões sem blacklist de JWT.
- Detecção de roubo de refresh token por reuso.
- Suporte natural a múltiplas organizações por usuário.

### Negativas / trade-offs

- Dependência do Redis para login/refresh/logout (indisponibilidade → `503` nessas operações).
- Access token roubado é válido por até 15 minutos (mitigado por HTTPS, CSP e tokens apenas em memória).
- Refresh token em `localStorage` é acessível a JavaScript da origem (trade-off documentado acima).
- Um segredo HS256 compartilhado exige rotação coordenada se comprometido (RS256 com par de chaves é evolução possível).

## Alternativas consideradas

| Alternativa | Por que não foi escolhida |
| --- | --- |
| Sessão em servidor (Spring Session + Redis) com cookie | Simples e revogável, porém acopla a SPA a cookies e CSRF; menos aderente ao requisito de JWT |
| JWT de longa duração sem refresh | Impossível revogar; janela de exposição grande |
| Refresh token persistido apenas no banco | Funciona, mas Redis é mais adequado para TTL e revogação em massa de alta frequência |
| Refresh token em cookie `HttpOnly` | Mais seguro contra XSS, porém exige tratamento de CSRF e configuração de domínio/CORS mais rígida; adiado como evolução |

## Referências

- [04-api.md](../04-api.md)
- [05-seguranca-e-multi-tenancy.md](../05-seguranca-e-multi-tenancy.md)
- [ADR-0005](0005-postgresql-flyway-e-redis.md)
