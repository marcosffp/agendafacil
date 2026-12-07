# Evidências M4 - BDD

Execução no Docker (container `eclipse-temurin:21.0.13_9-jdk-noble`). Histórico: primeira execução na branch `m4-bdd`; regeneradas na branch `marcosffp/m6` (2026-12-07) depois da revisão do M4 (C8 e C9, linguagem do negócio no C1 e um único "Quando" no C4); **regeneradas de novo na branch `marcosffp/validacao` (2026-12-07) depois da revisão de 2026-12-07**: C3 passou a esquema com os dois sentidos do horário encostado, C7 passou a avançar o relógio antes da nova tentativa e a redação dos cenários foi padronizada (ver [docs/bdd.md](../../docs/bdd.md)). Na `v1.1` a funcionalidade de `exemplo.feature` passou a se chamar "Consulta de serviços (RF01)". **Regeneradas pela última vez em 2026-12-07 (branch `marcosffp/correcao`, versão final `v1.2`)**, depois de completar a cobertura de RN01 e RN05 (C6 passou a esquema com "sem nome" e "sem contato"; entrou o C10, cancelamento de agendamento inexistente). O relatório HTML, o log do Cucumber e o print 02 vêm de `docker compose run --rm test test -Dtest=RunCucumberTest`; o `m4-testes.log` e o print 03, de `docker compose run --rm test` (suíte completa). O cabeçalho de cada log diz o comando. As versões anteriores destes arquivos estão no histórico do Git.

## Prints

| Print | O que mostra |
| --- | --- |
| [prints/00-resumo-cucumber.png](prints/00-resumo-cucumber.png) | Cabeçalho do relatório HTML do Cucumber: `100% (17 / 17) passed` |
| [prints/01-relatorio-cucumber.png](prints/01-relatorio-cucumber.png) | Captura de tela do relatório HTML com as 3 funcionalidades expandidas (todos os cenários, exemplos e passos aprovados) |
| [prints/02-execucao-cucumber.png](prints/02-execucao-cucumber.png) | Saída do terminal de `-Dtest=RunCucumberTest`: cada passo com ✔ e `Tests run: 17, Failures: 0` |
| [prints/03-suite-completa.png](prints/03-suite-completa.png) | Suíte completa (`docker compose run --rm test`): `Tests run: 176, Failures: 0, Errors: 0`, `BUILD SUCCESS` |

![Resumo do relatório do Cucumber](prints/00-resumo-cucumber.png)

Os prints 00 e 01 são capturas de tela do próprio `cucumber-report.html` (expandido); 02 e 03 são prints em janela de terminal com as saídas reais registradas nesta pasta (o cabeçalho de cada print diz o arquivo de origem).

## Saídas em texto


| Arquivo | Conteúdo |
| --- | --- |
| [cucumber-report.html](cucumber-report.html) | Relatório HTML do Cucumber (cópia de `target/cucumber-report.html`): 3 funcionalidades: os 10 cenários de criação e cancelamento (16 execuções com os exemplos) e o cenário de consulta de serviços (RF01), todos aprovados |
| [m4-bdd-terminal.log](m4-bdd-terminal.log) | Saída do Cucumber na execução acima: cada passo com ✔ e o resumo `Tests run: 17, Failures: 0` |
| [m4-testes.log](m4-testes.log) | Resumo da suíte completa no Docker: 176 testes passando (159 fora do Cucumber, 16 execuções dos cenários BDD e o cenário de consulta de serviços) |

## Contraprova

Executada em 2026-12-07 (contraprovas 1 a 5 antes do C10 e do novo exemplo do C6, por isso `Tests run: 15`; 6 e 7 depois, com `Tests run: 17`). Cada regressão foi aplicada numa **cópia descartável** do projeto (fora do repositório), e só o `RunCucumberTest` foi executado no Docker. O repositório não foi alterado (`git diff -- src/main` vazio).

Para os dois pontos revisados (C7 e C3), a mesma regressão foi executada também contra os cenários **anteriores** à revisão, para mostrar a diferença.

### 1. C7 - o segundo cancelamento regrava `cancelledAt`, mas ainda responde 409

Alteração temporária em `CancelamentoDeAgendamento.java`: `@Transactional(noRollbackFor = AlreadyCancelledException.class)` e `atualizacao.cancelar(agendamento);` logo antes de `throw new AlreadyCancelledException(...)`. O cliente continua recebendo 409, mas a data do cancelamento é trocada e gravada.

Cenários anteriores (relógio sempre parado em 09:00): a regressão **passa despercebida**, porque a regravação grava o mesmo 09:00.

```text
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.544 s -- in com.agendafacil.bdd.RunCucumberTest
```

Cenários atuais (o relógio avança 30 minutos antes da nova tentativa):

```text
  ✘ E o agendamento deve continuar cancelado com a data do primeiro cancelamento # com.agendafacil.bdd.AgendamentoSteps.continuaCanceladoComDataDoPrimeiroCancelamento()
        expected: 2027-03-01T09:00 (java.time.LocalDateTime)
         but was: 2027-03-01T09:30 (java.time.LocalDateTime)
[ERROR] Tests run: 15, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 5.422 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 2. C3 - conflito inclusivo no início (`a.startAt <= :fim` em `AppointmentRepository.findAtivosQueSobrepoem`)

Um horário que **termina** quando o existente começa (09:00–10:00 contra 10:00–11:00) passa a ser tratado como conflito.

Cenários anteriores (C3 só com 11:00): **passa despercebida** no BDD.

```text
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.408 s -- in com.agendafacil.bdd.RunCucumberTest
```

Cenários atuais: falha o exemplo 09:00 (`agendamento.feature:46`).

```text
  ✘ Então o sistema deve confirmar o agendamento com status 201           # com.agendafacil.bdd.AgendamentoSteps.deveConfirmarOAgendamento(int)
        expected: 201
         but was: 409
[ERROR] Tests run: 15, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 5.480 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 3. C3 - conflito inclusivo no fim (`a.endAt >= :inicio`)

Um horário que **começa** quando o existente termina (11:00–12:00) passa a conflitar. Falha o exemplo 11:00 (`agendamento.feature:45`):

```text
  ✘ Então o sistema deve confirmar o agendamento com status 201           # com.agendafacil.bdd.AgendamentoSteps.deveConfirmarOAgendamento(int)
        expected: 201
         but was: 409
[ERROR] Tests run: 15, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 5.467 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 4. C4 - cancelados voltam a ocupar o horário (`where (a.status <> :cancelado or a.status = :cancelado)`)

```text
  ✘ E o horário das "10:00" de amanhã deve aparecer na disponibilidade    # com.agendafacil.bdd.AgendamentoSteps.horarioDeveAparecerNaDisponibilidade(java.lang.String,java.time.LocalDate)
[ERROR] Tests run: 15, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 5.566 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 5. C5 - sem a checagem de data passada na criação (`if (false)` no lugar de `if (novo.startAt().isBefore(agora))`)

Falham os dois exemplos (ontem às 10:00 e hoje às 08:30):

```text
  ✘ Então o sistema deve rejeitar a solicitação com status 400            # com.agendafacil.bdd.AgendamentoSteps.deveRejeitar(int)
        expected: 400
         but was: 201
[ERROR] Tests run: 15, Failures: 2, Errors: 0, Skipped: 0, Time elapsed: 5.559 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 6. C6 - nome deixa de ser obrigatório (sem `@NotBlank` em `clientName`, `CreateAppointmentRequest.java`)

Falha o exemplo "sem nome" (`agendamento.feature`): o pedido não é mais rejeitado na validação e estoura no banco (500).

```text
  ✘ Então o sistema deve rejeitar a solicitação com status 400                      # com.agendafacil.bdd.AgendamentoSteps.deveRejeitar(int)
        expected: 400
        but was: 500
[ERROR] Tests run: 17, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 9.855 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 7. C10 - agendamento inexistente tratado como já cancelado (`AlreadyCancelledException` no lugar de `AppointmentNotFoundException`, `CancelamentoDeAgendamento.java`)

```text
  ✘ Então o sistema deve rejeitar a solicitação com status 404                  # com.agendafacil.bdd.AgendamentoSteps.deveRejeitar(int)
        expected: 404
        but was: 409
[ERROR] Tests run: 17, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 9.849 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

## Estabilidade depois da revisão de 2026-12-07

Três execuções seguidas no mesmo container, cada uma com `-Dtest="RunCucumberTest,InjecaoDeFalhasTest#fi5*"`. Nessa combinação o FI5 roda **antes** do Cucumber, na ordem inversa da suíte completa, o que também mostra que o relógio avançado no C7 e os spies do FI5 não vazam de um teste para outro.

```text
== execução 1 (07:23:31)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.246 s -- in Fault Injection (M5)
[INFO] Tests run: 15, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.274 s -- in com.agendafacil.bdd.RunCucumberTest
[INFO] BUILD SUCCESS
== execução 2 (07:23:41)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.397 s -- in Fault Injection (M5)
[INFO] Tests run: 15, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.496 s -- in com.agendafacil.bdd.RunCucumberTest
[INFO] BUILD SUCCESS
== execução 3 (07:23:50)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.361 s -- in Fault Injection (M5)
[INFO] Tests run: 15, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.345 s -- in com.agendafacil.bdd.RunCucumberTest
[INFO] BUILD SUCCESS
```
