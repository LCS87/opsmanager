# Frontend — OpsManager Web

SPA em **Angular 22** (standalone components, signals, zoneless, Angular Material) que consome a API em `/api/v1`.

> **Status:** aguardando a Fase 0 (história FND-02). Este diretório receberá o projeto Angular, os testes e o `Dockerfile`.

## Estrutura planejada

```
frontend/
├── src/app/
│   ├── app.config.ts / app.routes.ts
│   ├── core/                   # auth (signals), guards, interceptors, modelos
│   ├── shared/                 # componentes de UI, pipes, utilitários
│   ├── layout/                 # shell autenticado e layout de autenticação
│   └── features/
│       ├── auth/               # login, cadastro de organização, aceite de convite
│       ├── dashboard/          # indicadores e gráficos
│       ├── assets/             # ativos
│       ├── service-orders/     # ordens de serviço
│       └── admin/              # membros, convites, departamentos, SLA, auditoria
├── e2e/                        # Playwright
├── package.json
├── Dockerfile
└── nginx.conf
```

Referências: [docs/02-arquitetura.md](../docs/02-arquitetura.md) (seção 3), [docs/04-api.md](../docs/04-api.md) e [docs/06-qualidade-e-testes.md](../docs/06-qualidade-e-testes.md).

## Comandos previstos

```bash
npm ci
npm start            # http://localhost:4200 com proxy /api → http://localhost:8080
npm run lint
npm run test -- --run
npm run build
npm run e2e          # Playwright (Fase 5)
```
