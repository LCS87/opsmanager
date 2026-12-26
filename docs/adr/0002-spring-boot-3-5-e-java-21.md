# ADR-0002 — Java 21 com Spring Boot 3.5.x (sem Lombok)

- **Status:** aceito
- **Data:** 2026-12-26
- **Decisores:** Leandro Costa

## Contexto

O stack exige Java 21 e Spring Boot. No momento do planejamento (dez/2026), o Maven Central lista o Spring Boot **3.5.16** como último patch da linha 3.x e **4.2.1** como versão mais recente. O requisito original pede "Spring Boot 3.x ou versão estável compatível".

O projeto precisa de um ecossistema previsível (Spring Security 6.5, Spring Data JPA 3.5, Testcontainers, springdoc-openapi, ArchUnit, Flyway) e de ampla aderência ao mercado, que ainda concentra a maioria das vagas em Spring Boot 3.x.

## Decisão

- **Java 21 (LTS)**, distribuição Eclipse Temurin.
- **Spring Boot 3.5.x** (patch fixado no `pom.xml`, iniciando em 3.5.16) com Maven Wrapper 3.9.x.
- **Sem Lombok**: usar `record` para DTOs/commands/queries/VOs, código explícito em entidades e `@ConfigurationProperties` com records.
- Módulos iniciais: `spring-boot-starter-web`, `security`, `data-jpa`, `validation`, `actuator`, `cache`, `data-redis`, `flyway-core` + `flyway-database-postgresql`, `postgresql`, `springdoc-openapi-starter-webmvc-ui` (linha 2.8.x compatível com Boot 3.5), `spring-boot-starter-test`, `spring-security-test`, Testcontainers (BOM 1.21.x), ArchUnit 1.x, JaCoCo 0.8.x.
- Reavaliar o upgrade para Spring Boot 4.x **após a v1.0.0**, em issue própria.

## Consequências

### Positivas

- Ecossistema maduro e amplamente documentado; menor risco de incompatibilidades (springdoc, Testcontainers, Flyway).
- Java 21 permite records, pattern matching, sealed types e virtual threads (avaliáveis em I/O externo futuro).
- Ausência de Lombok reduz "magia" e problemas de processamento de anotações em IDEs/CI; `record` cobre a maioria dos casos.

### Negativas / trade-offs

- Fica uma linha de versão atrás da mais recente do Spring Boot; upgrade futuro exigirá esforço (Spring Framework 7).
- Sem Lombok, entidades JPA e builders exigem mais código manual.

## Alternativas consideradas

| Alternativa | Por que não foi escolhida |
| --- | --- |
| Spring Boot 4.2.x | Mais recente, porém com ecossistema de terceiros ainda em transição e menor aderência ao requisito "3.x" |
| Java 17 | Atende ao mínimo do Boot 3, mas perde os recursos modernos e o requisito explícito de Java 21 |
| Kotlin | Excelente integração, porém fora do stack pedido e do objetivo de portfólio Java |
| Lombok | Menos código, mas adiciona processamento de anotações e magia em domínio que se quer explícito |

## Referências

- [02-arquitetura.md](../02-arquitetura.md)
- [07-devops-ci-cd.md](../07-devops-ci-cd.md)
