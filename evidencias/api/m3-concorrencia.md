# Evidência M3 - concorrência na criação (decisão 7) (2026-12-04)

Teste: `src/test/java/com/agendafacil/web/ConcorrenciaTest.java`. Em cada rodada, 10 threads ficam presas num `CountDownLatch` e são soltas juntas, cada uma fazendo um `POST /appointments` (ou `PATCH .../cancel`) pela API real em porta aleatória. Cada cenário é um `@RepeatedTest(5)`.

| Cenário | Esperado |
| --- | --- |
| `criacoesSimultaneasNoMesmoHorario` | 10 POSTs às 10:00 → exatamente 1×201, 9×409, 1 agendamento no banco |
| `criacoesSimultaneasSobrepostas` | 10 POSTs entre 09:30 e 10:15 (todos se sobrepõem) → 1×201, 9×409 |
| `criacoesSimultaneasSemConflito` | 10 POSTs de 08:00 a 17:00 (só encostam) → 10×201; o lock não bloqueia criações válidas |
| `cancelamentosSimultaneos` | 10 PATCHs no mesmo agendamento → 1×200, 9×409 |

## Antes: sem o lock (experimento)

![Concorrência sem o lock](prints-m3/13-concorrencia-sem-lock.png)

`ReservaDeHorario.reservar` foi alterado temporariamente para chamar `criacao.criar(novo)` direto, sem adquirir o lock, e a classe de teste foi executada uma vez. A alteração **não** foi versionada.

```text
$ docker compose run --rm test test -Dtest=ConcorrenciaTest
[ERROR] Tests run: 20, Failures: 10, Errors: 0, Skipped: 0, Time elapsed: 5.366 s <<< FAILURE! -- in com.agendafacil.web.ConcorrenciaTest
[ERROR]   ConcorrenciaTest.criacoesSimultaneasNoMesmoHorario:60  Expected size: 1 but was: 8
[ERROR]   ConcorrenciaTest.criacoesSimultaneasNoMesmoHorario:60  Expected size: 1 but was: 6
[ERROR]   ConcorrenciaTest.criacoesSimultaneasNoMesmoHorario:60  Expected size: 1 but was: 7
[ERROR]   ConcorrenciaTest.criacoesSimultaneasNoMesmoHorario:60  Expected size: 1 but was: 5
[ERROR]   ConcorrenciaTest.criacoesSimultaneasNoMesmoHorario:60  Expected size: 1 but was: 4
[ERROR]   ConcorrenciaTest.criacoesSimultaneasSobrepostas:78  Expected size: 1 but was: 10
[ERROR]   ConcorrenciaTest.criacoesSimultaneasSobrepostas:78  Expected size: 1 but was: 5
[ERROR]   ConcorrenciaTest.criacoesSimultaneasSobrepostas:78  Expected size: 1 but was: 2
[ERROR]   ConcorrenciaTest.criacoesSimultaneasSobrepostas:78  Expected size: 1 but was: 4
[ERROR]   ConcorrenciaTest.criacoesSimultaneasSobrepostas:78  Expected size: 1 but was: 5
```

"Expected size: 1 but was: N" é a quantidade de respostas 201: sem o lock, de 2 a 10 requisições foram aceitas para horários que se sobrepõem, todas as 10 rodadas de criação violaram a RN04. Os cenários sem conflito e de cancelamento (que não dependem desse lock) continuaram passando.

## Depois: com o lock, 5 execuções seguidas da classe

![Concorrência com o lock](prints-m3/14-concorrencia-com-lock.png)

Cada execução roda os 4 cenários 5 vezes (20 testes); no total, 25 rodadas de cada cenário, todas passando.

```text
== execução 1 (22:11:11)
[INFO] Tests run: 20, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.450 s -- in com.agendafacil.web.ConcorrenciaTest
[INFO] BUILD SUCCESS
== execução 2 (22:11:20)
[INFO] Tests run: 20, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.445 s -- in com.agendafacil.web.ConcorrenciaTest
[INFO] BUILD SUCCESS
== execução 3 (22:11:28)
[INFO] Tests run: 20, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.552 s -- in com.agendafacil.web.ConcorrenciaTest
[INFO] BUILD SUCCESS
== execução 4 (22:11:36)
[INFO] Tests run: 20, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.501 s -- in com.agendafacil.web.ConcorrenciaTest
[INFO] BUILD SUCCESS
== execução 5 (22:11:44)
[INFO] Tests run: 20, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.586 s -- in com.agendafacil.web.ConcorrenciaTest
[INFO] BUILD SUCCESS
```

## Na aplicação real

Ver a seção "Concorrência" de [m3-agendar-cancelar.md](m3-agendar-cancelar.md): 10 `curl` em paralelo (`xargs -P 10`) para o mesmo horário resultaram em 1×201 e 9×409.

## Limite

O `ReentrantLock` vale para uma única instância da aplicação (cenário do trabalho, decisão 7). Com várias instâncias, a proteção precisaria ir para o banco (restrição de exclusão, bloqueio de linha numa tabela de agenda ou nível de isolamento serializável).
