# Fault Injection - Injeção de falhas (Macro 5)

Objetivo do desafio: provocar falhas de propósito, num ambiente controlado, e verificar se a aplicação **responde adequadamente** e **preserva as regras de negócio e a consistência dos dados**. Não basta provocar a exceção (enunciado, p.4).

O enunciado pede no mínimo 2 cenários automatizados, de preferência com condições de falha distintas. Entregamos **4** (mais uma variante), cobrindo três condições diferentes:

| Condição de falha | Cenários |
| --- | --- |
| Exceção de banco **depois** de uma escrita, dentro da transação | FI1 (criação), FI2 (cancelamento) |
| Timeout **antes** de qualquer escrita | FI3 (disponibilidade e criação) |
| Latência (a operação demora, sem falhar) | FI4 (criação com a agenda presa) |

É injeção de falhas de **nível micro** (código): a falha é simulada com Mockito em componentes da própria aplicação, enquanto a aplicação inteira roda de verdade (Spring Boot em porta aleatória, H2 em memória, requisições HTTP reais pelo `RestTestClient`).

## Onde está

| Item | Arquivo |
| --- | --- |
| Testes (os 4 cenários e a variante, numa única classe) | [src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java](../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java) |
| Ponto do FI1 | [ConfirmacaoDeAgendamento.java](../src/main/java/com/agendafacil/agenda/ConfirmacaoDeAgendamento.java) (`confirmar`) |
| Ponto do FI2 | [AtualizacaoDeStatus.java](../src/main/java/com/agendafacil/agenda/AtualizacaoDeStatus.java) (`cancelar`) |
| Ponto do FI3 e do FI4 | [ConsultaDeConflitos.java](../src/main/java/com/agendafacil/agenda/ConsultaDeConflitos.java) (`ativosQueSobrepoem`) |
| Transações que devem desfazer tudo | [CriacaoDeAgendamento.java](../src/main/java/com/agendafacil/agenda/CriacaoDeAgendamento.java), [CancelamentoDeAgendamento.java](../src/main/java/com/agendafacil/agenda/CancelamentoDeAgendamento.java) (`@Transactional`) |
| Lock da agenda (FI4) | [ReservaDeHorario.java](../src/main/java/com/agendafacil/agenda/ReservaDeHorario.java) |
| Tradução da falha em resposta HTTP | [GlobalExceptionHandler.java](../src/main/java/com/agendafacil/error/GlobalExceptionHandler.java) (`DataAccessException` → 503, outras → 500) |
| Evidências | [evidencias/falhas/](../evidencias/falhas/) |

## Como os testes funcionam

- **Pontos de injeção em componentes próprios.** Os três componentes foram criados no M3 justamente para isso: não têm `@Transactional` próprio (participam da transação de quem chama) e são beans da aplicação, então o `@MockitoSpyBean` envolve o bean real. Repositórios do Spring Data não são espionados, porque são proxies gerados e espioná-los é frágil.
- **Spy, e não mock.** O spy mantém o comportamento real e só muda o método escolhido, com `doAnswer` (lógica própria, inclusive chamar o método real antes de falhar) ou `doThrow`. No material da disciplina, `doThrow` corresponde ao `mockRejectedValue` (exceção) e o `doAnswer` com espera corresponde ao `mockImplementation` com atraso (latência).
- **Um único contexto Spring.** Cada combinação diferente de spies cria um contexto novo. Os três spies ficam juntos numa só classe, o que custa um contexto extra para a suíte. O reset padrão do spy, depois de cada teste, devolve o comportamento real.
- **Nenhuma asserção dentro do spy.** O spy roda na thread do servidor (Tomcat), não na do teste. Uma asserção lá dentro viraria uma resposta 500 e esconderia a causa. O spy só **guarda** o que observou (`AtomicLong`, `AtomicReference`) e lança a falha; as asserções ficam no teste, depois da resposta.
- **"Dentro da transação" × "depois da resposta".** Com JPA, gravar não é o mesmo que escrever no banco: o INSERT ou UPDATE pode ficar na memória até o commit. Por isso a criação e o cancelamento usam `saveAndFlush` antes do ponto de falha (decisão 5). Dentro do spy, a conferência é feita com `JdbcTemplate`, que usa **a mesma conexão da transação** em andamento e, por ser SQL puro, **não** dispara o flush automático do Hibernate: o que ele vê é o que já foi escrito. Depois da resposta, a conferência é uma consulta nova ao repositório, fora da transação da requisição. A primeira prova que a escrita aconteceu; a segunda prova que ela foi desfeita.
- **Sem `@Transactional` no teste.** A transação do teste esconderia o rollback real. A rotina comum de limpeza (`LimpezaDoBanco`) roda antes de cada teste, pela `IntegrationTestBase`.
- **Recuperação.** Todo cenário termina removendo a falha (`reset` do spy) e repetindo a operação, que precisa funcionar na hora.
- **Linha de resumo no log.** Cada teste escreve uma linha `FIx | ...` com o estado antes, dentro, depois e a recuperação. É a base das evidências.

Critério 503 × 500 (contrato): 503 `SERVICE_UNAVAILABLE` significa que uma dependência (o banco) falhou e a operação pode ser repetida depois; 500 `INTERNAL_ERROR` significa defeito inesperado da aplicação. Os FI simulam falhas de banco e por isso esperam 503; a variante do FI1 simula um defeito e espera 500.

## Resumo dos cenários

| Cenário | Funcionalidade | Falha injetada | Resposta | Dados |
| --- | --- | --- | --- | --- |
| FI1 | RF02 criar (RN07) | `DataAccessResourceFailureException` depois do `saveAndFlush` do `PENDING`, antes de confirmar | 503 | INSERT visto dentro da transação e desfeito; nenhum `PENDING`; horário continua livre |
| FI1 variante | RF02 criar | `IllegalStateException` no mesmo ponto | 500 sem stack trace | o mesmo rollback |
| FI2 | RF04 cancelar | `DataAccessResourceFailureException` depois do `saveAndFlush` do `CANCELLED` | 503 | UPDATE visto dentro da transação e desfeito; continua `CONFIRMED`; horário continua ocupado |
| FI3 | RF05 disponibilidade e RF02 criar | `QueryTimeoutException` na consulta de conflitos | 503 nas duas rotas | nenhum horário informado como livre; nada gravado; confirmação nunca chamada |
| FI4 | RF02 criar (decisão 7) | latência na consulta de conflitos de um pedido, que fica segurando a agenda | 503 para o outro pedido após ~10 s; 201 para o lento | exatamente 1 agendamento, nada duplicado |

Nenhum dos cenários revelou defeito: em todos, a resposta e o estado dos dados foram os esperados, e a aplicação se recuperou assim que a falha foi removida. O FI4 expôs uma **limitação de projeto** (operações lentas não têm timeout), registrada na ficha e nas melhorias.

---

## Fichas

### FI1 - Exceção depois de gravar, antes de confirmar (RF02)

**1. Funcionalidade e ponto de processamento.** `POST /appointments` (RF02). A criação acontece numa transação (`CriacaoDeAgendamento.criar`): valida → grava como `PENDING` com `saveAndFlush` → `ConfirmacaoDeAgendamento.confirmar` muda para `CONFIRMED` → commit (RN07). O ponto escolhido é a entrada de `confirmar`: o registro já foi escrito no banco, mas ainda não foi confirmado.

**2. Falha introduzida.** O spy de `ConfirmacaoDeAgendamento` substitui `confirmar` por um `doAnswer` que conta as linhas e lê o status gravado (via `JdbcTemplate`, na conexão da transação) e então lança `DataAccessResourceFailureException` ("conexão com o banco perdida"), simulando a queda do banco no meio da operação.

**3. Comportamento esperado.** Resposta 503 `SERVICE_UNAVAILABLE` com a mensagem padrão, sem `id` no corpo. Rollback completo: o `PENDING` gravado some, nenhum agendamento fica pela metade (RN07) e o horário continua aparecendo como livre. Sem a falha, o mesmo pedido é aceito.

**4. Teste automatizado.** [`InjecaoDeFalhasTest.fi1FalhaDepoisDeGravarAntesDeConfirmar`](../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java)

**5. Resposta obtida e estado dos dados.**

| Momento | Observado |
| --- | --- |
| Antes | 0 agendamentos |
| Dentro da transação (no spy) | 1 linha, status `PENDING` |
| Resposta | 503 `{"code":"SERVICE_UNAVAILABLE","message":"Serviço temporariamente indisponível; tente novamente"}` |
| Depois da resposta | 0 linhas, 0 `PENDING`; 10:00 continua na disponibilidade (19 horários livres) |
| Recuperação | mesmo POST → 201 `CONFIRMED` em 79 ms |
| Log | `WARN ... Falha de acesso ao banco (DataAccessResourceFailureException): conexão com o banco perdida (falha injetada no FI1)` |

**6. Análise e melhorias.** A transação cumpriu o papel: o INSERT chegou ao banco (visto dentro da transação) e foi desfeito pela exceção, então o cliente nunca vê um agendamento `PENDING` nem um horário bloqueado por um pedido que falhou. A recuperação imediata mostra também que o lock da agenda (`ReservaDeHorario`) é liberado no `finally` mesmo quando a criação falha; se não fosse, o pedido seguinte esperaria 10 s e receberia 503. Como nada foi gravado, repetir o pedido depois de um 503 é seguro. Melhorias: devolver `Retry-After` no 503 para orientar o cliente; aceitar um cabeçalho `Idempotency-Key` no POST, para que uma repetição depois de uma falha **após** o commit (resposta perdida na rede) devolva o mesmo agendamento em vez de um 409 contra o próprio cliente; incluir um id de requisição no log e no corpo do erro (MDC) para rastrear a falha.

**Variante (defeito inesperado no mesmo ponto).** [`fi1VarianteDefeitoInesperado`](../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java): o spy lança `IllegalStateException`. Obtido: 500 `INTERNAL_ERROR`, sem o nome da exceção, a mensagem interna ou linhas de stack trace no corpo; dentro da transação havia 1 linha e depois da resposta 0. O stack trace completo fica só no log do servidor (`ERROR ... Erro inesperado`). Conclusão: a consistência não depende do tipo da exceção, porque qualquer `RuntimeException` desfaz a transação; só o código HTTP muda, de acordo com o critério 503 × 500.

### FI2 - Falha depois de atualizar o status (RF04)

**1. Funcionalidade e ponto de processamento.** `PATCH /appointments/{id}/cancel` (RF04). O cancelamento acontece numa transação (`CancelamentoDeAgendamento.cancelar`): lê o agendamento com bloqueio (`SELECT ... FOR UPDATE`) → confere RN05 → `AtualizacaoDeStatus.cancelar` muda para `CANCELLED`, registra `cancelledAt` e faz `saveAndFlush` → commit. O ponto escolhido é logo **depois** do `saveAndFlush`.

**2. Falha introduzida.** O spy de `AtualizacaoDeStatus` executa o método real (`callRealMethod`), lê o status e o `cancelled_at` gravados (via `JdbcTemplate`, na conexão da transação) e então lança `DataAccessResourceFailureException`.

**3. Comportamento esperado.** 503 `SERVICE_UNAVAILABLE`. Rollback do UPDATE: o agendamento continua `CONFIRMED`, sem `cancelledAt`, e o horário continua ocupado (não pode ser liberado por um cancelamento que falhou, RN06). Sem a falha, o mesmo cancelamento funciona.

**4. Teste automatizado.** [`InjecaoDeFalhasTest.fi2FalhaDepoisDeAtualizarStatus`](../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java)

**5. Resposta obtida e estado dos dados.**

| Momento | Observado |
| --- | --- |
| Antes | agendamento das 10:00 `CONFIRMED` (criado pelo POST) |
| Dentro da transação (no spy) | status `CANCELLED`, `cancelled_at` = 2027-03-01 09:00 |
| Resposta | 503 `SERVICE_UNAVAILABLE`, sem `status` no corpo |
| Depois da resposta | `CONFIRMED`, `cancelledAt` nulo; 10:00 fora da disponibilidade; novo POST às 10:00 → 409 `TIME_CONFLICT` |
| Recuperação | mesmo PATCH → 200 `CANCELLED`, `cancelledAt` 2027-03-01T09:00 |

**6. Análise e melhorias.** O UPDATE foi escrito e desfeito, e o horário não foi liberado indevidamente. O bloqueio de linha do `SELECT ... FOR UPDATE` também é solto no rollback, já que o PATCH seguinte não esperou nada. Repetir o cancelamento depois de um 503 é seguro: se a primeira tentativa tivesse dado certo e só a resposta se perdesse, a repetição receberia 409 `ALREADY_CANCELLED`, sem efeito colateral. Melhorias: `Retry-After` no 503; tratar o 409 `ALREADY_CANCELLED` como sucesso no cliente quando ele próprio está repetindo; log com id da requisição.

### FI3 - Timeout na consulta de conflitos (RF05 e RF02)

**1. Funcionalidade e ponto de processamento.** `ConsultaDeConflitos.ativosQueSobrepoem`, a consulta que diz quais agendamentos ativos ocupam um período. Ela é usada em dois fluxos: `GET /appointments/availability` (RF05), para calcular os horários livres, e `POST /appointments` (RF02), para aplicar a RN04 antes de gravar.

**2. Falha introduzida.** `doThrow(new QueryTimeoutException(...))`: a consulta "estoura o tempo" nas duas rotas.

**3. Comportamento esperado.** 503 nas duas rotas. A disponibilidade **não** pode devolver uma lista de horários (vazia ou cheia), porque seria uma informação falsa: nunca dizer que um horário está livre quando não foi possível verificar. A criação não pode gravar nem confirmar nada sem checar o conflito (RN04 e RN07).

**4. Teste automatizado.** [`InjecaoDeFalhasTest.fi3TimeoutNaConsultaDeConflitos`](../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java)

**5. Resposta obtida e estado dos dados.**

| Momento | Observado |
| --- | --- |
| Antes | 1 agendamento (10:00) |
| Disponibilidade | 503 `SERVICE_UNAVAILABLE`, corpo sem `slots` |
| Criação às 14:00 | 503 `SERVICE_UNAVAILABLE` |
| Depois | 1 agendamento; `ConfirmacaoDeAgendamento.confirmar` nunca foi chamado (`verify(..., never())`) |
| Recuperação | disponibilidade 200 com 16 horários (10:00 e vizinhos ocupados, 14:00 livre); criação às 14:00 → 201 |

**6. Análise e melhorias.** A aplicação falha de forma segura: o erro sobe da consulta até o tratador global, nenhum horário é informado e nada é gravado. Como a falha acontece antes de qualquer escrita, o FI3 não prova rollback (isso é papel do FI1 e do FI2); ele prova que a regra de negócio não é "pulada" quando a verificação falha. Melhorias: configurar de fato um timeout de consulta (`jakarta.persistence.query.timeout`), porque hoje ele não existe e o timeout é só simulado (ver FI4); circuit breaker (ex.: Resilience4j) para responder 503 imediatamente enquanto o banco estiver fora, em vez de cada requisição esperar a falha; um cache da disponibilidade com validade curta seria possível, mas trocaria "falhar com segurança" por "responder com dado possivelmente velho". Para agendamento, preferimos falhar.

### FI4 - Latência na consulta de conflitos com a agenda presa (RF02)

**1. Funcionalidade e ponto de processamento.** `POST /appointments` (RF02) com a proteção contra concorrência (decisão 7): `ReservaDeHorario` segura um lock único da agenda durante toda a criação, inclusive a consulta de conflitos, e quem chega depois espera no máximo 10 s (`ESPERA_MAXIMA_SEGUNDOS`) antes de desistir com `CannotAcquireLockException` → 503. O ponto escolhido é a consulta de conflitos de um pedido que **já está segurando o lock**. Esse caminho de desistência não tinha nenhum teste até o M5.

**2. Falha introduzida.** Latência, e não exceção: o spy de `ConsultaDeConflitos` faz a **primeira** chamada ficar presa num `CountDownLatch` (até o teste liberar) e depois executa o método real; as chamadas seguintes são normais. Usar latch em vez de `sleep` deixa o teste determinístico.

**3. Comportamento esperado.** O pedido lento (10:00) fica preso segurando a agenda. Durante a espera: a disponibilidade, que não passa pelo lock, responde normalmente; outro pedido de criação (14:00, sem conflito) espera até o limite de 10 s e recebe 503 `SERVICE_UNAVAILABLE`, sem gravar nada. Quando a latência acaba, o pedido lento termina com 201. Nada é duplicado e, com a agenda livre, o pedido recusado é aceito na hora.

**4. Teste automatizado.** [`InjecaoDeFalhasTest.fi4LatenciaNaConsultaDeConflitosSeguraAAgenda`](../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java) (cerca de 10 s, por causa da espera real da agenda).

**5. Resposta obtida e estado dos dados.**

| Momento | Observado |
| --- | --- |
| Pedido lento (10:00) | preso na consulta de conflitos, segurando a agenda |
| Disponibilidade durante a espera | 200 em 24 ms, 19 horários (o pedido lento ainda não gravou nada) |
| Outro pedido (14:00) | 503 `SERVICE_UNAVAILABLE` depois de 10.027 ms (entre 10.008 e 10.027 ms em 7 execuções no Docker) |
| Banco durante a espera | 0 agendamentos |
| Pedido lento, depois de liberado | 201 |
| Depois | 1 agendamento (sem duplicar) |
| Recuperação | pedido das 14:00 de novo → 201 em 12 ms |
| Log | `WARN ... Falha de acesso ao banco (CannotAcquireLockException): Agenda ocupada por outra criação por mais de 10 s` |

**6. Análise e melhorias.** A proteção da decisão 7 se comportou como projetada: sob latência, os outros pedidos não ficam presos para sempre, não passam por cima da checagem de conflito e recebem uma resposta que pode ser repetida (503). O impacto ficou restrito à criação; as consultas continuaram respondendo. O cenário também mostra limitações: (a) **a operação lenta não tem timeout**, então segura o lock e uma conexão do pool pelo tempo que a consulta durar, e todas as outras criações da agenda única ficam bloqueadas nesse período; (b) quem é recusado espera 10 s inteiros antes de saber, um tempo longo para uma API; (c) a disponibilidade mostrou 10:00 como livre enquanto o pedido das 10:00 estava em andamento. Esse último ponto não é defeito: a disponibilidade mostra o que está confirmado, e um pedido para 10:00 nesse momento esperaria a agenda e receberia 409. Melhorias: configurar um timeout de transação/consulta **menor** que a espera do lock (`@Transactional(timeout = ...)` ou `spring.transaction.default-timeout`), lembrando que a `TransactionTimedOutException` do Spring **não** é uma `DataAccessException` e cairia no 500 do tratador genérico, então precisaria ser mapeada para 503; tornar a espera do lock configurável (hoje é uma constante, por isso o teste leva 10 s); devolver `Retry-After` no 503; medir o tempo de espera do lock (métrica) para detectar contenção.

---

## Contraprova: os testes detectam a regressão

Para mostrar que os testes não passam "por acaso", duas regressões foram introduzidas temporariamente no código de produção e os testes foram executados (as alterações **não** foram versionadas). Saídas completas em [evidencias/falhas/m5-fault-injection.md](../evidencias/falhas/m5-fault-injection.md#contraprova).

| Regressão temporária | Resultado esperado |
| --- | --- |
| Remover `@Transactional` de `CriacaoDeAgendamento.criar` | FI1 falha: o `PENDING` fica órfão no banco depois do 503. É o sistema "frágil": a falha no meio do processamento deixa dado inconsistente |
| Trocar `saveAndFlush` por `save` em `AtualizacaoDeStatus.cancelar` | FI2 falha na conferência de dentro da transação: o UPDATE ainda não foi escrito no momento da falha. Prova que a conferência mede a escrita real no banco (decisão 5) |

## Limitações

- **Simula o sintoma, não a falha real.** A exceção lançada pelo Mockito tem o mesmo tipo que o Spring lançaria numa falha de banco, mas não há queda real de conexão, comportamento do pool (HikariCP), reconexão nem timeout do driver. O enunciado autoriza essa técnica (p.4). Falhas reais de infraestrutura seriam injeção de nível macro (engenharia do caos, por exemplo com Toxiproxy entre a aplicação e um banco em container), fora do escopo.
- **Latência por latch.** No FI4 a demora é um bloqueio no código, não uma consulta SQL lenta de verdade.
- **H2 em memória nos testes.** A aplicação usa H2 em arquivo; outro banco (ex.: PostgreSQL) pode ter outros níveis de isolamento e mensagens de erro, embora as exceções do Spring sejam as mesmas.
- **Uma instância.** O lock da agenda (FI4) vale para uma única instância da aplicação (decisão 7).

## Melhorias propostas (consolidado)

| Melhoria | Motivação (cenário) |
| --- | --- |
| Cabeçalho `Retry-After` nas respostas 503 | todos: o 503 diz "tente de novo", mas não quando |
| `Idempotency-Key` no POST de criação | FI1: repetir com segurança mesmo se a falha acontecer depois do commit |
| Timeout de transação/consulta menor que a espera do lock, com `TransactionTimedOutException` mapeada para 503 | FI3 e FI4: hoje não há timeout real; uma operação lenta segura a agenda |
| Espera do lock configurável (propriedade) | FI4: 10 s fixos é muito para uma API e deixa o teste lento |
| Circuit breaker no acesso ao banco | FI3: com o banco fora, responder 503 na hora em vez de esperar cada falha |
| Id de requisição no log e no corpo do erro (MDC) | todos: ligar a resposta que o cliente viu ao log do servidor |
| Health check (Spring Boot Actuator) com o banco | todos: tirar a instância do ar enquanto o banco estiver indisponível |

## Como rodar

```bash
# Docker
docker compose run --rm test test -Dtest=InjecaoDeFalhasTest

# Sem Docker
./mvnw test -Dtest=InjecaoDeFalhasTest        # Linux / macOS
mvnw.cmd test -Dtest=InjecaoDeFalhasTest      # Windows
```

A classe leva cerca de 35 s no Docker (cerca de 22 s com o Maven Wrapper local), dos quais ~10 s são a espera real da agenda no FI4. As linhas `FI1 | ...` a `FI4 | ...` no log resumem o que cada cenário observou.

## Evidências

- [evidencias/falhas/m5-fault-injection.md](../evidencias/falhas/m5-fault-injection.md): por cenário, o que foi observado antes, dentro da transação, na resposta, depois e na recuperação; a contraprova
- [evidencias/falhas/m5-falhas-terminal.log](../evidencias/falhas/m5-falhas-terminal.log): saída da execução da classe, com as linhas de resumo e os logs do tratador de erros
- [evidencias/falhas/m5-testes.log](../evidencias/falhas/m5-testes.log): suíte completa passando
