# Backend — OpsManager API

API REST do OpsManager em **Java 21 + Spring Boot 3.5**, organizada como monólito modular com Clean Architecture.

> **Status:** aguardando a Fase 0 (história FND-01). Este diretório receberá o projeto Maven, o código-fonte e o `Dockerfile`.

## Estrutura planejada

```
backend/
├── src/main/java/com/opsmanager/
│   ├── OpsManagerApplication.java
│   ├── shared/                 # kernel: ProblemDetail, correlation id, TenantContext
│   ├── auth/                   # login, refresh, logout, switch-organization, JWT
│   ├── users/                  # identidade global, perfil, senha
│   ├── organizations/          # organizações, departamentos, membros, convites, SLA
│   ├── assets/                 # ativos e equipamentos
│   ├── serviceorders/          # solicitações, ordens, transições, comentários, histórico
│   ├── dashboards/             # indicadores (SQL) + cache Redis + exportação CSV
│   └── audit/                  # trilha de auditoria append-only
├── src/main/resources/
│   ├── application.yml
│   ├── application-{local,docker,prod}.yml
│   └── db/migration/           # Flyway
├── src/test/java/com/opsmanager/
├── pom.xml
├── Dockerfile
└── .dockerignore
```

Cada módulo segue `domain / application / infrastructure / presentation`. Regras completas em [docs/02-arquitetura.md](../docs/02-arquitetura.md) e [docs/03-modelo-de-dominio.md](../docs/03-modelo-de-dominio.md).

## Comandos previstos

```bash
./mvnw verify                          # testes + ArchUnit + JaCoCo
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
./mvnw spotless:apply                  # formatação
```

No Windows: `mvnw.cmd`.
