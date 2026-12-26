# Backend — OpsManager API

API REST do OpsManager em **Java 21 + Spring Boot 3.5**, organizada como monólito modular com Clean Architecture.

> **Status:** Fase 0 concluída (histórias FND-01 a FND-08). Os módulos de negócio entram a partir do M1,
> seguindo [docs/02-arquitetura.md](../docs/02-arquitetura.md) e o [backlog](../docs/09-backlog.md).

## Stack

- Java 21 (Temurin) · Spring Boot 3.5.16 · Maven Wrapper 3.9.12
- Spring Web, Security, Data JPA, Bean Validation, Actuator, Cache e Data Redis
- PostgreSQL 17 + Flyway (`ddl-auto=validate`, sem H2)
- springdoc-openapi 2.10 (OpenAPI em `/v3/api-docs`, Swagger UI em `/swagger-ui.html`)
- Testes: JUnit 5, AssertJ, MockMvc, Testcontainers 1.21.4 (PostgreSQL 17 + Redis 7.4) e ArchUnit 1.4
- Qualidade: JaCoCo (gate de 80% de linhas e branches em `domain`/`application`) e Spotless (google-java-format, estilo AOSP)
- Sem Lombok

## Estrutura

```
src/main/java/com/opsmanager/
├── OpsManagerApplication.java
└── shared/
    ├── domain/                  # AggregateRoot, DomainEvent
    ├── application/             # PagedResult e exceções base (ResourceNotFoundException, BusinessRuleException, ConflictException)
    ├── infrastructure/config/   # OpenApiConfig
    └── presentation/
        ├── error/               # ErrorCode, FieldViolation, ProblemDetailFactory, ProblemResponseWriter, GlobalExceptionHandler
        ├── filter/              # CorrelationIdFilter (X-Request-Id + MDC)
        └── security/            # SecurityConfig baseline (stateless), RestAuthenticationEntryPoint, RestAccessDeniedHandler, CorsProperties
src/main/resources/
├── application.yml              # configuração comum + perfil default "local"
├── application-local.yml
├── application-docker.yml
├── application-prod.yml
└── db/migration/V1__baseline.sql
src/test/java/com/opsmanager/
├── support/AbstractIntegrationTest.java   # Testcontainers (Postgres + Redis) + @DynamicPropertySource
├── OpsManagerApplicationTests.java        # Flyway, Actuator, 401/ProblemDetail, correlation id, OpenAPI
└── shared/                                # testes unitários, fatia web (@WebMvcTest) e ArchUnit (R1–R7)
```

Os módulos `auth`, `users`, `organizations`, `assets`, `serviceorders`, `dashboards` e `audit` serão criados no M1+
com `domain / application / infrastructure / presentation`. As regras de dependência R1–R7 já são verificadas por
`ArchitectureTest` em todo build.

## Perfis de configuração

| Perfil | Uso | Particularidades |
| --- | --- | --- |
| `local` (padrão) | Desenvolvimento | Swagger habilitado, health com detalhes, logs `DEBUG` de `com.opsmanager` |
| `test` | Testes automatizados | Datasource e Redis vêm do Testcontainers (`AbstractIntegrationTest`), logs reduzidos |
| `docker` | Stack completa no Compose | Swagger habilitado, hosts `postgres`/`redis` injetados pelo compose |
| `prod` | Deploy | Swagger desabilitado, health sem detalhes, logs JSON (ECS), `server.forward-headers-strategy: framework` |

Variáveis principais: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `DB_POOL_SIZE`, `REDIS_HOST`,
`REDIS_PORT`, `BACKEND_PORT`, `CORS_ALLOWED_ORIGINS` e `SPRING_PROFILES_ACTIVE`. Defaults de desenvolvimento estão em
`application.yml` e [.env.example](../.env.example).

### Endpoints públicos na Fase 0

- `GET /actuator/health` (e grupos `/liveness` e `/readiness`, este último incluindo `db` e `redis`) — detalhes apenas em `local`, `docker` e `test`.
- `GET /v3/api-docs` e `/swagger-ui.html` — disponíveis apenas em perfis não produtivos.
- Qualquer outra rota exige autenticação e responde `401` em ProblemDetail (`UNAUTHENTICATED`). Login, refresh token e RBAC entram no M1 (`auth`).

## Comandos

```bash
./mvnw verify                              # Spotless + testes + ArchUnit + JaCoCo + empacota o JAR
./mvnw test -Dtest=ArchitectureTest        # executa apenas as regras arquiteturais
./mvnw spotless:apply                      # formata o código
./mvnw spring-boot:run                     # sobe com perfil local (infra: docker compose up -d na raiz)
./mvnw spring-boot:run -Dspring-boot.run.profiles=prod
```

No Windows use `mvnw.cmd`. O Docker precisa estar ativo para `./mvnw verify`: o teste de integração sobe
`postgres:17-alpine` e `redis:7.4-alpine` via Testcontainers.

## Erros e correlação

- Erros seguem a RFC 9457 (`ProblemDetail`) com os campos extras `code`, `traceId` e, em validação, `errors` — contrato em
  [docs/04-api.md](../docs/04-api.md). Erros inesperados (500) não vazam stack trace nem mensagem interna.
- `CorrelationIdFilter` reaproveita o header `X-Request-Id` quando válido (`[A-Za-z0-9._-]{8,64}`) ou gera um UUID,
  publica no MDC (`correlationId`), devolve no header da resposta e usa o mesmo valor como `traceId` nos erros.
- O Spring Security responde `401`/`403` fora do `DispatcherServlet` via `RestAuthenticationEntryPoint` e
  `RestAccessDeniedHandler`, também no formato ProblemDetail.

## Docker

`Dockerfile` multi-stage:

1. `build` em `maven:3.9-eclipse-temurin-21` (cache de dependências com `dependency:go-offline` + `package`).
2. `extract` em `eclipse-temurin:21-jre-alpine` com `java -Djarmode=tools -jar app.jar extract --layers --launcher`.
3. runtime em `eclipse-temurin:21-jre-alpine`, usuário não-root `opsmanager`, `JAVA_OPTS` configurável, `EXPOSE 8080` e
   `HEALTHCHECK` em `/actuator/health/readiness`.

É usado pelo perfil `full` do [docker-compose.yml](../docker-compose.yml).
