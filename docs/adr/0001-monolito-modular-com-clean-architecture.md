# ADR-0001 — Monólito modular com Clean Architecture

- **Status:** aceito
- **Data:** 2026-12-26
- **Decisores:** Leandro Costa

## Contexto

O OpsManager é um SaaS multi-tenant em construção por um único desenvolvedor, com domínio ainda em evolução (organizações, ativos, ordens de serviço, SLA, dashboards, auditoria). Precisamos de:

- fronteiras claras de responsabilidade entre áreas do sistema;
- transações fortes (ex.: criar OS + histórico + auditoria + sequência);
- baixo custo operacional para desenvolver, testar e implantar;
- um código que demonstre maturidade arquitetural (SOLID, separação de camadas, testabilidade).

Microsserviços trariam complexidade prematura: comunicação em rede, consistência eventual, observabilidade distribuída, múltiplos pipelines e deploys, sem um benefício de escala que justifique.

## Decisão

Adotar um **monólito modular** com **Clean Architecture** por módulo:

- Um único deploy Spring Boot, organizado em módulos de negócio (`auth`, `users`, `organizations`, `assets`, `serviceorders`, `dashboards`, `audit`) e um `shared` como kernel.
- Cada módulo dividido em `domain`, `application`, `infrastructure` e `presentation`, com a regra de dependência apontando para o domínio.
- Comunicação entre módulos apenas por portas explícitas de aplicação e eventos de aplicação (`AuditPublisher`), nunca por acesso direto a repositórios ou entidades de outro módulo.
- Regras de dependência verificadas por testes ArchUnit no CI.

## Consequências

### Positivas

- Transações ACID únicas para operações que cruzam módulos (OS + histórico + auditoria).
- Um pipeline, um deploy, depuração simples.
- Refatoração e extração futura de um módulo são facilitadas pelas fronteiras já existentes.
- Domínio isolado de framework, testável em milissegundos.

### Negativas / trade-offs

- Maior número de pacotes/classes do que um CRUD em camadas único (mitigado pelo pragmatismo: domínio rico só onde há regra).
- Um deploy acopla o ciclo de release de todos os módulos.
- Escala é vertical/horizontal do monólito inteiro, não por módulo.

## Alternativas consideradas

| Alternativa | Por que não foi escolhida |
| --- | --- |
| Microsserviços desde o início | Complexidade operacional e de consistência desproporcional ao estágio do produto e ao time de um dev |
| Monólito em camadas tradicional (controller → service → repository) | Fronteiras fracas, domínio acoplado ao JPA, difícil de testar regras sem banco |
| Modular monolith sem Clean Architecture (módulos com JPA direto) | Mais simples, porém perde o isolamento de domínio e a demonstração de padrões arquiteturais |

## Referências

- [02-arquitetura.md](../02-arquitetura.md)
- [06-qualidade-e-testes.md](../06-qualidade-e-testes.md)
