# Evidência M5 - Fault Injection

Teste: [`src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java`](../../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java). Fichas completas em [docs/fault-injection.md](../../docs/fault-injection.md).

Primeira execução em 2026-12-06 (branch `m5-fault-injection`, 4 cenários e a variante). Esta versão foi regenerada em 2026-12-07 na branch `marcosffp/m6`, depois da revisão do M5: entrou o **FI5** (resposta malformada) e o FI4 passou a liberar o latch num `finally` externo. Execução no Docker (container `eclipse-temurin:21.0.13_9-jdk-noble`):

```text
docker compose run --rm test test -Dtest=InjecaoDeFalhasTest
```

Sem Docker: `./mvnw test -Dtest=InjecaoDeFalhasTest` (Linux/macOS) ou `mvnw.cmd test -Dtest=InjecaoDeFalhasTest` (Windows).

Cada teste sobe a aplicação real (porta aleatória, H2 em memória, relógio fixo em 2027-03-01T09:00), injeta a falha com `@MockitoSpyBean` num componente da aplicação, faz a requisição HTTP e confere a resposta e o banco. A saída registrada está em [m5-falhas-terminal.log](m5-falhas-terminal.log) (trecho da suíte completa).

## O que cada cenário observou

Linhas de resumo escritas pelo próprio teste (execução registrada em `m5-falhas-terminal.log`):

```text
FI1 | antes=0 | dentro da transação: 1 linha(s), status PENDING | resposta 503 SERVICE_UNAVAILABLE | depois: 0 linha(s), 0 PENDING, 10:00 livre (19 slots) | recuperação: 201 em 28 ms
FI3 | antes=1 | disponibilidade: 503 sem slots | criação: 503 | depois: 1 linha(s), confirmar() nunca chamado | recuperação: disponibilidade 200 (16 slots) e criação 201
FI4 | POST lento segurando a agenda | disponibilidade durante a espera: 200 em 9 ms | outra criação: 503 SERVICE_UNAVAILABLE após 10012 ms | POST lento: 201 | depois: 1 linha (sem duplicar) | recuperação: 201 em 11 ms
FI1-variante | antes=0 | dentro da transação: 1 linha(s) | resposta 500 INTERNAL_ERROR sem stack trace | depois: 0 linha(s)
FI2 | antes: CONFIRMED | dentro da transação: status CANCELLED, cancelled_at 2027-03-01 09:00:00.0 | resposta 503 SERVICE_UNAVAILABLE | depois: CONFIRMED, cancelledAt null, 10:00 ocupado (novo POST -> 409) | recuperação: 200 CANCELLED
FI5 | antes=1 | disponibilidade: 500 INTERNAL_ERROR sem slots e sem stack trace | criação às 10:00: 409 TIME_CONFLICT | depois: 1 linha(s), confirmar() nunca chamado, registro real intacto | recuperação: disponibilidade 200 (16 slots)
```

| Cenário | Falha injetada | Resposta | Dentro da transação | Depois da resposta | Recuperação |
| --- | --- | --- | --- | --- | --- |
| FI1 (RF02) | `DataAccessResourceFailureException` em `ConfirmacaoDeAgendamento.confirmar` | 503 `SERVICE_UNAVAILABLE` | 1 linha `PENDING` | 0 linhas; 10:00 livre (19 horários) | 201 em 28 ms |
| FI1 variante | `IllegalStateException` no mesmo ponto | 500 `INTERNAL_ERROR`, sem stack trace no corpo | 1 linha | 0 linhas | — |
| FI2 (RF04) | `DataAccessResourceFailureException` depois do método real de `AtualizacaoDeStatus.cancelar` | 503 `SERVICE_UNAVAILABLE` | `CANCELLED`, `cancelled_at` preenchido | `CONFIRMED`, `cancelledAt` nulo; POST às 10:00 → 409 | PATCH → 200 `CANCELLED` |
| FI3 (RF05 e RF02) | `QueryTimeoutException` em `ConsultaDeConflitos.ativosQueSobrepoem` | 503 na disponibilidade (sem `slots`) e na criação | — (falha antes de qualquer escrita) | 1 linha (inalterado); `confirmar` nunca chamado | disponibilidade 200 (16 horários); POST 201 |
| FI4 (RF02) | latência na 1ª chamada de `ConsultaDeConflitos` (latch), com a agenda presa | 503 para a outra criação após 10.012 ms; 201 para a lenta | — | 1 linha (nada duplicado) | POST → 201 em 11 ms |
| FI5 (RF05 e RF02) | `ConsultaDeConflitos` devolve os registros corrompidos (fim 60 min antes do início) | 500 `INTERNAL_ERROR` sem `slots` na disponibilidade; 409 `TIME_CONFLICT` na criação às 10:00 | — | 1 linha; `confirmar` nunca chamado; registro real termina às 11:00 | disponibilidade 200 (16 horários) |

Logs do tratador de erros na mesma execução (a resposta ao cliente nunca traz stack trace):

```text
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida (falha injetada no FI1)
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (QueryTimeoutException): consulta de conflitos excedeu o tempo (falha injetada no FI3)   (2x: disponibilidade e criação)
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (CannotAcquireLockException): Agenda ocupada por outra criação por mais de 10 s
ERROR ... GlobalExceptionHandler : Erro inesperado
java.lang.IllegalStateException: defeito simulado (variante do FI1)
	at ...ConfirmacaoDeAgendamento.confirmar(ConfirmacaoDeAgendamento.java:27)
	at ...CriacaoDeAgendamento.criar(CriacaoDeAgendamento.java:79)
	at org.springframework.transaction.interceptor.TransactionInterceptor.invoke(...)
	at ...ReservaDeHorario.reservar(ReservaDeHorario.java:48)
	at ...AppointmentController.criar(AppointmentController.java:89)
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida depois do UPDATE (falha injetada no FI2)
ERROR ... GlobalExceptionHandler : Erro inesperado
java.lang.IllegalArgumentException: inicio deve ser anterior a fim: 2027-03-10T10:00 / 2027-03-10T09:00
	at ...Periodo.<init>(Periodo.java:18)
	at ...Appointment.getPeriodo(Appointment.java:74)
	at ...ConsultaDeAgendamentos.disponibilidade(ConsultaDeAgendamentos.java:68)
	at ...AppointmentController.disponibilidade(AppointmentController.java:157)
```

O stack trace da variante do FI1 mostra o caminho da falha injetada: o spy em `confirmar` é chamado de dentro de `CriacaoDeAgendamento.criar`, que está sob o `TransactionInterceptor` (por isso o rollback), que é chamado pelo `ReservaDeHorario` (lock da agenda) a partir do controller. O do FI5 mostra onde o dado corrompido foi barrado: na construção do `Periodo`, ao calcular a disponibilidade.

Tempo de cada teste (relatório do Surefire, suíte completa):

| Teste | Tempo |
| --- | --- |
| `fi1FalhaDepoisDeGravarAntesDeConfirmar` | 0,212 s |
| `fi1VarianteDefeitoInesperado` | 0,019 s |
| `fi2FalhaDepoisDeAtualizarStatus` | 0,042 s |
| `fi3TimeoutNaConsultaDeConflitos` | 0,083 s |
| `fi4LatenciaNaConsultaDeConflitosSeguraAAgenda` | 10,063 s (espera real da agenda, `ESPERA_MAXIMA_SEGUNDOS = 10`) |
| `fi5DadoMalformadoNaConsultaDeConflitos` | 0,027 s |

## Estabilidade: 5 execuções seguidas da classe no Docker (2026-12-07)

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

Na outra criação do FI4, o tempo até o 503 ficou entre 10.008 e 10.016 ms nessas 5 execuções e na da suíte completa (10.012 ms). Somando as 7 execuções do M5 (10.008 a 10.027 ms), sempre dentro da faixa conferida pelo teste (9,5 s a 15 s).

Suíte completa no Docker depois da revisão: **171 testes passando** (167 do M5, 3 execuções BDD novas e o FI5), sem regressão no BDD nem na concorrência. Ver [m5-testes.log](m5-testes.log).

## Contraprova

Executada em 2026-12-06, na branch `m5-fault-injection`. A revisão de 2026-12-07 não alterou o código de produção nem os testes FI1 e FI2, então a contraprova continua válida.

Para mostrar que os testes detectam de fato a perda de consistência, duas regressões foram introduzidas **temporariamente** no código de produção e o teste correspondente foi executado no Docker. As alterações foram desfeitas logo em seguida (`git diff -- src/main` vazio) e **não** foram versionadas.

### 1. Sem `@Transactional` na criação → o FI1 falha com um `PENDING` órfão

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

Depois de desfazer as duas alterações, o projeto foi recompilado do zero e a classe voltou a passar inteira (execução registrada em `m5-falhas-terminal.log`).
