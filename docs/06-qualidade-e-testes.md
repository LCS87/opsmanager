# 06 — Qualidade e testes

## 1. Estratégia

- **TDD (red → green → refactor)** como prática padrão no backend, começando pelo domínio (máquina de estados, SLA, ciclo de vida de ativo, convites) e pelos casos de uso.
- **Pirâmide de testes adaptada (testing trophy):** muitos testes de domínio rápidos e determinísticos, testes de integração reais com Testcontainers para persistência/segurança/cache, poucos testes de ponta a ponta (E2E) cobrindo o fluxo crítico.
- **Regras arquiteturais como teste:** ArchUnit impede que a arquitetura definida em [02-arquitetura.md](02-arquitetura.md) se degrade.
- **Cobertura com propósito:** gate de 80% em linhas e branches nos pacotes `domain` e `application`; cobertura não é meta em si, mas ausência de teste em regra de negócio bloqueia o PR.

## 2. Ferramentas

| Camada | Ferramentas |
| --- | --- |
| Backend — unidade | JUnit 5, AssertJ, Mockito (apenas para portas), `java.time.Clock` injetável |
| Backend — integração | `@SpringBootTest`, MockMvc, Testcontainers (PostgreSQL 17, Redis 7.4), Flyway |
| Backend — arquitetura | ArchUnit 1.x |
| Backend — cobertura | JaCoCo (relatório no CI + gate) |
| Backend — contrato/documentação | springdoc-openapi + validação do OpenAPI gerado |
| Frontend — unidade/componentes | Vitest, Angular Testing Library, MSW ou `HttpTestingController` |
| Frontend — E2E | Playwright (fluxo crítico, em navegador real) |
| Performance | k6 (Fase 5) |
| Mutação (opcional) | PIT para o domínio de `serviceorders` |

## 3. Testes de backend por tipo

### 3.1 Unidade — domínio (sem Spring)

- Sem contexto Spring, sem banco: execução em milissegundos.
- `Clock` fixo para prazos de SLA e timestamps determinísticos.
- **Máquina de estados:** teste parametrizado (JUnit `@ParameterizedTest` + `@MethodSource`) cobrindo a matriz completa `ação × estado × ator`, verificando transições válidas, exceções para inválidas e efeitos colaterais (timestamps, histórico, prazos).
- **SLA:** cálculo de prazos por prioridade, violação, atraso, recálculo na mudança de prioridade, reabertura mantendo prazo.
- **Ativo:** transições, bloqueio de baixa com OS aberta, imutabilidade de `RETIRED`.
- **Organização/membros:** regra do último admin, convites expirados/revogados/aceitos, papéis permitidos.
- **Value objects:** validações de e-mail, documento, senha, `OrderNumber`.

Exemplo de teste de domínio (escrito antes da implementação):

```java
@ParameterizedTest
@CsvSource({
    "OPEN,          START,    IN_PROGRESS",
    "OPEN,          CANCEL,   CANCELED",
    "IN_PROGRESS,   WAIT,     WAITING",
    "WAITING,       RESUME,   IN_PROGRESS",
    "IN_PROGRESS,   RESOLVE,  RESOLVED",
    "RESOLVED,      CLOSE,    CLOSED",
    "RESOLVED,      REOPEN,   IN_PROGRESS"
})
void devePermitirTransicoesValidas(OrderStatus atual, OrderAction acao, OrderStatus esperado) {
    var order = ServiceOrderFixture.em(atual).build();

    order.execute(acao, ActorFixture.manager(), "nota");

    assertThat(order.status()).isEqualTo(esperado);
}
```

### 3.2 Unidade — aplicação

- Casos de uso com portas mockadas (Mockito): orquestração, autorização por papel, publicação de `AuditEvent`, chamadas a portas de outros módulos.
- `@WebMvcTest` + Spring Security Test para controllers: validação de DTOs, status HTTP, formato `ProblemDetail`, `@PreAuthorize`.

### 3.3 Integração — infraestrutura e fluxo completo

- Testcontainers com PostgreSQL 17 e Redis 7.4 reais (sem H2 — dialect e recursos são diferentes).
- **Padrão singleton/reuse:** containers estáticos compartilhados entre classes de teste para manter o build rápido; `@DynamicPropertySource` conecta a aplicação.
- **Flyway** roda em cada contexto de teste: migrações são testadas de fato (inclusive constraints e índices).
- Cenários:
  - Persistência de cada agregado e mapeamentos (JPA ⇄ domínio).
  - **Isolamento multi-tenant:** duas organizações, verificação de leitura/escrita/lista/dashboards/exportação (ver checklist em [05](05-seguranca-e-multi-tenancy.md#44-testes-obrigatórios-de-isolamento)).
  - **RBAC:** matriz de endpoints × papéis via MockMvc (permitido/negado).
  - **Autenticação:** login, refresh com rotação, reuso revogando família, logout, rate limit, switch-organization.
  - **Sequência de número da OS:** concorrência (duas threads) gerando números únicos.
  - **Auditoria:** registro gravado na mesma transação; rollback da operação não deixa auditoria órfã; `before/after` sanitizados.
  - **Cache:** hit/miss, invalidação por versão após mutação, fallback quando o Redis está fora.
  - **Dashboards:** massa de dados conhecida com resultados esperados para cada consulta SQL.
  - **Exportação CSV:** escaping, cabeçalhos, filtros e visibilidade.
- Limpeza: `@Sql` de truncate ou `DatabaseCleaner` entre testes; nunca depender de ordem de execução.

### 3.4 Arquitetura (ArchUnit)

Testes em `shared.architecture.ArchitectureTest`:

- `domain` não depende de `application`, `infrastructure`, `presentation`, Spring, JPA, Jackson.
- `application` não depende de `infrastructure`, `presentation`.
- `presentation` não depende de `infrastructure`, `domain`.
- Nenhum módulo acessa `..infrastructure..` ou `..presentation..` de outro módulo (R4).
- `shared` não depende de módulos de negócio.
- Entidades `@Entity` residem apenas em `..infrastructure.persistence..` e não são usadas fora.
- Controllers não dependem de `Repository` do Spring Data.
- Nomes: `*Controller`, `*UseCase`, `*Repository` (adapter), `*Mapper` respeitam pacotes.

### 3.5 Cobertura

- JaCoCo com gate de **80% de linhas e 80% de branches** nos pacotes `*.domain.*` e `*.application.*`.
- Relatório publicado como artefato do CI; exclusões explícitas apenas para classes de configuração e `*Application`.

## 4. Testes de frontend

| Nível | Escopo | Ferramentas |
| --- | --- | --- |
| Unidade | Serviços (auth, api), guards, interceptors, pipes | Vitest + `HttpTestingController` |
| Componentes | Formulários (validação, erros), listas (filtros, paginação), timeline, dashboard (cards e gráficos) | Vitest + Angular Testing Library |
| E2E | Fluxo crítico completo | Playwright |

**Fluxos E2E obrigatórios (Fase 5):**

1. Cadastro de organização → login → dashboard vazio.
2. Admin convida gestor; convidado aceita o convite e entra na organização.
3. Gestor cadastra ativo e abre OS; agente atribui a si, comenta e resolve; solicitante confirma (fecha).
4. Indicadores refletem a OS resolvida (MTTR, aderência ao SLA, contadores).
5. Auditoria exibe as alterações com antes/depois.
6. Usuário de outra organização não acessa recursos da primeira (via URL direta → 404).

Estratégia: E2E roda contra a stack completa (backend + PostgreSQL + Redis + frontend build servido estaticamente) no CI em um job dedicado; dados determinísticos criados via API/seed.

## 5. Performance

- k6 na Fase 5 com cenários:
  - Listagem de ordens com filtros (50 VUs, 2 min): p95 ≤ 300 ms, taxa de erro < 1%.
  - Dashboard overview com cache aquecido: p95 ≤ 200 ms; frio: p95 ≤ 800 ms.
  - Criação de OS concorrente: sem números duplicados, taxa de erro < 1%.
- Massa: 1 organização, 200 usuários, 2.000 ativos, 50.000 ordens.
- Resultados registrados no README da Fase 5.

## 6. Qualidade contínua

- CI (ver [07-devops-ci-cd.md](07-devops-ci-cd.md)): `./mvnw spotless:check && ./mvnw verify` (testes + ArchUnit + JaCoCo gate) e `npm run format:check && npm run lint && npm run test:ci && npm run build`.
- Dependabot semanal para Maven, npm e GitHub Actions.
- Análise estática: Checkstyle/Spotless (formatação) no backend; ESLint + Prettier no frontend.
- Toda correção de bug nasce com um teste que o reproduz.
