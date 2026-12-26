# OpsManager — Frontend

SPA em Angular 22 + Angular Material para a plataforma OpsManager.

## Stack

- Angular 22 (standalone components, signals, zoneless, `OnPush`)
- Angular Material 22 (Material 3, tema azul via `mat.theme()`)
- TypeScript 6, RxJS 7
- Vitest + jsdom (testes unitários via `@angular/build:unit-test`)
- ESLint (angular-eslint) + Prettier
- Playwright (E2E, adicionado na Fase 5 — ver `docs/06-qualidade-e-testes.md`)

## Scripts

| Comando                | Descrição                                                                   |
| ---------------------- | --------------------------------------------------------------------------- |
| `npm start`            | Servidor de desenvolvimento em `http://localhost:4200` com proxy para a API |
| `npm run build`        | Build de produção em `dist/opsmanager-web/browser`                          |
| `npm test`             | Testes unitários em modo watch                                              |
| `npm run test:ci`      | Testes unitários uma vez (usado no CI)                                      |
| `npm run lint`         | ESLint                                                                      |
| `npm run format`       | Formata com Prettier                                                        |
| `npm run format:check` | Verifica formatação sem alterar                                             |

## Proxy de desenvolvimento

`proxy.conf.json` encaminha `/api/**` e `/actuator/**` para `http://localhost:8080`. Basta subir
PostgreSQL/Redis (`docker compose up -d`) e o backend (`./mvnw spring-boot:run` em `backend/`)
para a página inicial exibir o status "API conectada".

## Estrutura atual

```
src/
  app/
    app.ts / app.html / app.scss / app.config.ts / app.routes.ts
    features/
      home/          # página inicial da Fase 0 (status da API)
  styles.scss        # tema Material 3 e estilos globais
  index.html
```

As pastas `core/`, `shared/` e `features/*` de negócio (auth, assets, service-orders, dashboard…)
serão criadas conforme `docs/02-arquitetura.md` e o backlog (`FE-01` em diante).

## Docker

O `Dockerfile` faz build multi-stage (Node 22 → nginx 1.27) e o `nginx.conf` serve a SPA com
fallback para `index.html`, cabeçalhos de segurança/CSP e proxy reverso de `/api/` e
`/actuator/health` para o serviço `backend`. É usado pelo perfil `full` do `docker-compose.yml`
na raiz do repositório.

## Convenções

- Componentes/arquivos seguem o style guide atual do Angular (`home.ts`, `home.html`, `home.scss`).
- Sem NgRx: estado local com signals e serviços; ver ADR-0006 e `docs/02-arquitetura.md`.
- Formatação: Prettier (`.prettierrc`); lint: `eslint.config.js` com `angular-eslint`.
- Documentação e decisões: `docs/` na raiz do monorepo.
