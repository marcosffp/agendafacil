# Evidência M5 - Fault Injection (2026-12-06)

Teste: [`src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java`](../../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java). Fichas completas em [docs/fault-injection.md](../../docs/fault-injection.md).

Execução no Docker (container `eclipse-temurin:21.0.13_9-jdk-noble`), branch `m5-fault-injection`:

```text
docker compose run --rm test test -Dtest=InjecaoDeFalhasTest
```

Sem Docker: `./mvnw test -Dtest=InjecaoDeFalhasTest` (Linux/macOS) ou `mvnw.cmd test -Dtest=InjecaoDeFalhasTest` (Windows). A classe também foi executada assim durante o desenvolvimento, com os mesmos resultados.

Cada teste sobe a aplicação real (porta aleatória, H2 em memória, relógio fixo em 2027-03-01T09:00), injeta a falha com `@MockitoSpyBean` num componente da aplicação, faz a requisição HTTP e confere a resposta e o banco. A saída da execução registrada está em [m5-falhas-terminal.log](m5-falhas-terminal.log).

## O que cada cenário observou

Linhas de resumo escritas pelo próprio teste (execução registrada em `m5-falhas-terminal.log`):

```text
FI1 | antes=0 | dentro da transação: 1 linha(s), status PENDING | resposta 503 SERVICE_UNAVAILABLE | depois: 0 linha(s), 0 PENDING, 10:00 livre (19 slots) | recuperação: 201 em 79 ms
FI1-variante | antes=0 | dentro da transação: 1 linha(s) | resposta 500 INTERNAL_ERROR sem stack trace | depois: 0 linha(s)
FI2 | antes: CONFIRMED | dentro da transação: status CANCELLED, cancelled_at 2027-03-01 09:00:00.0 | resposta 503 SERVICE_UNAVAILABLE | depois: CONFIRMED, cancelledAt null, 10:00 ocupado (novo POST -> 409) | recuperação: 200 CANCELLED
FI3 | antes=1 | disponibilidade: 503 sem slots | criação: 503 | depois: 1 linha(s), confirmar() nunca chamado | recuperação: disponibilidade 200 (16 slots) e criação 201
FI4 | POST lento segurando a agenda | disponibilidade durante a espera: 200 em 24 ms | outra criação: 503 SERVICE_UNAVAILABLE após 10027 ms | POST lento: 201 | depois: 1 linha (sem duplicar) | recuperação: 201 em 12 ms
```

| Cenário | Falha injetada | Resposta | Dentro da transação | Depois da resposta | Recuperação |
| --- | --- | --- | --- | --- | --- |
| FI1 (RF02) | `DataAccessResourceFailureException` em `ConfirmacaoDeAgendamento.confirmar` | 503 `SERVICE_UNAVAILABLE` | 1 linha `PENDING` | 0 linhas; 10:00 livre (19 horários) | 201 em 79 ms |
| FI1 variante | `IllegalStateException` no mesmo ponto | 500 `INTERNAL_ERROR`, sem stack trace no corpo | 1 linha | 0 linhas | — |
| FI2 (RF04) | `DataAccessResourceFailureException` depois do método real de `AtualizacaoDeStatus.cancelar` | 503 `SERVICE_UNAVAILABLE` | `CANCELLED`, `cancelled_at` preenchido | `CONFIRMED`, `cancelledAt` nulo; POST às 10:00 → 409 | PATCH → 200 `CANCELLED` |
| FI3 (RF05 e RF02) | `QueryTimeoutException` em `ConsultaDeConflitos.ativosQueSobrepoem` | 503 na disponibilidade (sem `slots`) e na criação | — (falha antes de qualquer escrita) | 1 linha (inalterado); `confirmar` nunca chamado | disponibilidade 200 (16 horários); POST 201 |
| FI4 (RF02) | latência na 1ª chamada de `ConsultaDeConflitos` (latch), com a agenda presa | 503 para a outra criação após 10.027 ms; 201 para a lenta | — | 1 linha (nada duplicado) | POST → 201 em 12 ms |

Logs do tratador de erros na mesma execução (a resposta ao cliente nunca traz stack trace):

```text
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida (falha injetada no FI1)
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida depois do UPDATE (falha injetada no FI2)
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (QueryTimeoutException): consulta de conflitos excedeu o tempo (falha injetada no FI3)   (2x: disponibilidade e criação)
WARN  ... GlobalExceptionHandler : Falha de acesso ao banco (CannotAcquireLockException): Agenda ocupada por outra criação por mais de 10 s
ERROR ... GlobalExceptionHandler : Erro inesperado
java.lang.IllegalStateException: defeito simulado (variante do FI1)
	at ...ConfirmacaoDeAgendamento.confirmar(ConfirmacaoDeAgendamento.java:27)
	at ...CriacaoDeAgendamento.criar(CriacaoDeAgendamento.java:79)
	at org.springframework.transaction.interceptor.TransactionInterceptor.invoke(...)
	at ...ReservaDeHorario.reservar(ReservaDeHorario.java:48)
	at ...AppointmentController.criar(AppointmentController.java:89)
```

O stack trace da variante mostra o caminho da falha injetada: o spy em `confirmar` é chamado de dentro de `CriacaoDeAgendamento.criar`, que está sob o `TransactionInterceptor` (por isso o rollback), que é chamado pelo `ReservaDeHorario` (lock da agenda) a partir do controller.

Tempo de cada teste (relatório do Surefire):

| Teste | Tempo |
| --- | --- |
| `fi1FalhaDepoisDeGravarAntesDeConfirmar` | 3,000 s (inclui o primeiro acesso à aplicação) |
| `fi1VarianteDefeitoInesperado` | 0,042 s |
| `fi2FalhaDepoisDeAtualizarStatus` | 0,127 s |
| `fi3TimeoutNaConsultaDeConflitos` | 0,143 s |
| `fi4LatenciaNaConsultaDeConflitosSeguraAAgenda` | 10,112 s (espera real da agenda, `ESPERA_MAXIMA_SEGUNDOS = 10`) |

## Estabilidade: 5 execuções seguidas da classe no Docker

Inclui o FI4, que depende de duas threads e de tempo. Os 5 cenários passaram nas 5 execuções.

```text
== execução 1 (14:43:41)
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 38.85 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
== execução 2 (14:45:21)
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 38.86 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
== execução 3 (14:46:10)
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 36.93 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
== execução 4 (14:46:55)
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 35.35 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
== execução 5 (14:47:39)
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 37.44 s -- in Fault Injection (M5)
[INFO] BUILD SUCCESS
```

Na outra criação do FI4, o tempo até o 503 ficou entre 10.008 e 10.027 ms nas 7 execuções no Docker (as 5 seguidas, a registrada e a da suíte completa), sempre dentro da faixa conferida pelo teste (9,5 s a 15 s).

Suíte completa no Docker depois do M5: **167 testes passando** (162 do M4 + 5 do M5), sem regressão no BDD nem na concorrência. Ver [m5-testes.log](m5-testes.log).

## Contraprova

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
