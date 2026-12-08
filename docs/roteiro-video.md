# Roteiro do vídeo

A gravação acontece no M8, a partir da tag **`v1.2.1`** (versão final). O roteiro cobre os 5 pontos do enunciado (p.6): apresentação (com consultas e agendar/cancelar), BDD, Fault Injection, Desempenho e Conclusão. Duração total prevista: cerca de 11,5 minutos. No fim deste arquivo está o [checklist operacional da gravação](#checklist-operacional-da-gravação).

## Antes de gravar

1. **Versão: tag `v1.2.1`** (versão final; ver a seção "Versões" do README). Gravar a partir de um clone da tag: `git checkout v1.2.1` e conferir com `git describe --tags` (deve mostrar `v1.2.1`) e `git rev-parse --short HEAD` (deve mostrar o commit da tag na tabela "Versões" do README). A `v1.2.1` tem 186 testes (Cucumber com `Tests run: 17`; FI com `Tests run: 6`) e corrige um defeito de entrada da criação (data inexistente, como 2027-02-29, era gravada em outro dia). A correção muda só a leitura do corpo do `POST /appointments` e o tratador de erros; o endpoint medido no M7 (`GET /appointments/availability`) não passa por esse código, e a `v1.0` e a `v1.2.1`, medidas alternadas na mesma sessão, não mostraram diferença entre si (ver `docs/desempenho.md`, "Versão final").
2. Não gravar a partir da `v1.0`, da `v1.1` nem da `v1.2`: as duas primeiras mostrariam `Tests run: 14` e `Tests run: 15` no Cucumber, e a `v1.2` ainda tem o defeito das datas (176 testes). Se depois da `v1.2.1` entrar outra correção de defeito, criar `v1.2.2`, conferir o desempenho de novo e regravar os trechos afetados.
3. Padrão comum: 1920×1080, fonte grande no terminal e no editor, mesmo tema e mesmo ajuste de volume.

## Apresentação (1 min)

1. Contexto: AgendaFácil, API REST de agendamento de serviços (pequenos negócios).
2. Funcionalidades escolhidas: RF01 a RF05 e RN01 a RN07.
3. Tecnologias: Java 21, Spring Boot 4.1.3, H2, JUnit 6, Cucumber 8.1, Mockito, springdoc 3.1, k6 2.3, Docker.
4. Estrutura: mostrar a árvore do repositório (`src/main`, `src/test`, `docs/`, `evidencias/`, `desempenho/`).
5. Banco: H2 em arquivo dentro do volume Docker `agendafacil-data`; mostrar rapidamente que os dados sobrevivem a `docker compose down` + `up`.
6. Subida: `docker compose up -d --build app` e abrir `http://localhost:8080/swagger-ui.html`.

## Consultas (45 s)

Pré-condição: aplicação no ar e alguns agendamentos criados pelo POST, incluindo um cancelado, em 2027-03-10 (o trecho "Agendar e cancelar" deixa esse estado pronto).

1. Swagger, `GET /services`: mostrar nome, descrição, preço e duração (RF01). O Swagger mostra o preço como `50`; para mostrar as duas casas (`50.00`) da resposta real, usar `curl -s localhost:8080/services` no terminal.
2. `GET /appointments`: lista com um `CONFIRMED` e um `CANCELLED` (com `cancelledAt`); `GET /appointments/{id}` de um deles (RF03).
3. `GET /appointments/availability?serviceId=1&date=2027-03-10` (RF05): apontar que o horário ocupado e os vizinhos que se sobrepõem somem, que os encostados (09:00 e 11:00) continuam, e que o horário do cancelado aparece (RN06).
4. Um erro rápido: `date=2020-01-01` → 400 `PAST_DATE` no formato `{code, message}`.

## Agendar e cancelar (45 s)

Pré-condição: aplicação no ar com o banco zerado (`docker compose down -v` e `docker compose up -d app`). Este trecho pode ser gravado **antes** do trecho "Consultas", porque cria os dados que ele usa.

1. Swagger, `POST /appointments` com Ana às `2027-03-10T10:00` (Corte, 60 min): 201, status `CONFIRMED`, `endAt` calculado e cabeçalho `location` (RF02, RN07).
2. Mesmo corpo com `10:30`: 409 `TIME_CONFLICT` (RN04). Logo depois `11:00`: 201, encostar não é conflito (decisão 3).
3. Um erro de entrada rápido: corpo sem `clientContact` → 400 `VALIDATION_ERROR` com o campo na mensagem (RN01).
4. `PATCH /appointments/{id}/cancel` no agendamento das 11:00: 200, `CANCELLED` com `cancelledAt` (RF04). Repetir o PATCH: 409 `ALREADY_CANCELLED` (RN05).
5. Fechar mostrando no terminal o teste de concorrência (`docker compose run --rm test test -Dtest=ConcorrenciaTest`): 10 requisições simultâneas, 1 aceita e 9 rejeitadas, 5 rodadas seguidas. Citar em uma frase que, sem o lock, o mesmo teste aceitou até 8 agendamentos no mesmo horário e até 10 em horários sobrepostos (`evidencias/api/m3-concorrencia.md`).

## BDD (2 min)

Pré-condição: terminal na pasta do projeto e `evidencias/bdd/cucumber-report.html` (ou `target/cucumber-report.html` depois da execução) pronto para abrir no navegador. Se a execução ao vivo falhar por algum motivo de ambiente, os prints de `evidencias/bdd/prints/` mostram a mesma execução registrada.

1. Ideia em uma frase (15 s): BDD descreve o comportamento do ponto de vista do usuário, em Dado → Quando → Então, numa linguagem que o PO consegue ler e validar; o Cucumber liga cada frase a um método Java.
2. Abrir `src/test/resources/features/agendamento.feature` (30 s): mostrar o cabeçalho "Como… / Quero… / Para…", o `Contexto` e o esquema C2 (conflito exato, começa durante e termina durante), lendo um cenário em voz alta. Citar que são 10 cenários de criação e cancelamento (11 com o de consulta de serviços, RF01), cobrindo RN01 a RN07 e as decisões 2 e 3, com sucesso, falha e regra de negócio (`docs/bdd.md`).
3. Mostrar `AgendamentoSteps.java` (30 s): o texto do `@Quando` bate com a frase do `.feature` e `{string}`/`{dia}` viram parâmetros; a ação vai pela API real e o "Então" confere status, código, mensagem e o banco. Apontar que `deveConfirmarOAgendamento` confere no banco o `CONFIRMED` e a ausência de `PENDING`, que ficaram fora do `.feature` por serem detalhes internos. "Amanhã" vem do `Clock` fixo, não da data do computador.
4. Rodar `docker compose run --rm test test -Dtest=RunCucumberTest` (30 s, cortar a espera da compilação) e mostrar os passos com ✔ e `Tests run: 17, Failures: 0`.
5. Abrir o relatório HTML do Cucumber (15 s) e expandir C4 "Cancelar agendamento e liberar o horário": cancelado, o horário volta à disponibilidade e outro cliente consegue agendar. Se houver tempo, C7: o relógio avança 30 minutos e a nova tentativa de cancelar não muda a data do primeiro cancelamento.

## Fault Injection (2,5 min)

Pré-condição: terminal na pasta do projeto, `docs/fault-injection.md` aberto e o editor em `src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java`.

1. Ideia em uma frase: "quebrar de propósito, num ambiente controlado, e conferir se a aplicação responde direito **e** mantém os dados consistentes". Mostrar a tabela "Resumo dos cenários" de `docs/fault-injection.md`: 5 cenários, quatro condições (exceção depois de gravar, timeout antes de gravar, latência e resposta malformada).
2. Pontos de injeção: abrir `ConfirmacaoDeAgendamento.confirmar` (chamado depois do `saveAndFlush` do `PENDING`) e `AtualizacaoDeStatus.cancelar` (que faz o próprio `saveAndFlush`; o FI2 lança a falha logo depois dele), os dois dentro da transação, e `ConsultaDeConflitos`. Citar que são componentes da própria aplicação, espionados com `@MockitoSpyBean`, nunca repositórios.
3. No teste do FI1, mostrar o `doAnswer`: conta as linhas **dentro** da transação e lança `DataAccessResourceFailureException`. Explicar "dentro × depois": dentro havia 1 linha `PENDING`, depois da resposta 0, ou seja, rollback.
4. Rodar `docker compose run --rm test test -Dtest=InjecaoDeFalhasTest` e mostrar as linhas `FI1 | ...` a `FI5 | ...` e os `WARN Falha de acesso ao banco (...)`. Cortar na edição a espera de ~10 s do FI4. Fechar no `Tests run: 6, Failures: 0`.
5. FI4 em uma frase, com a palavra "resiliência": com uma consulta lenta segurando a agenda, a outra criação espera 10 s e recebe 503, sem duplicar nada, **e as consultas continuam respondendo**: a falha numa parte não derruba as outras (sistema resiliente, e não frágil). Limitação: a operação lenta não tem timeout.
6. FI5 em uma frase: com um registro corrompido (fim antes do início), a disponibilidade responde 500 sem inventar horários livres e a criação, que comprovadamente recebe o registro corrompido, o trata como ocupado e não grava nada; limitação: um único registro ruim derruba a disponibilidade do dia inteiro (melhoria: `CHECK (end_at > start_at)` no banco).
7. Contraprova em uma frase: sem o `@Transactional` na criação, o mesmo FI1 falha porque o `PENDING` fica órfão no banco (`evidencias/falhas/m5-fault-injection.md`).
8. Dublês de teste, com o código aberto (seção "Dublês de teste" de `docs/fault-injection.md`): "O `@MockitoSpyBean` é o spy do Mockito: ele envolve o bean real e deixa trocar só o método onde injetamos a falha. Quando configuramos a falha com `doThrow` ou `doAnswer`, ele faz o papel de **stub**, e verificamos o **estado**: a resposta e o banco. No FI3 e no FI5, o `verify(confirmacao, never())` faz o papel de **mock**: verifica o **comportamento**, ou seja, que a confirmação não foi chamada. No sentido do Meszaros, Test Spy é o dublê que registra as chamadas para verificar depois, e é esse registro que permite o `verify`. Então o spy do Mockito é a ferramenta, e stub, mock e spy são os papéis."
9. Melhorias (tabela final de `docs/fault-injection.md`): `Retry-After` no 503, `Idempotency-Key`, timeout menor que a espera do lock, circuit breaker.

## Desempenho (3 min)

Pré-condição: terminal na pasta do clone da `v1.2.1`, Docker aberto, `desempenho/carga.js` aberto no editor, `evidencias/desempenho/prints/07-comparativo-A-B.png` pronto para abrir. **Antes de começar a gravar**, subir a aplicação no perfil `carga` e esperar a massa (ver checklist, passo D), para não gastar tempo do vídeo com a subida.

1. **O que é e de que tipo** (20 s). Fala: "No desafio de desempenho medimos o endpoint de disponibilidade, `GET /appointments/availability`, com 567 agendamentos no banco. Pela classificação dos testes de desempenho, isso é um **teste de carga**: carga esperada, curta, para ver como a aplicação se comporta. Não é teste de estresse, porque não procuramos o ponto de ruptura, nem de resistência, que duraria horas." Tela: `docs/desempenho.md`, seção "Tipo de teste e modelo de carga".
2. **Experimentos A e B** (20 s). Fala: "O experimento A tem 10 usuários virtuais simultâneos durante 1 minuto; o B tem 30, também por 1 minuto. É o mesmo endpoint e a mesma massa, e antes de cada rodada a aplicação é recriada e aquecida por 30 segundos, sem medir. Fizemos 3 rodadas de cada, alternando A e B, e reportamos a mediana."
3. **O script** (30 s). Tela: `desempenho/carga.js`. Apontar: `vus` e `duration` (o 10 ou 30 vem de `-e VUS`); o `setup()`, que aborta se a massa não estiver completa; os `check`, que conferem que a resposta traz **exatamente 2 horários livres**, a quantidade que a massa deixa livre (correção, não só velocidade); o `sleep(0.1)`; e os `thresholds`. Fala sobre a pausa: "Cada usuário espera 0,1 segundo entre uma requisição e outra, que é o *think time* de um usuário. Por isso não usamos *ramp-up*: o enunciado pede uma quantidade fixa de usuários simultâneos, então o minuto inteiro é o platô, e o aquecimento faz a estabilização." Fala sobre os `thresholds`: "Eles são o critério de aprovação, um SLO de referência didática: p95 abaixo de 2 segundos e menos de 1% de erros. Eles não aumentam a carga."
4. **Execução real** (30 s, cortar a espera na edição). Rodar `docker compose -p agendafacil-carga run --rm k6 run -e VUS=10 -e NOME=video-A carga.js` e mostrar o resumo final: `http_req_duration` (avg e p(95)), `http_reqs` (taxa), `http_req_failed` 0,00%, `checks` 100% e os `thresholds` com ✓. Fala: "Essa é uma execução feita agora, para mostrar o processo; os números da comparação são as medianas das 3 rodadas registradas." Se os valores ao vivo forem diferentes dos registrados (é esperado que variem um pouco, ainda mais se a máquina for outra), **dizer isso** e não trocar os valores documentados.
5. **Comparativo** (30 s). Tela: `07-comparativo-A-B.png`. Fala: "O tempo médio foi de 1,41 para 1,43 milissegundo. O p95 foi de 2,01 para 2,33 milissegundos, 16% a mais. As requisições por segundo foram de 97,73 para 293,15, exatamente três vezes. A taxa de erros foi zero nos dois."
6. **Interpretação** (30 s). Fala: "O RPS triplicou porque triplicamos os usuários, e cada um faz no máximo uma requisição a cada 0,1 segundo mais o tempo de resposta: 293 por segundo é o teto do nosso script, não a capacidade máxima da aplicação. O p95 subiu um pouco, então a cauda engordou levemente com 30 usuários, mas são décimos de milissegundo e não houve nenhum erro. Comparando com o SLO de referência, p95 abaixo de 2 segundos e menos de 1% de erros, os dois experimentos atendem com folga. O que esses testes **não** mostram é o limite da aplicação: com 30 usuários a CPU ficou entre 10% e 14% de um núcleo."
7. **Limitações e melhorias** (15 s). Fala: "O k6 rodou na mesma máquina da aplicação, e as métricas incluem as 2 requisições de preparação do `setup()`, o que é desprezível no médio e no p95. Como melhorias: um índice na tabela de agendamentos para a consulta de conflitos, cache da disponibilidade e, como próximo experimento, um teste de **estresse** com usuários crescentes para encontrar o ponto de saturação."

## Conclusão (1 min)

Pré-condição: tela com a árvore do repositório ou com o README; se usar um slide de fechamento, ele deve vir **depois** das demonstrações reais.

1. **BDD** (15 s). Fala: "Com o BDD, os cenários em Dado, Quando e Então viraram uma especificação executável: cada regra de negócio tem um cenário que roda contra a API real, e comprovamos que eles falham quando a regra é quebrada."
2. **Fault Injection** (15 s). Fala: "Na injeção de falhas, aprendemos que não basta ver a exceção: conferimos o banco **dentro** da transação, onde a escrita já existia, e **depois** da resposta, onde ela foi desfeita. É isso que prova a consistência dos dados."
3. **Desempenho** (10 s). Fala: "No desempenho, medir uma vez só não basta: repetimos 3 rodadas, recriamos a aplicação e aquecemos antes, para poder comparar 10 e 30 usuários com segurança."
4. **Limitações** (15 s). Fala: "As limitações: a injeção de falhas é de nível micro, com dublês do Mockito, e não derruba o banco de verdade; o lock contra concorrência vale para uma instância só; usamos H2; os testes de carga não mostram a capacidade máxima; e o k6 rodou na mesma máquina da aplicação."
5. **Melhorias** (5 s). Fala: "Como próximos passos: timeout real e circuit breaker para falhas de banco, injeção de falhas no nível de infraestrutura, por exemplo com Toxiproxy, índice e cache no banco, PostgreSQL e um teste de estresse." Tela: tabelas finais de `docs/fault-injection.md` e `docs/desempenho.md`.

## Checklist operacional da gravação

Marcar cada item **durante** a gravação. O primeiro item (a tag `v1.2.1` publicada) é feito antes, porque a gravação parte dela.

### A. Versão

- [ ] Tag `v1.2.1` publicada no GitHub (commit na tabela "Versões" do README)
- [ ] Clone limpo: `git clone https://github.com/marcosffp/agendafacil.git && cd agendafacil && git checkout v1.2.1`
- [ ] `git describe --tags` mostra `v1.2.1`
- [ ] `git diff --stat v1.0 v1.2.1 -- src/main` lista só a leitura do corpo do POST, o tratador de erros e ajustes sem efeito no endpoint medido (falar isso em uma frase na apresentação)

### B. Ambiente

- [ ] 1920×1080, fonte grande no terminal e no editor, notificações desligadas
- [ ] Docker aberto; `docker compose run --rm test test -Dtest=PeriodoTest` uma vez antes, para baixar as dependências e não gravar a espera

### C. Ordem de gravação e comandos

| Trecho | Comandos | Telas e arquivos abertos | Evidência a mostrar |
| --- | --- | --- | --- |
| Agendar e cancelar (gravar primeiro: cria os dados) | `docker compose down -v`; `docker compose up -d --build app` | Swagger `http://localhost:8080/swagger-ui.html` | 201 com `location`, 409 `TIME_CONFLICT`, 201 encostado, 400 `VALIDATION_ERROR`, 200 `CANCELLED`, 409 `ALREADY_CANCELLED`; depois `docker compose run --rm test test -Dtest=ConcorrenciaTest` (`Tests run: 20`) |
| Apresentação | — | árvore do repositório, README | RF01 a RF05, tecnologias, persistência (`down` + `up` sem `-v`) |
| Consultas | — | Swagger | `GET /services`, `/appointments`, `/appointments/{id}`, disponibilidade em 2027-03-10, 400 `PAST_DATE` |
| BDD | `docker compose run --rm test test -Dtest=RunCucumberTest` | `agendamento.feature`, `AgendamentoSteps.java`, `target/cucumber-report.html` | passos com ✔ e `Tests run: 17, Failures: 0`; no relatório, C4, C7 e C10 |
| Fault Injection | `docker compose run --rm test test -Dtest=InjecaoDeFalhasTest` | `docs/fault-injection.md` (resumo e dublês), `InjecaoDeFalhasTest.java`, `ConfirmacaoDeAgendamento.java` | linhas `FI1 \|` a `FI5 \|`, `WARN Falha de acesso ao banco`, `Tests run: 6, Failures: 0` |
| Desempenho | passo D abaixo | `desempenho/carga.js`, `docs/desempenho.md`, `07-comparativo-A-B.png` | resumo do k6 ao vivo com ✓ nos `thresholds`; comparativo A × B |
| Conclusão | — | README / tabelas de melhorias | — |

### D. Desempenho ao vivo

```bash
export SPRING_PROFILES_ACTIVE=carga            # PowerShell: $env:SPRING_PROFILES_ACTIVE="carga"
docker compose down                            # liberar a porta 8080 do perfil padrão
docker compose -p agendafacil-carga up -d --build app
docker compose -p agendafacil-carga logs app | grep "MASSA PRONTA"     # esperar: MASSA PRONTA: 567 registros (PowerShell: | Select-String "MASSA PRONTA")
docker compose -p agendafacil-carga run --rm k6 run -e VUS=10 -e DURACAO=30s -e NOME=aquecimento-video carga.js   # fora da gravação
docker compose -p agendafacil-carga run --rm k6 run -e VUS=10 -e NOME=video-A carga.js                            # gravar
docker compose -p agendafacil-carga down -v
```

Os arquivos `desempenho/resultados/video-A*.json` gerados ao vivo **não** substituem as rodadas do M7: não versioná-los (ou apagá-los) e não misturá-los às medianas.

### E. Resultados que serão falados (fonte: `docs/desempenho.md`, medianas de 3 rodadas na `v1.0`; a `v1.2.1` foi conferida lado a lado com a `v1.0`, sem diferença)

| Métrica | A (10 VUs) | B (30 VUs) |
| --- | --- | --- |
| Tempo médio | 1,41 ms | 1,43 ms |
| p95 | 2,01 ms | 2,33 ms |
| RPS | 97,73 | 293,15 |
| Taxa de erros | 0% | 0% |
| SLO de referência (p95 < 2 s, erros < 1%) | atende | atende |

### F. Depois de gravar (ações da equipe)

- [ ] Conferir que o vídeo tem os 5 pontos e que não é só slides
- [ ] Publicar o vídeo e testar o link numa janela anônima
- [ ] Preencher no README o link do vídeo (só documentação; não muda a versão gravada)
- [ ] Enviar ao professor o link do repositório e o do vídeo
