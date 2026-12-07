# Evidência M5 - Fault Injection

Teste: [`src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java`](../../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java). Fichas completas em [docs/fault-injection.md](../../docs/fault-injection.md).

Primeira execução em 2026-12-06 (branch `m5-fault-injection`, 4 cenários e a variante). Esta versão foi regenerada em 2026-12-07 na branch `marcosffp/m6`, depois da revisão do M5: entrou o **FI5** (resposta malformada) e o FI4 passou a liberar o latch num `finally` externo. **Regenerada de novo em 2026-12-07 na branch `marcosffp/validacao`, depois da revisão de 2026-12-07:** o FI5 passou a provar que a falha chegou à disponibilidade e à criação (o spy conta as chamadas e guarda o registro corrompido entregue) e a conferir que nada foi gravado (0 `PENDING`, registro real com todos os campos intactos). Os outros cenários não mudaram. Na versão final (`v1.1`) o FI4 passou a esperar o POST lento terminar no encerramento (ver a contraprova 5). **Regenerada pela última vez em 2026-12-07 (branch `marcosffp/correcao`, versão final `v1.2`)**, executando só esta classe, com o comando abaixo; as linhas de resumo, a tabela, os logs do tratador de erros e os tempos desta seção são todos dessa execução. Execução no Docker (container `eclipse-temurin:21.0.13_9-jdk-noble`):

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

Na outra criação do FI4, o tempo até o 503 ficou entre 10.008 e 10.016 ms nessas 5 execuções e ficou em 10.011 ms na execução registrada acima (2026-12-07, versão final `v1.2`). Em todas as execuções registradas do M5 o tempo ficou entre 10.008 e 10.027 ms, sempre dentro da faixa conferida pelo teste (9,5 s a 15 s).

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

Suíte completa no Docker depois da revisão do M5: 171 testes passando (167 do M5, 3 execuções BDD novas e o FI5), sem regressão no BDD nem na concorrência.

Suíte completa no Docker depois da revisão de 2026-12-07 (branch `marcosffp/validacao`): **174 testes passando**, 0 falhas, 0 erros, 0 ignorados (173 antes da revisão; o único teste a mais é o novo exemplo do C3 no BDD). A classe de Fault Injection continua com 6 testes. Na versão final (`v1.2`), com os novos cenários BDD de RN01 (C6 sem nome) e RN05 (C10, agendamento inexistente): **176 testes passando**. Ver [m5-testes.log](m5-testes.log).

## Contraprova

Executada em 2026-12-06, na branch `m5-fault-injection`. A revisão de 2026-12-07 não alterou o código de produção nem os testes FI1 e FI2, então a contraprova continua válida.

Para mostrar que os testes detectam de fato a perda de consistência, duas regressões foram introduzidas **temporariamente** no código de produção e o teste correspondente foi executado no Docker. As alterações foram desfeitas logo em seguida (`git diff -- src/main` vazio) e **não** foram versionadas.

### 1. Sem `@Transactional` na criação → o FI1 falha com um `PENDING` órfão

![Contraprova](prints/02-contraprova-sem-transactional.png)

Alteração temporária em `CriacaoDeAgendamento.java`: remover a anotação `@Transactional` de `criar`. Sem a transação, o `saveAndFlush` do `PENDING` faz commit sozinho, e a falha injetada em `confirmar` não tem mais o que desfazer.

```text
$ docker compose run --rm test test -Dtest=InjecaoDeFalhasTest#fi1FalhaDepoisDeGravarAntesDeConfirmar
WARN  ... Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida (falha injetada no FI1)
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 30.17 s <<< FAILURE! -- in Fault Injection (M5)
[ERROR] com.agendafacil.falhas.InjecaoDeFalhasTest.fi1FalhaDepoisDeGravarAntesDeConfirmar -- Time elapsed: 3.389 s <<< FAILURE!
[linhas depois da resposta]
expected: 0L
 but was: 1L
[INFO] BUILD FAILURE
```

O cliente recebeu 503 ("tente novamente"), mas o banco ficou com um agendamento `PENDING` que nunca será confirmado. É exatamente a inconsistência que a RN07 proíbe, e o teste a detecta.

### 2. `save` no lugar de `saveAndFlush` no cancelamento → o FI2 falha na conferência de dentro da transação

![Contraprova](prints/03-contraprova-save-sem-flush.png)

Alteração temporária em `AtualizacaoDeStatus.java`: `return appointments.save(agendamento);`. Sem o flush, o UPDATE fica só na memória do Hibernate até o commit.

```text
$ docker compose run --rm test test -Dtest=InjecaoDeFalhasTest#fi2FalhaDepoisDeAtualizarStatus
WARN  ... Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida depois do UPDATE (falha injetada no FI2)
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 26.81 s <<< FAILURE! -- in Fault Injection (M5)
[ERROR] com.agendafacil.falhas.InjecaoDeFalhasTest.fi2FalhaDepoisDeAtualizarStatus -- Time elapsed: 3.004 s <<< FAILURE!
[status gravado dentro da transação]
expected: "CANCELLED"
 but was: "CONFIRMED"
[INFO] BUILD FAILURE
```

A conferência feita com `JdbcTemplate` dentro da transação viu `CONFIRMED`: o UPDATE ainda não tinha chegado ao banco no momento da falha. Isso mostra que a conferência mede a escrita real (e não o objeto em memória), ou seja, que o FI2 só prova o rollback **porque** o `saveAndFlush` existe (decisão 5). Com `save`, o rollback não seria demonstrável.

Depois de desfazer as duas alterações, o projeto foi recompilado do zero e a classe voltou a passar inteira.

### 3. FI5 - criação que confia no fim (em memória) dos registros devolvidos → o FI5 falha

![Contraprova](prints/04-contraprova-fi5-dado-em-memoria.png)

Executada em 2026-12-07 (revisão), numa cópia descartável do projeto. Alteração temporária em `CriacaoDeAgendamento.java`: `if (consultaDeConflitos.ativosQueSobrepoem(periodo).stream().anyMatch(a -> a.getEndAt().isAfter(periodo.inicio())))` no lugar de `if (!consultaDeConflitos.ativosQueSobrepoem(periodo).isEmpty())`. Sem a falha a mudança é inofensiva (com dados íntegros, o filtro em memória concorda com o banco); com o fim corrompido (09:00), a criação às 10:00 não vê conflito e grava por cima do registro real.

```text
$ ./mvnw test -Dtest='InjecaoDeFalhasTest#fi5*'
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 5.413 s <<< FAILURE! -- in Fault Injection (M5)
java.lang.AssertionError: Status expected:<409 CONFLICT> but was:<201 CREATED>
```

O FI5 anterior à revisão também detectava esta regressão (`Status expected:<409 CONFLICT> but was:<201 CREATED>`).

### 4. FI5 - criação que não passa pelo ponto de injeção → o FI5 falha (antes da revisão, passava)

![Contraprova](prints/05-contraprova-fi5-sem-ponto-de-injecao.png)

Alteração temporária em `CriacaoDeAgendamento.java`: a criação consulta o repositório direto, `appointments.findAtivosQueSobrepoem(periodo.inicio(), periodo.fim(), AppointmentStatus.CANCELLED)`, sem passar por `ConsultaDeConflitos`. A falha injetada deixa de chegar à criação, e o 409 passa a vir do registro real.

FI5 anterior à revisão: **passava**, porque só conferia o 409, que vinha igual com ou sem a falha.

```text
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.555 s -- in Fault Injection (M5)
```

FI5 atual: falha na conferência de que a criação passou pela consulta corrompida.

```text
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 5.238 s <<< FAILURE! -- in Fault Injection (M5)
[a criação passou pela consulta corrompida]
expected: 1
 but was: 0
```

### 5. Isolamento do FI4: uma falha no FI4 não pode contaminar o teste seguinte

![Contraprova 5](prints/06-contraprova-isolamento-fi4.png)

Alteração temporária, numa cópia descartável: o tratador de erros (`GlobalExceptionHandler`) responde 500 `INTERNAL_ERROR` em vez de 503 `SERVICE_UNAVAILABLE` para falhas de banco (`DataAccessException`). Essa mudança quebra de propósito FI1, FI2, FI3 e FI4, que esperam 503. A pergunta é se a falha do FI4 vaza para o teste seguinte. Executada em 2026-12-07 duas vezes, com `docker compose run --rm test test -Dtest=InjecaoDeFalhasTest`; as duas saídas estão em [contraprova-isolamento-fi4.log](contraprova-isolamento-fi4.log):

- **Antes da correção** (FI4 como na `v1.0`, sem esperar o POST lento no encerramento): `Tests run: 6, Failures: 5`. Além de FI1, FI2, FI3 e FI4, a variante do FI1 falha com `Status expected:<500 INTERNAL_SERVER_ERROR> but was:<409 CONFLICT>`: o POST lento do FI4, que já tinha falhado, gravou 10:00 depois da limpeza do teste seguinte.
- **Depois da correção** (código atual, o FI4 espera o POST lento terminar): `Tests run: 6, Failures: 4`. Falham só os 4 que a mudança realmente quebra, e a variante passa.

Nenhuma das alterações foi versionada (`git diff -- src/main` vazio).
