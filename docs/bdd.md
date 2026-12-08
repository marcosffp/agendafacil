# BDD - Cenários de comportamento (Macro 4)

Cenários escritos em Gherkin, em português (`# language: pt`), executados com Cucumber 8.1 sobre a aplicação real (Spring Boot em porta aleatória, H2 em memória, `RestTestClient`).

O enunciado pede no mínimo 3 cenários (sucesso, falha e regra de negócio). Entregamos **10** de criação e cancelamento (C1 a C10; com o cenário de consulta de serviços da RF01, descrito abaixo, são 11 no total), para que toda regra documentada da criação e do cancelamento (RN01 a RN07 e as decisões 2 e 3) tenha pelo menos um cenário. Com os exemplos dos esquemas, são 16 execuções.

## Onde está

| Item | Arquivo |
| --- | --- |
| Criação (C1, C2, C3, C5, C6, C8, C9) | [src/test/resources/features/agendamento.feature](../src/test/resources/features/agendamento.feature) |
| Cancelamento (C4, C7, C10) | [src/test/resources/features/cancelamento.feature](../src/test/resources/features/cancelamento.feature) |
| Steps de agendamento e cancelamento | [src/test/java/com/agendafacil/bdd/AgendamentoSteps.java](../src/test/java/com/agendafacil/bdd/AgendamentoSteps.java) |
| Step do serviço e hook de limpeza | [src/test/java/com/agendafacil/bdd/ServicoSteps.java](../src/test/java/com/agendafacil/bdd/ServicoSteps.java) |
| Configuração Spring do Cucumber | [src/test/java/com/agendafacil/bdd/CucumberSpringConfiguration.java](../src/test/java/com/agendafacil/bdd/CucumberSpringConfiguration.java) |
| Executor (JUnit Platform Suite) | [src/test/java/com/agendafacil/bdd/RunCucumberTest.java](../src/test/java/com/agendafacil/bdd/RunCucumberTest.java) |

O cenário de `exemplo.feature` ("Consultar os serviços cadastrados", funcionalidade "Consulta de serviços (RF01)") nasceu no M1 para validar a pilha. Na `v1.1`, a descrição técnica da funcionalidade foi trocada por uma narrativa de negócio (Como cliente / Quero ver os serviços oferecidos / Para escolher o que agendar); os passos e as verificações não mudaram. Ele continua **fora** da contagem dos 10 cenários, que cobrem a criação e o cancelamento.

## Cenários

| Cenário | Tipo | Regra | Dado | Quando | Então |
| --- | --- | --- | --- | --- | --- |
| C1 Agendar com sucesso em horário livre | sucesso | RN07 | serviço de 60 min | Ana pede amanhã às 10:00 | 201 confirmado, termina às 11:00, 1 ativo amanhã (o passo de confirmação confere também, no banco, o status `CONFIRMED` e a ausência de `PENDING`) |
| C2 Rejeitar horário conflitante (esquema: 10:00 exata, 10:30 começa durante, 09:30 termina durante) | falha e regra | RN04 | agendamento ativo amanhã às 10:00 | outro cliente pede o horário do exemplo | 409 `TIME_CONFLICT`, "Horário não está disponível", continua 1 ativo |
| C3 Aceitar horário encostado em outro agendamento (esquema: 11:00 começa quando o existente termina, 09:00 termina quando o existente começa) | sucesso e regra | decisão 3 | agendamento ativo amanhã das 10:00 às 11:00 | outro cliente pede o horário do exemplo | 201 `CONFIRMED`, o novo termina exatamente no limite do existente (12:00 ou 10:00), 2 ativos amanhã |
| C4 Cancelar agendamento e liberar o horário | sucesso e regra | RN06 | agendamento ativo amanhã às 10:00 | o cliente cancela | 200 `CANCELLED` com `cancelledAt`; 10:00 volta à disponibilidade; outro cliente consegue agendar 10:00 (201, 1 ativo) |
| C5 Rejeitar data passada (esquema: ontem 10:00, hoje 08:30) | falha e regra | RN03 | relógio em 2027-03-01 09:00 | um cliente pede um horário já passado | 400 `PAST_DATE`, nada gravado |
| C6 Rejeitar agendamento sem nome ou sem contato (esquema: sem `clientName`, sem `clientContact`) | falha | RN01 | serviço de 60 min | cliente pede sem o campo do exemplo | 400 `VALIDATION_ERROR`, "clientName: é obrigatório" ou "clientContact: é obrigatório", nada gravado |
| C7 Rejeitar cancelamento repetido | falha e regra | RN05 | agendamento cancelado às 09:00 (a resposta e o banco registram `cancelledAt` = 09:00) e, depois, passam-se 30 minutos | o cliente tenta cancelar de novo, às 09:30 | 409 `ALREADY_CANCELLED`; continua cancelado com `cancelledAt` = 09:00 (o do primeiro cancelamento, e não o horário da nova tentativa) e nenhum registro novo |
| C8 Rejeitar serviço não cadastrado | falha e regra | RN02 | serviço de 60 min | cliente pede um serviço que não existe | 404 `SERVICE_NOT_FOUND`, nada gravado |
| C9 Rejeitar fora do horário de funcionamento (esquema: 07:30 começa antes da abertura, 17:30 termina depois do fechamento) | falha e regra | decisão 2 | serviço de 60 min | um cliente pede o horário do exemplo | 400 `OUTSIDE_BUSINESS_HOURS`, nada gravado |
| C10 Rejeitar cancelamento de agendamento inexistente | falha e regra | RN05 | agendamento ativo amanhã às 10:00 | o cliente tenta cancelar um id que não existe | 404 `APPOINTMENT_NOT_FOUND`; o agendamento existente continua `CONFIRMED`, sem `cancelledAt`, e nenhum registro novo |

### Cobertura das regras

| Regra | Cenário |
| --- | --- |
| RN01 nome e contato | C6 (os dois campos: sem nome e sem contato) |
| RN02 serviço cadastrado | C8 |
| RN03 sem data passada | C5 (inclusive "hoje, antes do agora") |
| RN04 sem conflito | C2 (três formas de sobreposição) |
| RN05 cancelar só ativo | C7 (já cancelado, 409) e C10 (inexistente, 404) |
| RN06 liberar horário | C4 (disponibilidade e nova criação) |
| RN07 confirmar após validar | C1 comprova o resultado da confirmação (201, `CONFIRMED` na resposta e no banco, nenhum `PENDING`); C5, C6, C8 e C9 comprovam o outro lado da regra: quando uma validação falha, o pedido é rejeitado e **nada é gravado** (passo "nenhum agendamento deve ter sido gravado", que confere `count() == 0`) |
| Decisão 2 horário de funcionamento | C9 (antes da abertura e depois do fechamento) |
| Decisão 3 encostar não é conflito | C3 (nos dois sentidos: começar quando o outro termina e terminar quando o outro começa) |

A agenda única (decisão 1) e o cancelamento de horário passado (decisão 6) estão cobertos pelos testes de integração do M3 (`AppointmentCreationTest`, `AppointmentCancelTest`); a concorrência (decisão 7), pelo `ConcorrenciaTest`. São decisões técnicas da equipe, com pouco valor como especificação para o usuário.

## Como os steps funcionam

- **Ações pela API real.** Todo "Dado que existe um agendamento ativo" e todo "Quando" fazem `POST /appointments` ou `PATCH /appointments/{id}/cancel` pelo `RestTestClient`, ou seja, passam por validação, `ReservaDeHorario`, transação e tratador de erros. Só o serviço do `Contexto` é criado direto pelo repositório.
- **Verificações em três níveis.** Os "Então" conferem o status HTTP, o `code` e a `message` do corpo de erro, e o estado no banco por consulta nova ao repositório (quantidade de ativos no dia, status gravado, ausência de `PENDING`, `cancelledAt` inalterado).
- **Linguagem do negócio no `.feature`, detalhes técnicos no step.** O BDD descreve o comportamento do ponto de vista do usuário, numa linguagem que o PO consegue ler. Por isso o `.feature` diz "o sistema deve confirmar o agendamento", e não "gravado como `CONFIRMED`" ou "nenhum `PENDING`": `PENDING` é um estado interno que só existe dentro da transação. Essas conferências continuam sendo feitas, dentro do step `deveConfirmarOAgendamento`. Os status HTTP e os códigos de erro ficam no `.feature` porque, numa API, eles fazem parte do contrato que o cliente vê (`docs/contrato.md`).
- **Um comportamento por cenário.** Cada cenário tem uma única ação ("Quando"). No C4, a nova solicitação depois do cancelamento é um resultado esperado ("E outro cliente deve conseguir agendar..."), como no exemplo do enunciado ("E deve liberar o horário para uma nova solicitação").
- **Banco limpo antes de cada cenário.** O hook `@Before` de `ServicoSteps` chama a rotina comum `LimpezaDoBanco` (a mesma dos testes de integração). Os steps não usam `@Transactional`, para que commits e rollbacks sejam os reais.
- **Datas relativas pelo `Clock`.** "hoje", "amanhã" e "ontem" são um tipo de parâmetro do Cucumber (`@ParameterType("hoje|amanhã|ontem")`) calculado com `LocalDate.now(clock)`, usando o mesmo `Clock` da aplicação, parado em 2027-03-01T09:00 (America/Sao_Paulo). Nunca é usado `LocalDate.now()` sem o relógio, então os cenários não dependem do dia em que rodam.
- **Tempo que passa, quando o cenário precisa.** Nos testes, o `Clock` da aplicação é o `RelogioDeTeste` (`src/test/java/com/agendafacil/support/`), que começa em 2027-03-01T09:00 e pode ser avançado por um passo ("passaram-se 30 minutos desde o cancelamento", no C7). Ele volta às 09:00 no hook `@Before` de cada cenário, então nenhum cenário herda o relógio de outro. Sem isso, com o relógio sempre parado, um segundo cancelamento que regravasse o `cancelledAt` gravaria o mesmo valor, e a conferência da data não provaria nada.
- **"Um cliente" × "outro cliente".** "Outro cliente" só aparece quando o `Dado` já criou o agendamento de outra pessoa (C2, C3, C4); sem agendamento anterior (C5, C9), o passo é "um cliente solicita...". Os dois passos fazem a mesma requisição.
- **Mesmo contexto Spring dos testes de integração.** `CucumberSpringConfiguration` usa as mesmas anotações da `IntegrationTestBase`, e o Spring reaproveita o contexto em cache.

## Como rodar

```bash
# Docker
docker compose run --rm test test -Dtest=RunCucumberTest

# Sem Docker
./mvnw test -Dtest=RunCucumberTest        # Linux / macOS
mvnw.cmd test -Dtest=RunCucumberTest      # Windows
```

O relatório HTML é gerado em `target/cucumber-report.html` a cada execução.

## Evidências

Execução no Docker (`docker compose run --rm test test -Dtest=RunCucumberTest`, 2026-12-07). Relatório HTML do Cucumber: 11 cenários (os 10 de criação e cancelamento e o de RF01), que viram 17 execuções contando os exemplos, todas aprovadas:

![Resumo do relatório do Cucumber: 100% (17/17) passed](../evidencias/bdd/prints/00-resumo-cucumber.png)

| Print | O que mostra |
| --- | --- |
| [01-relatorio-cucumber.png](../evidencias/bdd/prints/01-relatorio-cucumber.png) | Captura do relatório HTML do Cucumber com as 3 funcionalidades expandidas: cada cenário, cada exemplo e cada passo aprovado |
| [02-execucao-cucumber.png](../evidencias/bdd/prints/02-execucao-cucumber.png) | Saída do terminal (plugin `pretty`): cada passo com ✔ e `Tests run: 17, Failures: 0` |
| [03-suite-completa.png](../evidencias/bdd/prints/03-suite-completa.png) | Suíte completa na `v1.2.1`: `Tests run: 186, Failures: 0, Errors: 0` e `BUILD SUCCESS` |

Arquivos de origem: [cucumber-report.html](../evidencias/bdd/cucumber-report.html) (abrir no navegador), [m4-bdd-terminal.log](../evidencias/bdd/m4-bdd-terminal.log) e [m4-testes.log](../evidencias/bdd/m4-testes.log). A contraprova (regressões temporárias que os cenários detectam) está em [evidencias/bdd/README.md](../evidencias/bdd/README.md#contraprova).

## Contraprova: os cenários detectam a regressão

Para mostrar que os cenários não passam "por acaso", regressões foram introduzidas temporariamente no código de produção, numa cópia descartável do projeto, e só o `RunCucumberTest` foi executado no Docker. Nenhuma alteração foi versionada. Trechos em [evidencias/bdd/README.md](../evidencias/bdd/README.md#contraprova); o log de cada contraprova (com o `diff` da alteração e a saída sem cortes) está em [evidencias/bdd/contraprovas/](../evidencias/bdd/contraprovas/).

| Regressão temporária | Cenário que detecta | Antes da revisão que acrescentou o cenário ou o exemplo |
| --- | --- | --- |
| O segundo cancelamento regrava `cancelledAt` (e faz commit), mas ainda responde 409 | C7: `cancelledAt` esperado 09:00, obtido 09:30 | **não detectada**: com o relógio parado, a regravação gravava o mesmo 09:00 |
| Conflito inclusivo no início (`startAt <= :fim`): um horário que **termina** quando o outro começa passa a conflitar | C3, exemplo 09:00: esperado 201, obtido 409 | **não detectada**: o C3 só tinha o exemplo 11:00 (a suíte de integração detectava) |
| Conflito inclusivo no fim (`endAt >= :inicio`): um horário que **começa** quando o outro termina passa a conflitar | C3, exemplo 11:00: esperado 201, obtido 409 | detectada |
| Cancelados voltam a ocupar o horário | C4: o horário das 10:00 não aparece na disponibilidade | detectada |
| Sem a checagem de data passada na criação | C5, os dois exemplos: esperado 400, obtido 201 | detectada |
| Nome deixa de ser obrigatório (sem `@NotBlank` em `clientName`) | C6, exemplo "sem nome": esperado 400, obtido 500 | **não detectada** no BDD: o C6 só tinha "sem contato" (a suíte de integração detectava) |
| Agendamento inexistente tratado como já cancelado (409 no lugar de 404) | C10: esperado 404, obtido 409 | **não detectada** no BDD: não havia cenário de cancelamento inexistente (a suíte de integração detectava) |
