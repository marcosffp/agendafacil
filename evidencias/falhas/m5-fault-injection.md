# Evidência M5 - Fault Injection

Teste: [`src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java`](../../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java). Fichas completas em [docs/fault-injection.md](../../docs/fault-injection.md).

Primeira execução em 2026-12-06 (branch `m5-fault-injection`, 4 cenários e a variante). Esta versão foi regenerada em 2026-12-07 na branch `marcosffp/m6`, depois da revisão do M5: entrou o **FI5** (resposta malformada) e o FI4 passou a liberar o latch num `finally` externo. **Regenerada de novo em 2026-12-07 na branch `marcosffp/validacao`, depois da revisão de 2026-12-07:** o FI5 passou a provar que a falha chegou à disponibilidade e à criação (o spy conta as chamadas e guarda o registro corrompido entregue) e a conferir que nada foi gravado (0 `PENDING`, registro real com todos os campos intactos). Os outros cenários não mudaram. Na `v1.1` o FI4 passou a esperar o POST lento terminar no encerramento (ver a contraprova 5). **Regenerada pela última vez em 2026-12-07 (branch `marcosffp/correcao`, `v1.2`)**, executando só esta classe, com o comando abaixo; as linhas de resumo, a tabela, os logs do tratador de erros e os tempos desta seção são todos dessa execução. Execução no Docker (container `eclipse-temurin:21.0.13_9-jdk-noble`):

```text
docker compose run --rm test test -Dtest=InjecaoDeFalhasTest
```

Sem Docker: `./mvnw test -Dtest=InjecaoDeFalhasTest` (Linux/macOS) ou `mvnw.cmd test -Dtest=InjecaoDeFalhasTest` (Windows).

Cada teste sobe a aplicação real (porta aleatória, H2 em memória, relógio fixo em 2027-03-01T09:00), injeta a falha com `@MockitoSpyBean` num componente da aplicação, faz a requisição HTTP e confere a resposta e o banco. A saída registrada está em [m5-falhas-terminal.log](m5-falhas-terminal.log) (trecho da execução da classe; o cabeçalho do arquivo diz o comando).

## O que cada cenário observou

![Execução da classe de Fault Injection](prints/01-execucao-fault-injection.png)

Linhas de resumo escritas pelo próprio teste (execução registrada em `m5-falhas-terminal.log`):

```text
FI1 | antes=0 | dentro da transação: 1 linha(s), status PENDING | resposta 503 SERVICE_UNAVAILABLE | depois: 0 linha(s), 0 PENDING, 10:00 livre (19 slots) | recuperação: 201 em 23 ms
FI3 | antes=1 | disponibilidade: 503 sem slots | criação: 503 | depois: 1 linha(s), confirmar() nunca chamado | recuperação: disponibilidade 200 (16 slots) e criação 201
FI4 | POST lento segurando a agenda | disponibilidade durante a espera: 200 em 7 ms | outra criação: 503 SERVICE_UNAVAILABLE após 10011 ms | POST lento: 201 | depois: 1 linha (sem duplicar) | recuperação: 201 em 9 ms
FI1-variante | antes=0 | dentro da transação: 1 linha(s) | resposta 500 INTERNAL_ERROR sem stack trace | depois: 0 linha(s)
FI2 | antes: CONFIRMED | dentro da transação: status CANCELLED, cancelled_at 2027-03-01 09:00:00.0 | resposta 503 SERVICE_UNAVAILABLE | depois: CONFIRMED, cancelledAt null, 10:00 ocupado (novo POST -> 409) | recuperação: 200 CANCELLED
FI5 | antes=1 | disponibilidade: consulta corrompida chamada 1 vez, 500 INTERNAL_ERROR sem slots e sem stack trace | criação às 10:00: consulta corrompida chamada 1 vez (fim antes do início), 409 TIME_CONFLICT | depois: 1 linha(s), 0 PENDING, confirmar() nunca chamado, registro real intacto | recuperação: disponibilidade 200 (16 slots)
```

| Cenário | Falha injetada | Resposta | Dentro da transação | Depois da resposta | Recuperação |
| --- | --- | --- | --- | --- | --- |
| FI1 (RF02) | `DataAccessResourceFailureException` em `ConfirmacaoDeAgendamento.confirmar` | 503 `SERVICE_UNAVAILABLE` | 1 linha `PENDING` | 0 linhas; 10:00 livre (19 horários) | 201 em 23 ms |
| FI1 variante | `IllegalStateException` no mesmo ponto | 500 `INTERNAL_ERROR`, sem stack trace no corpo | 1 linha | 0 linhas | — |
| FI2 (RF04) | `DataAccessResourceFailureException` depois do método real de `AtualizacaoDeStatus.cancelar` | 503 `SERVICE_UNAVAILABLE` | `CANCELLED`, `cancelled_at` preenchido | `CONFIRMED`, `cancelledAt` nulo; POST às 10:00 → 409 | PATCH → 200 `CANCELLED` |
| FI3 (RF05 e RF02) | `QueryTimeoutException` em `ConsultaDeConflitos.ativosQueSobrepoem` | 503 na disponibilidade (sem `slots`) e na criação | — (falha antes de qualquer escrita) | 1 linha (inalterado); `confirmar` nunca chamado | disponibilidade 200 (16 horários); POST 201 |
| FI4 (RF02) | latência na 1ª chamada de `ConsultaDeConflitos` (latch), com a agenda presa | 503 para a outra criação após 10.011 ms; 201 para a lenta | — | 1 linha (nada duplicado) | POST → 201 em 9 ms |
| FI5 (RF05 e RF02) | `ConsultaDeConflitos` devolve os registros corrompidos (fim 60 min antes do início); o spy confirma 1 chamada em cada fluxo, entregando o registro das 10:00 com fim às 09:00 | 500 `INTERNAL_ERROR` sem `slots` na disponibilidade; 409 `TIME_CONFLICT` na criação às 10:00 | — | 1 linha; 0 `PENDING`; `confirmar` nunca chamado; registro real com o mesmo cliente, 10:00–11:00, `CONFIRMED`, sem `cancelledAt` | disponibilidade 200 (16 horários) |

Logs do tratador de erros na mesma execução (a resposta ao cliente nunca traz stack trace):

```text
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida (falha injetada no FI1)
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (QueryTimeoutException): consulta de conflitos excedeu o tempo (falha injetada no FI3)
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (QueryTimeoutException): consulta de conflitos excedeu o tempo (falha injetada no FI3)
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (CannotAcquireLockException): Agenda ocupada por outra criação por mais de 10 s
ERROR ... GlobalExceptionHandler : Erro inesperado
java.lang.IllegalStateException: defeito simulado (variante do FI1)
	at ...ConfirmacaoDeAgendamento.confirmar(ConfirmacaoDeAgendamento.java:27)
	at ...CriacaoDeAgendamento.criar(CriacaoDeAgendamento.java:79)
	at ...CriacaoDeAgendamento$$SpringCGLIB$$0.criar(<generated>)
	at ...ReservaDeHorario.reservar(ReservaDeHorario.java:48)
	at ...AppointmentController.criar(AppointmentController.java:89)
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida depois do UPDATE (falha injetada no FI2)
ERROR ... GlobalExceptionHandler : Erro inesperado
java.lang.IllegalArgumentException: inicio deve ser anterior a fim: 2027-03-10T10:00 / 2027-03-10T09:00
	at ...Periodo.<init>(Periodo.java:18)
	at ...Appointment.getPeriodo(Appointment.java:74)
	at ...ConsultaDeAgendamentos.disponibilidade(ConsultaDeAgendamentos.java:68)
	at ...ConsultaDeAgendamentos$$SpringCGLIB$$0.disponibilidade(<generated>)
	at ...AppointmentController.disponibilidade(AppointmentController.java:157)
```

O stack trace da variante do FI1 mostra o caminho da falha injetada: o spy em `confirmar` é chamado de dentro de `CriacaoDeAgendamento.criar`, chamado pelo proxy do Spring (`CriacaoDeAgendamento$$SpringCGLIB$$0`, que abre a transação: por isso o rollback), que é chamado pelo `ReservaDeHorario` (lock da agenda) a partir do controller. O do FI5 mostra onde o dado corrompido foi barrado: na construção do `Periodo`, ao calcular a disponibilidade.

Tempo de cada teste na mesma execução (relatório do Surefire, `target/surefire-reports/TEST-com.agendafacil.falhas.InjecaoDeFalhasTest.xml`, copiado para o fim de `m5-falhas-terminal.log`):

| Teste | Tempo |
| --- | --- |
| `fi1FalhaDepoisDeGravarAntesDeConfirmar` | 0,665 s |
| `fi1VarianteDefeitoInesperado` | 0,019 s |
| `fi2FalhaDepoisDeAtualizarStatus` | 0,054 s |
| `fi3TimeoutNaConsultaDeConflitos` | 0,043 s |
| `fi4LatenciaNaConsultaDeConflitosSeguraAAgenda` | 10,050 s (espera real da agenda, `ESPERA_MAXIMA_SEGUNDOS = 10`) |
| `fi5DadoMalformadoNaConsultaDeConflitos` | 0,026 s |

## Estabilidade: 5 execuções seguidas da classe no Docker (2026-12-07, antes da revisão)

Inclui o FI4, que depende de duas threads e de tempo. Os 6 testes passaram nas 5 execuções.

```text
== execução 1 (06:40:28)
FI4 | POST lento segurando a agenda | disponibilidade durante a espera: 200 em 7 ms | outra criação: 503 SERVICE_UNAVAILABLE após 10008 ms
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 15.53 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
== execução 2 (06:40:46)
FI4 | POST lento segurando a agenda | disponibilidade durante a espera: 200 em 7 ms | outra criação: 503 SERVICE_UNAVAILABLE após 10012 ms
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 15.51 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
== execução 3 (06:41:04)
FI4 | POST lento segurando a agenda | disponibilidade durante a espera: 200 em 7 ms | outra criação: 503 SERVICE_UNAVAILABLE após 10009 ms
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 15.52 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
== execução 4 (06:41:23)
FI4 | POST lento segurando a agenda | disponibilidade durante a espera: 200 em 8 ms | outra criação: 503 SERVICE_UNAVAILABLE após 10012 ms
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 15.45 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
== execução 5 (06:41:41)
FI4 | POST lento segurando a agenda | disponibilidade durante a espera: 200 em 10 ms | outra criação: 503 SERVICE_UNAVAILABLE após 10016 ms
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 15.49 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
```

Na outra criação do FI4, o tempo até o 503 ficou entre 10.008 e 10.016 ms nessas 5 execuções e ficou em 10.011 ms na execução registrada acima (2026-12-07, `v1.2`). Numa execução de 2026-12-06, que está só no histórico do Git (commit `44b83cc`), foram 10.027 ms; todos os valores ficaram dentro da faixa conferida pelo teste (9,5 s a 15 s).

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

Log completo dessas execuções: [estabilidade-v1.2.1.log](../bdd/estabilidade-v1.2.1.log) (2026-12-08). Os tempos variam de uma execução para outra e não são o que se verifica aqui: o que interessa é que as três passam, com `Tests run: 17` no Cucumber.

Suíte completa no Docker depois da revisão do M5: 171 testes passando (167 do M5, 3 execuções BDD novas e o FI5), sem regressão no BDD nem na concorrência.

Suíte completa no Docker depois da revisão de 2026-12-07 (branch `marcosffp/validacao`): **174 testes passando**, 0 falhas, 0 erros, 0 ignorados (173 antes da revisão; o único teste a mais é o novo exemplo do C3 no BDD). A classe de Fault Injection continua com 6 testes. Na `v1.2`, com os novos cenários BDD de RN01 (C6 sem nome) e RN05 (C10, agendamento inexistente): **176 testes passando**. Na `v1.2.1`, com os 10 testes novos da correção das datas na criação (nenhum de Fault Injection): **186 testes passando**. Ver [m5-testes.log](m5-testes.log).

## Contraprova

Primeira execução em 2026-12-06 (branch `m5-fault-injection`); as contraprovas 3 e 4 entraram na revisão de 2026-12-07. **As contraprovas 1 a 4 foram executadas de novo em 2026-12-07 (13:14 a 13:15), contra a `v1.2`, e cada uma tem o log salvo** em [contraprovas/](contraprovas/): o cabeçalho traz o `diff` exato da alteração temporária (cópia contra o repositório) e, abaixo, a saída do Maven sem cortes a partir de `T E S T S`. Os trechos abaixo são copiados desses arquivos por script, sem edição. A contraprova 5 tem o log em [contraprova-isolamento-fi4.log](contraprova-isolamento-fi4.log).

Para mostrar que os testes detectam de fato a perda de consistência, regressões foram introduzidas **temporariamente** no código de produção, cada uma numa **cópia descartável** do projeto (fora do repositório), e o teste correspondente foi executado no Docker. O repositório não foi alterado (`git diff -- src/main` vazio).

### 1. Sem `@Transactional` na criação → o FI1 falha com um `PENDING` órfão

![Contraprova](prints/02-contraprova-sem-transactional.png)

Alteração temporária em `CriacaoDeAgendamento.java`: remover a anotação `@Transactional` de `criar`. Sem a transação, o `saveAndFlush` do `PENDING` faz commit sozinho, e a falha injetada em `confirmar` não tem mais o que desfazer ([`contraprovas/1-fi1-sem-transactional.log`](contraprovas/1-fi1-sem-transactional.log)).

```text
$ docker compose run --rm test test -Dtest=InjecaoDeFalhasTest#fi1FalhaDepoisDeGravarAntesDeConfirmar
2026-12-07T13:14:39.524-03:00  WARN 177 --- [agendafacil] [o-auto-1-exec-1] c.a.error.GlobalExceptionHandler         : Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida (falha injetada no FI1)
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 3.148 s <<< FAILURE! -- in Fault Injection (M5)
[ERROR] com.agendafacil.falhas.InjecaoDeFalhasTest.fi1FalhaDepoisDeGravarAntesDeConfirmar -- Time elapsed: 0.368 s <<< FAILURE!
org.opentest4j.AssertionFailedError: 
[linhas depois da resposta] 
expected: 0L
 but was: 1L
[INFO] BUILD FAILURE
```

O cliente recebeu 503 ("tente novamente"), mas o banco ficou com um agendamento `PENDING` que nunca será confirmado. É exatamente a inconsistência que a RN07 proíbe, e o teste a detecta.

### 2. `save` no lugar de `saveAndFlush` no cancelamento → o FI2 falha na conferência de dentro da transação

![Contraprova](prints/03-contraprova-save-sem-flush.png)

Alteração temporária em `AtualizacaoDeStatus.java`: `return appointments.save(agendamento);`. Sem o flush, o UPDATE fica só na memória do Hibernate até o commit ([`contraprovas/2-fi2-save-sem-flush.log`](contraprovas/2-fi2-save-sem-flush.log)).

```text
$ docker compose run --rm test test -Dtest=InjecaoDeFalhasTest#fi2FalhaDepoisDeAtualizarStatus
2026-12-07T13:14:45.558-03:00  WARN 177 --- [agendafacil] [o-auto-1-exec-2] c.a.error.GlobalExceptionHandler         : Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida depois do UPDATE (falha injetada no FI2)
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 3.190 s <<< FAILURE! -- in Fault Injection (M5)
[ERROR] com.agendafacil.falhas.InjecaoDeFalhasTest.fi2FalhaDepoisDeAtualizarStatus -- Time elapsed: 0.385 s <<< FAILURE!
org.opentest4j.AssertionFailedError: 
[status gravado dentro da transação] 
expected: "CANCELLED"
 but was: "CONFIRMED"
[INFO] BUILD FAILURE
```

A conferência feita com `JdbcTemplate` dentro da transação viu `CONFIRMED`: o UPDATE ainda não tinha chegado ao banco no momento da falha. Isso mostra que a conferência mede a escrita real (e não o objeto em memória), ou seja, que o FI2 só prova o rollback **porque** o `saveAndFlush` existe (decisão 5). Com `save`, o rollback não seria demonstrável.

### 3. FI5 - criação que confia no fim (em memória) dos registros devolvidos → o FI5 falha

![Contraprova](prints/04-contraprova-fi5-dado-em-memoria.png)

Alteração temporária em `CriacaoDeAgendamento.java`: `if (consultaDeConflitos.ativosQueSobrepoem(periodo).stream().anyMatch(a -> a.getEndAt().isAfter(periodo.inicio())))` no lugar de `if (!consultaDeConflitos.ativosQueSobrepoem(periodo).isEmpty())`. Sem a falha a mudança é inofensiva (com dados íntegros, o filtro em memória concorda com o banco); com o fim corrompido (09:00), a criação às 10:00 não vê conflito e grava por cima do registro real. O `ERROR ... Erro inesperado` é o 500 esperado da disponibilidade, a primeira parte do FI5 ([`contraprovas/3a-fi5-dado-em-memoria.log`](contraprovas/3a-fi5-dado-em-memoria.log)).

```text
$ docker compose run --rm test test -Dtest=InjecaoDeFalhasTest#fi5*
2026-12-07T13:14:51.385-03:00 ERROR 177 --- [agendafacil] [o-auto-1-exec-1] c.a.error.GlobalExceptionHandler         : Erro inesperado
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 3.126 s <<< FAILURE! -- in Fault Injection (M5)
[ERROR] com.agendafacil.falhas.InjecaoDeFalhasTest.fi5DadoMalformadoNaConsultaDeConflitos -- Time elapsed: 0.369 s <<< FAILURE!
java.lang.AssertionError: Status expected:<409 CONFLICT> but was:<201 CREATED>
[INFO] BUILD FAILURE
```

O FI5 anterior à revisão (`InjecaoDeFalhasTest` do commit `17de4e3`) também detecta esta regressão ([`contraprovas/3b-fi5-dado-em-memoria-fi5-anterior.log`](contraprovas/3b-fi5-dado-em-memoria-fi5-anterior.log)):

```text
$ docker compose run --rm test test -Dtest=InjecaoDeFalhasTest#fi5*
2026-12-07T13:14:57.428-03:00 ERROR 177 --- [agendafacil] [o-auto-1-exec-1] c.a.error.GlobalExceptionHandler         : Erro inesperado
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 3.194 s <<< FAILURE! -- in Fault Injection (M5)
[ERROR] com.agendafacil.falhas.InjecaoDeFalhasTest.fi5DadoMalformadoNaConsultaDeConflitos -- Time elapsed: 0.353 s <<< FAILURE!
java.lang.AssertionError: Status expected:<409 CONFLICT> but was:<201 CREATED>
[INFO] BUILD FAILURE
```

### 4. FI5 - criação que não passa pelo ponto de injeção → o FI5 falha (antes da revisão, passava)

![Contraprova](prints/05-contraprova-fi5-sem-ponto-de-injecao.png)

Alteração temporária em `CriacaoDeAgendamento.java`: a criação consulta o repositório direto, `appointments.findAtivosQueSobrepoem(periodo.inicio(), periodo.fim(), AppointmentStatus.CANCELLED)`, sem passar por `ConsultaDeConflitos`. A falha injetada deixa de chegar à criação, e o 409 passa a vir do registro real.

FI5 anterior à revisão (`InjecaoDeFalhasTest` do commit `17de4e3`): **passa**, porque só conferia o 409, que vem igual com ou sem a falha ([`contraprovas/4a-fi5-sem-ponto-de-injecao-fi5-anterior.log`](contraprovas/4a-fi5-sem-ponto-de-injecao-fi5-anterior.log)).

```text
$ docker compose run --rm test test -Dtest=InjecaoDeFalhasTest#fi5*
2026-12-07T13:15:03.535-03:00 ERROR 177 --- [agendafacil] [o-auto-1-exec-1] c.a.error.GlobalExceptionHandler         : Erro inesperado
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.295 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
```

FI5 atual: falha na conferência de que a criação passou pela consulta corrompida ([`contraprovas/4b-fi5-sem-ponto-de-injecao-fi5-atual.log`](contraprovas/4b-fi5-sem-ponto-de-injecao-fi5-atual.log)).

```text
$ docker compose run --rm test test -Dtest=InjecaoDeFalhasTest#fi5*
2026-12-07T13:15:09.562-03:00 ERROR 177 --- [agendafacil] [o-auto-1-exec-1] c.a.error.GlobalExceptionHandler         : Erro inesperado
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 3.237 s <<< FAILURE! -- in Fault Injection (M5)
[ERROR] com.agendafacil.falhas.InjecaoDeFalhasTest.fi5DadoMalformadoNaConsultaDeConflitos -- Time elapsed: 0.416 s <<< FAILURE!
org.opentest4j.AssertionFailedError: 
[a criação passou pela consulta corrompida] 
expected: 1
 but was: 0
[INFO] BUILD FAILURE
```

### 5. Isolamento do FI4: uma falha no FI4 não pode contaminar o teste seguinte

![Contraprova 5](prints/06-contraprova-isolamento-fi4.png)

Alteração temporária, numa cópia descartável: o tratador de erros (`GlobalExceptionHandler`) responde 500 `INTERNAL_ERROR` em vez de 503 `SERVICE_UNAVAILABLE` para falhas de banco (`DataAccessException`). Essa mudança quebra de propósito FI1, FI2, FI3 e FI4, que esperam 503. A pergunta é se a falha do FI4 vaza para o teste seguinte. Executada em 2026-12-07 duas vezes, com `docker compose run --rm test test -Dtest=InjecaoDeFalhasTest`; as duas saídas estão em [contraprova-isolamento-fi4.log](contraprova-isolamento-fi4.log):

- **Antes da correção** (FI4 como na `v1.0`, sem esperar o POST lento no encerramento): `Tests run: 6, Failures: 5`. Além de FI1, FI2, FI3 e FI4, a variante do FI1 falha com `Status expected:<500 INTERNAL_SERVER_ERROR> but was:<409 CONFLICT>`: o POST lento do FI4, que já tinha falhado, gravou 10:00 depois da limpeza do teste seguinte.
- **Depois da correção** (código atual, o FI4 espera o POST lento terminar): `Tests run: 6, Failures: 4`. Falham só os 4 que a mudança realmente quebra, e a variante passa.

Nenhuma das alterações foi versionada (`git diff -- src/main` vazio).
