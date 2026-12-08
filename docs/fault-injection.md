# Fault Injection - Injeção de falhas (Macro 5)

Objetivo do desafio: provocar falhas de propósito, num ambiente controlado, e verificar se a aplicação **responde adequadamente** e **preserva as regras de negócio e a consistência dos dados**. Não basta provocar a exceção (enunciado, p.4).

O enunciado pede no mínimo 2 cenários automatizados, de preferência com condições de falha distintas. Entregamos **5** (mais uma variante), cobrindo quatro condições diferentes:

| Condição de falha | Cenários |
| --- | --- |
| Exceção de banco **depois** de uma escrita, dentro da transação | FI1 (criação), FI2 (cancelamento) |
| Timeout **antes** de qualquer escrita | FI3 (disponibilidade e criação) |
| Latência (a operação demora, sem falhar) | FI4 (criação com a agenda presa) |
| Resposta malformada (a operação responde, mas com dado inválido) | FI5 (disponibilidade e criação) |

Na prática, são os três tipos clássicos de falha que se simulam com dublês de teste: exceção, latência e resposta malformada.

É injeção de falhas de **nível micro** (código): a falha é simulada com Mockito em componentes da própria aplicação, enquanto a aplicação inteira roda de verdade (Spring Boot em porta aleatória, H2 em memória, requisições HTTP reais pelo `RestTestClient`).

## Onde está

| Item | Arquivo |
| --- | --- |
| Testes (os 5 cenários e a variante, numa única classe) | [src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java](../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java) |
| Ponto do FI1 | [ConfirmacaoDeAgendamento.java](../src/main/java/com/agendafacil/agenda/ConfirmacaoDeAgendamento.java) (`confirmar`) |
| Ponto do FI2 | [AtualizacaoDeStatus.java](../src/main/java/com/agendafacil/agenda/AtualizacaoDeStatus.java) (`cancelar`) |
| Ponto do FI3, do FI4 e do FI5 | [ConsultaDeConflitos.java](../src/main/java/com/agendafacil/agenda/ConsultaDeConflitos.java) (`ativosQueSobrepoem`) |
| Transações que devem desfazer tudo | [CriacaoDeAgendamento.java](../src/main/java/com/agendafacil/agenda/CriacaoDeAgendamento.java), [CancelamentoDeAgendamento.java](../src/main/java/com/agendafacil/agenda/CancelamentoDeAgendamento.java) (`@Transactional`) |
| Lock da agenda (FI4) | [ReservaDeHorario.java](../src/main/java/com/agendafacil/agenda/ReservaDeHorario.java) |
| Tradução da falha em resposta HTTP | [GlobalExceptionHandler.java](../src/main/java/com/agendafacil/error/GlobalExceptionHandler.java) (`DataAccessException` → 503, outras → 500) |
| Evidências | [evidencias/falhas/](../evidencias/falhas/) |

## Como os testes funcionam

- **Pontos de injeção em componentes próprios.** Os três componentes ficam separados justamente para isso (`ConsultaDeConflitos` veio do M2, usado pela disponibilidade; `ConfirmacaoDeAgendamento` e `AtualizacaoDeStatus` foram criados no M3): não têm `@Transactional` próprio (participam da transação de quem chama) e são beans da aplicação, então o `@MockitoSpyBean` envolve o bean real. Repositórios do Spring Data não são espionados, porque são proxies gerados e espioná-los é frágil.
- **`@MockitoSpyBean` sobre o bean real.** O spy do Mockito mantém o comportamento real e só muda o método escolhido, com `doAnswer` (lógica própria, inclusive chamar o método real antes de falhar) ou `doThrow`. Com `doThrow` se injeta uma exceção; com `doAnswer`, uma espera (latência) ou um dado corrompido (resposta malformada). O papel desse objeto na classificação de dublês está em [Dublês de teste](#dublês-de-teste-stub-mock-e-spy).

- **Um único contexto Spring.** Cada combinação diferente de spies cria um contexto novo. Os três spies ficam juntos numa só classe, o que custa um contexto extra para a suíte. O reset padrão do spy, depois de cada teste, devolve o comportamento real.
- **Nenhuma asserção dentro do spy.** O spy roda na thread do servidor (Tomcat), não na do teste. Uma asserção lá dentro viraria uma resposta 500 e esconderia a causa. O spy só **guarda** o que observou (`AtomicLong`, `AtomicReference`) e lança a falha; as asserções ficam no teste, depois da resposta.
- **"Dentro da transação" × "depois da resposta".** Com JPA, gravar não é o mesmo que escrever no banco: o INSERT ou UPDATE pode ficar na memória até o commit. Por isso a criação e o cancelamento usam `saveAndFlush` antes do ponto de falha (decisão 5). Dentro do spy, a conferência é feita com `JdbcTemplate`, que usa **a mesma conexão da transação** em andamento e, por ser SQL puro, **não** dispara o flush automático do Hibernate: o que ele vê é o que já foi escrito. Depois da resposta, a conferência é uma consulta nova ao repositório, fora da transação da requisição. A primeira prova que a escrita aconteceu; a segunda prova que ela foi desfeita.
- **Sem `@Transactional` no teste.** A transação do teste esconderia o rollback real. A rotina comum de limpeza (`LimpezaDoBanco`) roda antes de cada teste, pela `IntegrationTestBase`.
- **Recuperação.** Todo cenário termina removendo a falha (`reset` do spy) e repetindo a operação, que precisa funcionar na hora.
- **Isolamento do FI4.** O FI4 dispara o POST lento numa thread própria. No encerramento, mesmo se uma asserção falhar no meio, o teste libera o latch e **espera** esse POST terminar (no máximo 30 s) antes de acabar. Sem isso, o POST lento gravaria 10:00 depois da limpeza do teste seguinte e o contaminaria (corrigido na `v1.1`; contraprova 5 em [evidencias/falhas/m5-fault-injection.md](../evidencias/falhas/m5-fault-injection.md#5-isolamento-do-fi4-uma-falha-no-fi4-não-pode-contaminar-o-teste-seguinte)).
- **Linha de resumo no log.** Cada teste escreve uma linha `FIx | ...` com o estado antes, dentro, depois e a recuperação. É a base das evidências.

Critério 503 × 500 (contrato): 503 `SERVICE_UNAVAILABLE` significa que uma dependência (o banco) falhou e a operação pode ser repetida depois; 500 `INTERNAL_ERROR` significa defeito inesperado da aplicação. Os cenários FI1 a FI4 simulam falhas de banco e por isso esperam 503; a variante do FI1 simula um defeito e o FI5, um dado corrompido, e os dois esperam 500.

### Dublês de teste: Stub, Mock e Spy

**Test Double** é o termo genérico para qualquer objeto que finge ser outro durante o teste. Meszaros (*xUnit Test Patterns*, 2007) define 5 tipos: Dummy, Stub, Spy, Mock e Fake. A diferença que mais gera confusão, entre Stub e Mock, está **em como o dublê é usado na verificação**, e não no que ele é:

| Tipo | Propósito | Verificação |
| --- | --- | --- |
| **Stub** | fornecer respostas controladas ("enlatadas") para o código testado | **de estado**: confere o resultado (`assertEquals`) |
| **Mock** | registrar as interações para conferir depois se a chamada esperada aconteceu | **de comportamento**: `verify(mock, times(1))...` |

A palavra **Spy** tem dois sentidos, que não são a mesma coisa:

| Termo | De onde vem | O que é |
| --- | --- | --- |
| **Test Spy** (tipo de dublê) | Meszaros, *xUnit Test Patterns* (2007) | Dublê que **registra as chamadas** que recebe, para que o teste as verifique **depois** |
| **`spy` do Mockito** (`@MockitoSpyBean`) | Recurso da ferramenta (documentação do Mockito) | Envolve um **objeto real**: executa o código real nos métodos não configurados (**comportamento parcial**), deixa substituir só os métodos escolhidos e registra as chamadas recebidas, o que habilita o `verify` |

O `@MockitoSpyBean` é, portanto, **a ferramenta**, e não um papel conceitual: o mesmo objeto do Mockito cumpre papéis diferentes, conforme a linha do teste. Spy e Mock também não são sinônimos.

| No teste | Papel conceitual | O que se verifica |
| --- | --- | --- |
| O bean real (`ConfirmacaoDeAgendamento`, `AtualizacaoDeStatus`, `ConsultaDeConflitos`) é envolvido pelo spy do Mockito e continua executando o código real nos métodos não configurados | Nenhum, por si só: é o recurso da ferramenta (objeto parcial) que permite injetar a falha num único método, sem trocar o componente inteiro | — |
| `doThrow(...)` e `doAnswer(...)` configuram a falha: exceção, latência ou dado corrompido | **Stub** (preparação de comportamento: resposta controlada) | **estado**: status HTTP, corpo de erro, linhas e status no banco, horários livres |
| `verify(confirmacao, never()).confirmar(any())` no FI3 e no FI5 | **Mock** (verificação de comportamento, pelo `verify`) | **interação**: a confirmação **não** pode ter sido chamada quando a verificação de conflito falhou |
| Registro das chamadas: o `verify` acima só funciona porque o spy do Mockito registra as chamadas recebidas; no FI5, o `doAnswer` também guarda quantas vezes a falha foi entregue (`chamadas`) e o que foi entregue (`entregues`) | **Spy** no sentido de Meszaros (registrar as chamadas para verificar depois) | quantas vezes a falha chegou a cada fluxo e com qual dado |

Por isso a verificação principal de todos os cenários é **de estado** (a resposta e os dados), e a de comportamento entra só onde a pergunta é "isso não pode ter acontecido".

## Resumo dos cenários

| Cenário | Funcionalidade | Falha injetada | Resposta | Dados |
| --- | --- | --- | --- | --- |
| FI1 | RF02 criar (RN07) | `DataAccessResourceFailureException` depois do `saveAndFlush` do `PENDING`, antes de confirmar | 503 | INSERT visto dentro da transação e desfeito; nenhum `PENDING`; horário continua livre |
| FI1 variante | RF02 criar | `IllegalStateException` no mesmo ponto | 500 sem stack trace | o mesmo rollback |
| FI2 | RF04 cancelar | `DataAccessResourceFailureException` depois do `saveAndFlush` do `CANCELLED` | 503 | UPDATE visto dentro da transação e desfeito; continua `CONFIRMED`; horário continua ocupado |
| FI3 | RF05 disponibilidade e RF02 criar | `QueryTimeoutException` na consulta de conflitos | 503 nas duas rotas | nenhum horário informado como livre; nada gravado; confirmação nunca chamada |
| FI4 | RF02 criar (decisão 7) | latência na consulta de conflitos de um pedido, que fica segurando a agenda | 503 para o outro pedido após ~10 s; 201 para o lento | exatamente 1 agendamento, nada duplicado |
| FI5 | RF05 disponibilidade e RF02 criar | consulta de conflitos devolve registro corrompido (fim antes do início) | 500 sem `slots` na disponibilidade; 409 na criação, decidido sobre o registro corrompido (o spy confirma que a falha chegou aos dois fluxos) | nenhum horário informado como livre; nada gravado (0 `PENDING`, `confirmar` nunca chamado); registro real intacto |

Execução da classe no Docker (`docker compose run --rm test test -Dtest=InjecaoDeFalhasTest`, `v1.2`, cuja classe de Fault Injection é a mesma da `v1.2.1` a menos do nome de uma constante; o log de origem foi gerado por esse mesmo comando), com a linha de resumo que cada cenário escreve e `Tests run: 6, Failures: 0`:

![Execução dos testes de Fault Injection](../evidencias/falhas/prints/01-execucao-fault-injection.png)

Nenhum dos cenários revelou defeito: em todos, a resposta e o estado dos dados foram os esperados, e a aplicação se recuperou assim que a falha foi removida. O FI4 e o FI5 expuseram **limitações de projeto** (operações lentas não têm timeout; um registro corrompido derruba a disponibilidade do dia inteiro), registradas nas fichas e nas melhorias.

### Correção × resiliência

Testes tradicionais validam a **correção** (o software faz a coisa certa) e a injeção de falhas valida a **resiliência** (o software reage bem quando a coisa errada acontece). Um sistema **frágil** deixa a falha de uma parte derrubar o fluxo principal ou corromper os dados; um sistema **resiliente** captura a falha, informa o usuário e não interrompe o que não depende dela. Nos cenários:

- **Consistência sob falha (FI1, FI2):** a falha no meio da escrita não deixa dado pela metade. A contraprova mostra a versão frágil: sem `@Transactional`, o mesmo FI1 deixa um `PENDING` órfão.
- **Falhar de forma segura (FI3, FI5):** quando não dá para verificar o conflito, a aplicação nunca diz que um horário está livre nem grava sem checar.
- **Isolamento da falha (FI4):** com a criação travada por uma operação lenta, as consultas continuam respondendo normalmente (disponibilidade em poucos ms durante a espera). A falha numa parte não derruba as outras, que é o comportamento de um sistema resiliente.
- **Recuperação:** em todos os cenários, removida a falha, a mesma operação funciona na hora, sem intervenção manual.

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
| Recuperação | mesmo POST → 201 `CONFIRMED` em 23 ms |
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
| Disponibilidade durante a espera | 200 em 7 ms, 19 horários (o pedido lento ainda não gravou nada) |
| Outro pedido (14:00) | 503 `SERVICE_UNAVAILABLE` depois de 10.011 ms (entre 10.008 e 10.016 ms nas execuções com log nesta versão; uma execução de 2026-12-06, no histórico do Git, commit `44b83cc`, deu 10.027 ms) |
| Banco durante a espera | 0 agendamentos |
| Pedido lento, depois de liberado | 201 |
| Depois | 1 agendamento (sem duplicar) |
| Recuperação | pedido das 14:00 de novo → 201 em 9 ms |
| Log | `WARN ... Falha de acesso ao banco (CannotAcquireLockException): Agenda ocupada por outra criação por mais de 10 s` |

**6. Análise e melhorias.** A proteção da decisão 7 se comportou como projetada: sob latência, os outros pedidos não ficam presos para sempre, não passam por cima da checagem de conflito e recebem uma resposta que pode ser repetida (503). O impacto ficou restrito à criação; as consultas continuaram respondendo. É o comportamento de um sistema resiliente: a falha numa parte (a criação) não derruba o restante (as consultas). O cenário também mostra limitações: (a) **a operação lenta não tem timeout**, então segura o lock e uma conexão do pool pelo tempo que a consulta durar, e todas as outras criações da agenda única ficam bloqueadas nesse período; (b) quem é recusado espera 10 s inteiros antes de saber, um tempo longo para uma API; (c) a disponibilidade mostrou 10:00 como livre enquanto o pedido das 10:00 estava em andamento. Esse último ponto não é defeito: a disponibilidade mostra o que está confirmado, e um pedido para 10:00 nesse momento esperaria a agenda e receberia 409. Melhorias: configurar um timeout de transação/consulta **menor** que a espera do lock (`@Transactional(timeout = ...)` ou `spring.transaction.default-timeout`), lembrando que a `TransactionTimedOutException` do Spring **não** é uma `DataAccessException` e cairia no 500 do tratador genérico, então precisaria ser mapeada para 503; tornar a espera do lock configurável (hoje é uma constante, por isso o teste leva 10 s); devolver `Retry-After` no 503; medir o tempo de espera do lock (métrica) para detectar contenção.

### FI5 - Dado malformado na consulta de conflitos (RF05 e RF02)

**1. Funcionalidade e ponto de processamento.** O mesmo ponto do FI3, `ConsultaDeConflitos.ativosQueSobrepoem`, nos dois fluxos que o usam: `GET /appointments/availability` (RF05) e `POST /appointments` (RF02).

**2. Falha introduzida.** Resposta malformada, e não exceção: o spy executa a consulta real e devolve cada registro **corrompido**, com o fim 60 minutos **antes** do início (como uma linha editada à mão no banco ou gravada por outro sistema sem validação). A consulta "funciona", mas o conteúdo é inválido. As cópias corrompidas são objetos novos, fora do contexto de persistência, para que a corrupção nunca seja gravada. O spy também **conta as chamadas e guarda o que entregou** (sem fazer asserções, pela regra de não afirmar dentro do spy), para que o teste prove que a falha chegou de fato a cada fluxo.

**3. Comportamento esperado.** A aplicação não pode "adivinhar" com um dado inválido. A disponibilidade não pode devolver lista de horários (nem vazia nem cheia), e a resposta não pode vazar detalhes internos. A criação no horário do registro corrompido, **recebendo** esse registro da consulta de conflitos, deve continuar tratando o horário como ocupado (RN04) e não pode gravar nada: nenhuma linha nova, nenhum `PENDING`, nenhuma confirmação, e o registro real sem alteração.

**4. Teste automatizado.** [`InjecaoDeFalhasTest.fi5DadoMalformadoNaConsultaDeConflitos`](../src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java)

**5. Resposta obtida e estado dos dados.**

| Momento | Observado |
| --- | --- |
| Antes | 1 agendamento (10:00 às 11:00) |
| Disponibilidade | consulta corrompida chamada 1 vez, entregando o registro das 10:00 com fim às 09:00; resposta 500 `INTERNAL_ERROR`, corpo sem `slots`, sem nome de exceção e sem stack trace |
| Criação às 10:00 | consulta corrompida chamada 1 vez, entregando o mesmo registro corrompido; resposta 409 `TIME_CONFLICT`: o registro corrompido continua contando como ocupado |
| Depois | 1 agendamento; 0 `PENDING`; `confirmar` nunca chamado; o registro real continua com o mesmo cliente, 10:00 às 11:00, `CONFIRMED` e sem `cancelledAt` |
| Recuperação | disponibilidade 200 com 16 horários (10:00 e vizinhos ocupados) |
| Log | `ERROR ... Erro inesperado` com `IllegalArgumentException: inicio deve ser anterior a fim: 2027-03-10T10:00 / 2027-03-10T09:00` em `Appointment.getPeriodo` |

**6. Análise e melhorias.** As regras de negócio foram preservadas: nenhum horário foi informado como livre com base num dado inválido, e a criação recusou o pedido em vez de gravar por cima do registro. Na disponibilidade, quem barrou o dado foi a validação do `Periodo` (o início precisa ser anterior ao fim), que existia desde o M1 por outro motivo. Na criação, o 409 é a **mesma** resposta que a aplicação daria sem a falha, e é isso que se espera dela: a decisão de conflito usa a **existência** de um registro ativo que o banco já encontrou pela sobreposição real (`ConsultaDeConflitos` devolve só os que se sobrepõem) e não o período corrompido em memória. Por isso o teste confere, além do 409, que a criação passou pela consulta corrompida e recebeu o registro com fim antes do início; sem essa conferência, o 409 poderia vir de um caminho que nem passou pela falha (ver a contraprova). Mas o resultado mostra duas limitações: (a) **um único registro corrompido derruba a disponibilidade do dia inteiro**, e não só o horário afetado; (b) a resposta é 500, o que é coerente com o critério do contrato (não é falha de dependência, é dado inconsistente), mas não diz ao cliente qual registro está com problema nem permite repetir com sucesso. Melhorias: impedir a corrupção na origem com uma restrição no banco (`CHECK (end_at > start_at)`); validar o registro na leitura e registrar no log o id do agendamento inválido; decidir explicitamente a política para o dado inválido (tratar o horário como ocupado e seguir calculando os demais, que preserva a RN04 e degrada só o horário afetado).

---

## Contraprova: os testes detectam a regressão

Para mostrar que os testes não passam "por acaso", regressões foram introduzidas temporariamente no código de produção e os testes foram executados (as alterações **não** foram versionadas). Trechos em [evidencias/falhas/m5-fault-injection.md](../evidencias/falhas/m5-fault-injection.md#contraprova); o log de cada execução das contraprovas 1 a 4 (com o `diff` da alteração e a saída sem cortes) está em [evidencias/falhas/contraprovas/](../evidencias/falhas/contraprovas/). A contraprova 5 tem um log resumido, só com as linhas de resultado do Surefire das duas execuções (antes e depois do ajuste), em [contraprova-isolamento-fi4.log](../evidencias/falhas/contraprova-isolamento-fi4.log).

| Regressão temporária | Resultado esperado |
| --- | --- |
| Remover `@Transactional` de `CriacaoDeAgendamento.criar` | FI1 falha: o `PENDING` fica órfão no banco depois do 503. É o sistema "frágil": a falha no meio do processamento deixa dado inconsistente |
| Trocar `saveAndFlush` por `save` em `AtualizacaoDeStatus.cancelar` | FI2 falha na conferência de dentro da transação: o UPDATE ainda não foi escrito no momento da falha. Prova que a conferência mede a escrita real no banco (decisão 5) |
| A criação decide o conflito pelo fim dos registros devolvidos (`a.getEndAt().isAfter(inicio)`), confiando no dado em memória | FI5 falha: com o fim corrompido, a criação às 10:00 é aceita (201) por cima do registro real. Sem a falha a mudança seria inofensiva, então só o FI5 a revela |
| A criação consulta o repositório direto, sem passar por `ConsultaDeConflitos` (o ponto de injeção) | FI5 falha na conferência de que a criação passou pela consulta corrompida (esperado 1 chamada, obtido 0). Antes da revisão de 2026-12-07 o teste **passava** com essa mudança: o 409 continuava vindo do registro real e nada provava que a falha tinha chegado à criação |
| O tratador de erros responde 500 para falhas de banco (contraprova do isolamento do FI4) | Antes da correção do FI4 (como na `v1.0`): **5** falhas, porque a variante do FI1 recebe 409, contaminada pelo POST lento do FI4. Depois (código atual): só FI1, FI2, FI3 e FI4 falham; a variante passa. As duas saídas estão registradas |

| | |
| --- | --- |
| ![Sem @Transactional: FI1 falha](../evidencias/falhas/prints/02-contraprova-sem-transactional.png) | ![save sem flush: FI2 falha](../evidencias/falhas/prints/03-contraprova-save-sem-flush.png) |
| ![FI5: dado em memória](../evidencias/falhas/prints/04-contraprova-fi5-dado-em-memoria.png) | ![FI5: sem ponto de injeção](../evidencias/falhas/prints/05-contraprova-fi5-sem-ponto-de-injecao.png) |
| ![Isolamento do FI4](../evidencias/falhas/prints/06-contraprova-isolamento-fi4.png) | |

## Limitações

- **Simula o sintoma, não a falha real.** A exceção lançada pelo Mockito tem o mesmo tipo que o Spring lançaria numa falha de banco, mas não há queda real de conexão, comportamento do pool (HikariCP), reconexão nem timeout do driver. O enunciado autoriza essa técnica (p.4). Falhas reais de infraestrutura seriam injeção de nível macro (engenharia do caos, por exemplo com Toxiproxy entre a aplicação e um banco em container), fora do escopo.
- **Latência por latch.** No FI4 a demora é um bloqueio no código, não uma consulta SQL lenta de verdade.
- **Corrupção simulada em memória.** No FI5 o dado inválido é fabricado pelo spy; o banco real continua íntegro (as colunas são `NOT NULL`, mas não há `CHECK` entre início e fim).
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
| Restrição `CHECK (end_at > start_at)` no banco e validação dos registros na leitura, com o id do registro inválido no log | FI5: impedir a corrupção na origem e degradar só o horário afetado, não o dia inteiro |

## Como rodar

```bash
# Docker
docker compose run --rm test test -Dtest=InjecaoDeFalhasTest

# Sem Docker
./mvnw test -Dtest=InjecaoDeFalhasTest        # Linux / macOS
mvnw.cmd test -Dtest=InjecaoDeFalhasTest      # Windows
```

A classe leva cerca de 15 s no Docker, dos quais ~10 s são a espera real da agenda no FI4. As linhas `FI1 | ...` a `FI5 | ...` no log resumem o que cada cenário observou.

## Evidências

Prints (em [evidencias/falhas/prints/](../evidencias/falhas/prints/)), gerados a partir da saída real registrada de cada execução:

| Print | O que mostra |
| --- | --- |
| [01-execucao-fault-injection.png](../evidencias/falhas/prints/01-execucao-fault-injection.png) | Execução da classe: avisos do tratador (`WARN Falha de acesso ao banco ...`), linhas `FI1 \|` a `FI5 \|` e `Tests run: 6, Failures: 0` |
| [02](../evidencias/falhas/prints/02-contraprova-sem-transactional.png) a [06](../evidencias/falhas/prints/06-contraprova-isolamento-fi4.png) | As 5 contraprovas: cada regressão temporária (`diff`) e o teste que a detecta, a partir dos logs em [contraprovas/](../evidencias/falhas/contraprovas/) e [contraprova-isolamento-fi4.log](../evidencias/falhas/contraprova-isolamento-fi4.log) |

Detalhes e saídas em texto:

- [evidencias/falhas/m5-fault-injection.md](../evidencias/falhas/m5-fault-injection.md): por cenário, o que foi observado antes, dentro da transação, na resposta, depois e na recuperação; a estabilidade em execuções repetidas; as 5 contraprovas
- [evidencias/falhas/m5-falhas-terminal.log](../evidencias/falhas/m5-falhas-terminal.log): saída da execução da classe (fonte do print 01)
- [evidencias/falhas/m5-testes.log](../evidencias/falhas/m5-testes.log): suíte completa passando (186 testes na `v1.2.1`; print em [evidencias/bdd/prints/03-suite-completa.png](../evidencias/bdd/prints/03-suite-completa.png))
