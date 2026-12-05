# BDD - Cenários de comportamento (Macro 4)

Cenários escritos em Gherkin, em português (`# language: pt`), executados com Cucumber 8.1 sobre a aplicação real (Spring Boot em porta aleatória, H2 em memória, `RestTestClient`).

O enunciado pede no mínimo 3 cenários (sucesso, falha e regra de negócio). Entregamos **7**, para que toda regra documentada da criação e do cancelamento tenha pelo menos um cenário. Com os exemplos dos esquemas, são 10 execuções.

## Onde está

| Item | Arquivo |
| --- | --- |
| Criação (C1, C2, C3, C5, C6) | [src/test/resources/features/agendamento.feature](../src/test/resources/features/agendamento.feature) |
| Cancelamento (C4, C7) | [src/test/resources/features/cancelamento.feature](../src/test/resources/features/cancelamento.feature) |
| Steps de agendamento e cancelamento | [src/test/java/com/agendafacil/bdd/AgendamentoSteps.java](../src/test/java/com/agendafacil/bdd/AgendamentoSteps.java) |
| Step do serviço e hook de limpeza | [src/test/java/com/agendafacil/bdd/ServicoSteps.java](../src/test/java/com/agendafacil/bdd/ServicoSteps.java) |
| Configuração Spring do Cucumber | [src/test/java/com/agendafacil/bdd/CucumberSpringConfiguration.java](../src/test/java/com/agendafacil/bdd/CucumberSpringConfiguration.java) |
| Executor (JUnit Platform Suite) | [src/test/java/com/agendafacil/bdd/RunCucumberTest.java](../src/test/java/com/agendafacil/bdd/RunCucumberTest.java) |

O cenário `exemplo.feature` (consultar serviços) é do M1 e ficou como teste da pilha; ele não conta entre os 7.

## Cenários

| Cenário | Tipo | Regra | Dado | Quando | Então |
| --- | --- | --- | --- | --- | --- |
| C1 Agendamento com sucesso | sucesso | RN07 | serviço de 60 min | Ana pede amanhã às 10:00 | 201 `CONFIRMED`, termina às 11:00, gravado `CONFIRMED`, nenhum `PENDING`, 1 ativo amanhã |
| C2 Rejeitar horário conflitante (esquema: 10:00 exata, 10:30 começa durante, 09:30 termina durante) | falha e regra | RN04 | agendamento ativo amanhã às 10:00 | outro cliente pede o horário do exemplo | 409 `TIME_CONFLICT`, "Horário não está disponível", continua 1 ativo |
| C3 Aceitar horário encostado no fim de outro | sucesso e regra | decisão 3 | agendamento ativo amanhã às 10:00 | outro cliente pede 11:00 | 201 `CONFIRMED`, 2 ativos amanhã |
| C4 Cancelar libera o horário | sucesso e regra | RN06 | agendamento ativo amanhã às 10:00 | o cliente cancela; depois outro cliente pede 10:00 | 200 `CANCELLED` com `cancelledAt`; 10:00 volta à disponibilidade; o novo pedido recebe 201 e há 1 ativo |
| C5 Rejeitar data passada (esquema: ontem 10:00, hoje 08:30) | falha e regra | RN03 | relógio em 2027-03-01 09:00 | cliente pede um horário já passado | 400 `PAST_DATE`, nada gravado |
| C6 Rejeitar agendamento sem contato | falha | RN01 | serviço de 60 min | cliente pede sem `clientContact` | 400 `VALIDATION_ERROR`, "clientContact: é obrigatório", nada gravado |
| C7 Rejeitar cancelamento repetido | falha e regra | RN05 | agendamento já cancelado | o cliente cancela de novo | 409 `ALREADY_CANCELLED`, continua cancelado com o mesmo `cancelledAt` |

### Cobertura das regras

| Regra | Cenário |
| --- | --- |
| RN01 nome e contato | C6 |
| RN03 sem data passada | C5 (inclusive "hoje, antes do agora") |
| RN04 sem conflito | C2 (três formas de sobreposição) |
| RN05 cancelar só ativo | C7 |
| RN06 liberar horário | C4 (disponibilidade e nova criação) |
| RN07 confirmar após validar | C1 (resposta, banco e ausência de `PENDING`) |
| Decisão 3 encostar não é conflito | C3 |

RN02 (serviço inexistente), o horário de funcionamento (decisão 2), a agenda única (decisão 1) e o cancelamento de horário passado (decisão 6) estão cobertos pelos testes de integração do M3 (`AppointmentCreationTest`, `AppointmentCancelTest`); a concorrência (decisão 7), pelo `ConcorrenciaTest`.

## Como os steps funcionam

- **Ações pela API real.** Todo "Dado que existe um agendamento ativo" e todo "Quando" fazem `POST /appointments` ou `PATCH /appointments/{id}/cancel` pelo `RestTestClient`, ou seja, passam por validação, `ReservaDeHorario`, transação e tratador de erros. Só o serviço do `Contexto` é criado direto pelo repositório.
- **Verificações em três níveis.** Os "Então" conferem o status HTTP, o `code` e a `message` do corpo de erro, e o estado no banco por consulta nova ao repositório (quantidade de ativos no dia, status gravado, ausência de `PENDING`, `cancelledAt` inalterado).
- **Banco limpo antes de cada cenário.** O hook `@Before` de `ServicoSteps` chama a rotina comum `LimpezaDoBanco` (a mesma dos testes de integração). Os steps não usam `@Transactional`, para que commits e rollbacks sejam os reais.
- **Datas relativas pelo `Clock`.** "hoje", "amanhã" e "ontem" são um tipo de parâmetro do Cucumber (`@ParameterType("hoje|amanhã|ontem")`) calculado com `LocalDate.now(clock)`, usando o mesmo bean `Clock` fixo da aplicação (2027-03-01T09:00, America/Sao_Paulo). Nunca é usado `LocalDate.now()` sem o relógio, então os cenários não dependem do dia em que rodam.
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

- [evidencias/bdd/cucumber-report.html](../evidencias/bdd/cucumber-report.html): relatório HTML do Cucumber (abrir no navegador)
- [evidencias/bdd/m4-bdd-terminal.log](../evidencias/bdd/m4-bdd-terminal.log): saída do terminal com cada passo marcado como aprovado
- [evidencias/bdd/m4-testes.log](../evidencias/bdd/m4-testes.log): suíte completa com 162 testes passando
