# Evidências M4 - BDD

Execução no Docker (container `eclipse-temurin:21.0.13_9-jdk-noble`). Histórico: primeira execução na branch `m4-bdd`; regeneradas na branch `marcosffp/m6` (2026-12-07) depois da revisão do M4 (C8 e C9, linguagem do negócio no C1 e um único "Quando" no C4); **regeneradas de novo na branch `marcosffp/validacao` (2026-12-07) depois da revisão de 2026-12-07**: C3 passou a esquema com os dois sentidos do horário encostado, C7 passou a avançar o relógio antes da nova tentativa e a redação dos cenários foi padronizada (ver [docs/bdd.md](../../docs/bdd.md)). Na `v1.1` a funcionalidade de `exemplo.feature` passou a se chamar "Consulta de serviços (RF01)". **Regeneradas pela última vez em 2026-12-07 (branch `marcosffp/correcao`, `v1.2`)**, depois de completar a cobertura de RN01 e RN05 (C6 passou a esquema com "sem nome" e "sem contato"; entrou o C10, cancelamento de agendamento inexistente). O relatório HTML, o log do Cucumber e o print 02 vêm de `docker compose run --rm test test -Dtest=RunCucumberTest`; o `m4-testes.log` e o print 03, de `docker compose run --rm test` (suíte completa). O cabeçalho de cada log diz o comando. As versões anteriores destes arquivos estão no histórico do Git.

## Prints

| Print | O que mostra |
| --- | --- |
| [prints/00-resumo-cucumber.png](prints/00-resumo-cucumber.png) | Cabeçalho do relatório HTML do Cucumber: `100% (17 / 17) passed` |
| [prints/01-relatorio-cucumber.png](prints/01-relatorio-cucumber.png) | Captura de tela do relatório HTML com as 3 funcionalidades expandidas (todos os cenários, exemplos e passos aprovados) |
| [prints/02-execucao-cucumber.png](prints/02-execucao-cucumber.png) | Saída do terminal de `-Dtest=RunCucumberTest`: cada passo com ✔ e `Tests run: 17, Failures: 0` |
| [prints/03-suite-completa.png](prints/03-suite-completa.png) | Suíte completa (`docker compose run --rm test`) na `v1.2.1`: `Tests run: 186, Failures: 0, Errors: 0`, `BUILD SUCCESS` |

![Resumo do relatório do Cucumber](prints/00-resumo-cucumber.png)

Os prints 00 e 01 são capturas de tela do próprio `cucumber-report.html` (expandido). Os prints 02 e 03 **não são capturas de tela**: são as saídas reais registradas nesta pasta, mostradas numa janela no estilo de terminal pelo script [`evidencias/gerar-prints.mjs`](../gerar-prints.mjs), que só lê os arquivos (o cabeçalho de cada print diz o arquivo de origem). Para conferir, basta abrir o log correspondente ou rodar o mesmo comando.

## Saídas em texto

| Arquivo | Conteúdo |
| --- | --- |
| [cucumber-report.html](cucumber-report.html) | Relatório HTML do Cucumber (cópia de `target/cucumber-report.html`): 3 funcionalidades: os 10 cenários de criação e cancelamento (16 execuções com os exemplos) e o cenário de consulta de serviços (RF01), todos aprovados |
| [m4-bdd-terminal.log](m4-bdd-terminal.log) | Saída do Cucumber na execução acima: cada passo com ✔ e o resumo `Tests run: 17, Failures: 0` |
| [m4-testes.log](m4-testes.log) | Resumo da suíte completa no Docker na `v1.2.1`: 186 testes passando (169 fora do Cucumber, 16 execuções dos cenários BDD e o cenário de consulta de serviços) |
| [contraprovas/](contraprovas/) | Um log por contraprova (9 arquivos para as 7 contraprovas; a 1 e a 2 também contra os cenários anteriores): `diff` da alteração temporária e saída do Maven sem cortes a partir de `T E S T S` |

## Contraprova

Executadas de novo em 2026-12-07 (13:13 a 13:14), contra a `v1.2` e já com os 10 cenários atuais, e as contraprovas 6 e 7 às 10:36 do mesmo dia. Cada regressão foi aplicada numa **cópia descartável** do projeto (fora do repositório), e só o `RunCucumberTest` foi executado no Docker (`docker compose run --rm test test -Dtest=RunCucumberTest`). O repositório não foi alterado (`git diff -- src/main` vazio).

**Cada contraprova tem o log salvo** em [contraprovas/](contraprovas/): o cabeçalho traz o `diff` exato da alteração temporária (cópia contra o repositório) e, abaixo, a saída do Maven sem cortes a partir de `T E S T S`. Os trechos abaixo são copiados desses arquivos por script, sem edição (inclusive a indentação que o Cucumber dá às mensagens do AssertJ).

Como ler o total no fim de cada log: a linha da classe (`Tests run: 17 ... in com.agendafacil.bdd.RunCucumberTest`) conta as 17 execuções. O resumo final do Surefire (`Results:`) pode mostrar um número menor (`Tests run: 13` ou `9`), porque no resumo o Surefire agrupa as execuções que têm o mesmo nome: os exemplos de todos os esquemas se chamam `Example #1.1`, `Example #1.2`..., então os de esquemas diferentes viram um grupo só, listado como `Run 1: PASS`, `Run 2: ...`, e cada grupo conta como um teste. É comportamento do Surefire com o JUnit Platform do Cucumber, e não indica teste a menos.

As contraprovas foram executadas contra a `v1.2`. A `v1.2.1` mudou a leitura do corpo do `POST` (validação estrita da data e nome com ao menos uma letra ou um número), mas não os cenários nem os passos; a regressão da contraprova 6 (tirar o `@NotBlank`) continuaria sendo detectada da mesma forma.

Para os dois pontos revisados (C7 e C3), a mesma regressão foi executada também contra os cenários **anteriores** à revisão (features e steps do commit `17de4e3`, com 14 execuções), para mostrar a diferença.

### 1. C7 - o segundo cancelamento regrava `cancelledAt`, mas ainda responde 409

Alteração temporária em `CancelamentoDeAgendamento.java`: `@Transactional(noRollbackFor = AlreadyCancelledException.class)` e `atualizacao.cancelar(agendamento);` logo antes de `throw new AlreadyCancelledException(...)`. O cliente continua recebendo 409, mas a data do cancelamento é trocada e gravada.

Cenários anteriores (relógio sempre parado em 09:00): a regressão **passa despercebida**, porque a regravação grava o mesmo 09:00 ([`contraprovas/1a-c7-cenarios-anteriores.log`](contraprovas/1a-c7-cenarios-anteriores.log)).

```text
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.365 s -- in com.agendafacil.bdd.RunCucumberTest
```

Cenários atuais (o relógio avança 30 minutos antes da nova tentativa; [`contraprovas/1b-c7-cenarios-atuais.log`](contraprovas/1b-c7-cenarios-atuais.log)):

```text
  ✘ E o agendamento deve continuar cancelado com a data do primeiro cancelamento # com.agendafacil.bdd.AgendamentoSteps.continuaCanceladoComDataDoPrimeiroCancelamento()
        org.opentest4j.AssertionFailedError: [cancelledAt continua o do primeiro cancelamento] 
        expected: 2027-03-01T09:00 (java.time.LocalDateTime)
         but was: 2027-03-01T09:30 (java.time.LocalDateTime)
        when comparing values using 'ChronoLocalDateTime.timeLineOrder()'
[ERROR] Tests run: 17, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 3.104 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 2. C3 - conflito inclusivo no início (`a.startAt <= :fim` em `AppointmentRepository.findAtivosQueSobrepoem`)

Um horário que **termina** quando o existente começa (09:00–10:00 contra 10:00–11:00) passa a ser tratado como conflito.

Cenários anteriores (C3 só com 11:00): **passa despercebida** no BDD ([`contraprovas/2a-c3-inicio-cenarios-anteriores.log`](contraprovas/2a-c3-inicio-cenarios-anteriores.log)).

```text
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.185 s -- in com.agendafacil.bdd.RunCucumberTest
```

Cenários atuais: falha o exemplo 09:00 (`agendamento.feature:46`; [`contraprovas/2b-c3-inicio-cenarios-atuais.log`](contraprovas/2b-c3-inicio-cenarios-atuais.log)).

```text
  ✘ Então o sistema deve confirmar o agendamento com status 201           # com.agendafacil.bdd.AgendamentoSteps.deveConfirmarOAgendamento(int)
        org.opentest4j.AssertionFailedError: 
        expected: 201
         but was: 409
[ERROR] Tests run: 17, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 3.158 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 3. C3 - conflito inclusivo no fim (`a.endAt >= :inicio`)

Um horário que **começa** quando o existente termina (11:00–12:00) passa a conflitar. Falha o exemplo 11:00 (`agendamento.feature:45`; [`contraprovas/3-c3-fim.log`](contraprovas/3-c3-fim.log)):

```text
  ✘ Então o sistema deve confirmar o agendamento com status 201           # com.agendafacil.bdd.AgendamentoSteps.deveConfirmarOAgendamento(int)
        org.opentest4j.AssertionFailedError: 
        expected: 201
         but was: 409
[ERROR] Tests run: 17, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 3.192 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 4. C4 - cancelados voltam a ocupar o horário (`where (a.status <> :cancelado or a.status = :cancelado)`)

A disponibilidade de amanhã não traz mais 10:00 ([`contraprovas/4-c4-cancelados-ocupam.log`](contraprovas/4-c4-cancelados-ocupam.log)):

```text
  ✘ E o horário das "10:00" de amanhã deve aparecer na disponibilidade    # com.agendafacil.bdd.AgendamentoSteps.horarioDeveAparecerNaDisponibilidade(java.lang.String,java.time.LocalDate)
        java.lang.AssertionError: 
        Expecting ArrayList:
          ["2027-03-02T08:00",
            "2027-03-02T08:30",
            "2027-03-02T09:00",
            "2027-03-02T11:00",
            "2027-03-02T11:30",
            "2027-03-02T12:00",
            "2027-03-02T12:30",
            "2027-03-02T13:00",
            "2027-03-02T13:30",
            "2027-03-02T14:00",
            "2027-03-02T14:30",
            "2027-03-02T15:00",
            "2027-03-02T15:30",
            "2027-03-02T16:00",
            "2027-03-02T16:30",
            "2027-03-02T17:00"]
        to contain:
          ["2027-03-02T10:00"]
        but could not find the following element(s):
          ["2027-03-02T10:00"]
[ERROR] Tests run: 17, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 3.244 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 5. C5 - sem a checagem de data passada na criação (`if (false)` no lugar de `if (novo.startAt().isBefore(agora))`)

Falham os dois exemplos, ontem às 10:00 (`agendamento.feature:57`) e hoje às 08:30 (`agendamento.feature:58`) ([`contraprovas/5-c5-sem-data-passada.log`](contraprovas/5-c5-sem-data-passada.log)):

```text
  ✘ Então o sistema deve rejeitar a solicitação com status 400            # com.agendafacil.bdd.AgendamentoSteps.deveRejeitar(int)
        org.opentest4j.AssertionFailedError: 
        expected: 400
         but was: 201
  ✘ Então o sistema deve rejeitar a solicitação com status 400            # com.agendafacil.bdd.AgendamentoSteps.deveRejeitar(int)
        org.opentest4j.AssertionFailedError: 
        expected: 400
         but was: 201
[ERROR] Tests run: 17, Failures: 2, Errors: 0, Skipped: 0, Time elapsed: 3.196 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 6. C6 - nome deixa de ser obrigatório (sem `@NotBlank` em `clientName`, `CreateAppointmentRequest.java`)

Falha o exemplo "sem nome" (`agendamento.feature:70`): o pedido não é mais rejeitado na validação e estoura na aplicação, antes de chegar ao banco: `NullPointerException` em `CriacaoDeAgendamento.criar`, que chama `strip()` no nome nulo, respondida com 500 ([`contraprovas/6-c6-nome-opcional.log`](contraprovas/6-c6-nome-opcional.log)).

```text
  ✘ Então o sistema deve rejeitar a solicitação com status 400                      # com.agendafacil.bdd.AgendamentoSteps.deveRejeitar(int)
        org.opentest4j.AssertionFailedError: 
        expected: 400
         but was: 500
[ERROR] Tests run: 17, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 9.855 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

### 7. C10 - agendamento inexistente tratado como já cancelado (`AlreadyCancelledException` no lugar de `AppointmentNotFoundException`, `CancelamentoDeAgendamento.java`)

[`contraprovas/7-c10-inexistente-como-cancelado.log`](contraprovas/7-c10-inexistente-como-cancelado.log):

```text
  ✘ Então o sistema deve rejeitar a solicitação com status 404                  # com.agendafacil.bdd.AgendamentoSteps.deveRejeitar(int)
        org.opentest4j.AssertionFailedError: 
        expected: 404
         but was: 409
[ERROR] Tests run: 17, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 9.849 s <<< FAILURE! -- in com.agendafacil.bdd.RunCucumberTest
```

## Estabilidade na versão final (`v1.2.1`)

Três execuções seguidas no mesmo container, cada uma com `-Dtest="RunCucumberTest,InjecaoDeFalhasTest#fi5*"`. Nessa combinação o FI5 roda **antes** do Cucumber (na suíte completa também: o Surefire executa a classe de Fault Injection antes do `RunCucumberTest`); as três execuções seguidas mostram que o relógio avançado no C7 e os spies do FI5 não vazam de um teste para outro.

```text
== execução 1 (09:58:09)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 82.19 s -- in Fault Injection (M5)
[INFO] Tests run: 17, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 8.045 s -- in com.agendafacil.bdd.RunCucumberTest
[INFO] BUILD SUCCESS
== execução 2 (10:00:26)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 46.66 s -- in Fault Injection (M5)
[INFO] Tests run: 17, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 8.990 s -- in com.agendafacil.bdd.RunCucumberTest
[INFO] BUILD SUCCESS
== execução 3 (10:01:33)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 70.55 s -- in Fault Injection (M5)
[INFO] Tests run: 17, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 15.29 s -- in com.agendafacil.bdd.RunCucumberTest
[INFO] BUILD SUCCESS
```

Log completo dessas execuções: [estabilidade-v1.2.1.log](estabilidade-v1.2.1.log) (2026-12-08). Os tempos variam de uma execução para outra e não são o que se verifica aqui: o que interessa é que as três passam, com `Tests run: 17` no Cucumber.
