# Roteiro do vídeo

A gravação acontece só no M8, a partir da tag `v1.0`. Cada macro acrescenta aqui o roteiro do seu trecho.

## Antes de gravar - escrito no M6

1. Gravar a partir de um clone da tag: `git checkout v1.0` e `git rev-parse HEAD` deve mostrar `cd900cd7ac5a15d5d8587ba9e189c920eafddf87` (ver `docs/desempenho.md`).
2. Se depois da tag entrar uma correção (`v1.0.1`), regravar os trechos afetados a partir da nova tag.
   - **A decidir pela equipe:** a revisão da auditoria (2026-12-07) mudou só testes e documentação, depois da `v1.0` (o `src/main` é o mesmo). Os trechos de BDD e Fault Injection abaixo descrevem os testes **atuais** (15 execuções no Cucumber, FI5 revisado). Gravados a partir da `v1.0`, mostrariam os testes anteriores (`Tests run: 14`). Para mostrar a versão atual, gravar esses dois trechos a partir de um commit que inclua a revisão (ou de uma nova tag).
3. Padrão comum: 1920×1080, fonte grande no terminal e no editor, mesmo tema e mesmo ajuste de volume.

## Apresentação (1 min) - escrito no M1

1. Contexto: AgendaFácil, API REST de agendamento de serviços (pequenos negócios).
2. Funcionalidades escolhidas: RF01 a RF05 e RN01 a RN07.
3. Tecnologias: Java 21, Spring Boot 4.1.3, H2, JUnit 6, Cucumber 8.1, Mockito, springdoc 3.1, k6 2.3, Docker.
4. Estrutura: mostrar a árvore do repositório (`src/main`, `src/test`, `docs/`, `evidencias/`, `desempenho/`).
5. Banco: H2 em arquivo dentro do volume Docker `agendafacil-data`; mostrar rapidamente que os dados sobrevivem a `docker compose down` + `up`.
6. Subida: `docker compose up -d --build app` e abrir `http://localhost:8080/swagger-ui.html`.

## Consultas (45 s) - escrito no M2

Pré-condição: aplicação no ar e alguns agendamentos criados pelo POST, incluindo um cancelado, em 2027-03-10 (o trecho "Agendar e cancelar" deixa esse estado pronto).

1. Swagger, `GET /services`: mostrar nome, descrição, preço com duas casas e duração (RF01).
2. `GET /appointments`: lista com um `CONFIRMED` e um `CANCELLED` (com `cancelledAt`); `GET /appointments/{id}` de um deles (RF03).
3. `GET /appointments/availability?serviceId=1&date=2027-03-10` (RF05): apontar que o horário ocupado e os vizinhos que se sobrepõem somem, que os encostados (09:00 e 11:00) continuam, e que o horário do cancelado aparece (RN06).
4. Um erro rápido: `date=2020-01-01` → 400 `PAST_DATE` no formato `{code, message}`.

## Agendar e cancelar (45 s) - escrito no M3

Pré-condição: aplicação no ar com o banco zerado (`docker compose down -v` e `docker compose up -d app`). Este trecho pode ser gravado **antes** do trecho "Consultas", porque cria os dados que ele usa.

1. Swagger, `POST /appointments` com Ana às `2027-03-10T10:00` (Corte, 60 min): 201, status `CONFIRMED`, `endAt` calculado e cabeçalho `location` (RF02, RN07).
2. Mesmo corpo com `10:30`: 409 `TIME_CONFLICT` (RN04). Logo depois `11:00`: 201, encostar não é conflito (decisão 3).
3. Um erro de entrada rápido: corpo sem `clientContact` → 400 `VALIDATION_ERROR` com o campo na mensagem (RN01).
4. `PATCH /appointments/{id}/cancel` no agendamento das 11:00: 200, `CANCELLED` com `cancelledAt` (RF04). Repetir o PATCH: 409 `ALREADY_CANCELLED` (RN05).
5. Fechar mostrando no terminal o teste de concorrência (`docker compose run --rm test test -Dtest=ConcorrenciaTest`): 10 requisições simultâneas, 1 aceita e 9 rejeitadas, 5 rodadas seguidas. Citar em uma frase que, sem o lock, o mesmo teste aceitou até 10 (`evidencias/api/m3-concorrencia.md`).

## BDD (2 min) - escrito no M4, revisado em 2026-12-07

Pré-condição: terminal na pasta do projeto e `evidencias/bdd/cucumber-report.html` (ou `target/cucumber-report.html` depois da execução) pronto para abrir no navegador.

1. Ideia em uma frase (15 s): BDD descreve o comportamento do ponto de vista do usuário, em Dado → Quando → Então, numa linguagem que o PO consegue ler e validar; o Cucumber liga cada frase a um método Java.
2. Abrir `src/test/resources/features/agendamento.feature` (30 s): mostrar o cabeçalho "Como… / Quero… / Para…", o `Contexto` e o esquema C2 (conflito exato, começa durante e termina durante), lendo um cenário em voz alta. Citar que são 9 cenários, cobrindo RN01 a RN07 e as decisões 2 e 3, com sucesso, falha e regra de negócio (`docs/bdd.md`).
3. Mostrar `AgendamentoSteps.java` (30 s): o texto do `@Quando` bate com a frase do `.feature` e `{string}`/`{dia}` viram parâmetros; a ação vai pela API real e o "Então" confere status, código, mensagem e o banco. Apontar que `deveConfirmarOAgendamento` confere no banco o `CONFIRMED` e a ausência de `PENDING`, que ficaram fora do `.feature` por serem detalhes internos. "Amanhã" vem do `Clock` fixo, não da data do computador.
4. Rodar `docker compose run --rm test test -Dtest=RunCucumberTest` (30 s, cortar a espera da compilação) e mostrar os passos com ✔ e `Tests run: 15, Failures: 0`.
5. Abrir o relatório HTML do Cucumber (15 s) e expandir C4 "Cancelar agendamento e liberar o horário": cancelado, o horário volta à disponibilidade e outro cliente consegue agendar. Se houver tempo, C7: o relógio avança 30 minutos e a nova tentativa de cancelar não muda a data do primeiro cancelamento.

## Fault Injection (2,5 min) - escrito no M5

Pré-condição: terminal na pasta do projeto, `docs/fault-injection.md` aberto e o editor em `src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java`.

1. Ideia em uma frase: "quebrar de propósito, num ambiente controlado, e conferir se a aplicação responde direito **e** mantém os dados consistentes". Mostrar a tabela "Resumo dos cenários" de `docs/fault-injection.md`: 5 cenários, quatro condições (exceção depois de gravar, timeout antes de gravar, latência e resposta malformada), os mesmos tipos de falha da aula (`mockRejectedValue`, `mockImplementation` com atraso e `mockResolvedValue` com dado corrompido).
2. Pontos de injeção: abrir `ConfirmacaoDeAgendamento.confirmar` e `AtualizacaoDeStatus.cancelar` (chamados depois do `saveAndFlush`, dentro da transação) e `ConsultaDeConflitos`. Citar que são componentes da própria aplicação, espionados com `@MockitoSpyBean`, nunca repositórios.
3. No teste do FI1, mostrar o `doAnswer`: conta as linhas **dentro** da transação e lança `DataAccessResourceFailureException`. Explicar "dentro × depois": dentro havia 1 linha `PENDING`, depois da resposta 0, ou seja, rollback.
4. Rodar `docker compose run --rm test test -Dtest=InjecaoDeFalhasTest` e mostrar as linhas `FI1 | ...` a `FI5 | ...` e os `WARN Falha de acesso ao banco (...)`. Cortar na edição a espera de ~10 s do FI4. Fechar no `Tests run: 6, Failures: 0`.
5. FI4 em uma frase, com a palavra "resiliência": com uma consulta lenta segurando a agenda, a outra criação espera 10 s e recebe 503, sem duplicar nada, **e as consultas continuam respondendo**: a falha numa parte não derruba as outras (sistema resiliente × frágil, da aula). Limitação: a operação lenta não tem timeout.
6. FI5 em uma frase: com um registro corrompido (fim antes do início), a disponibilidade responde 500 sem inventar horários livres e a criação, que comprovadamente recebe o registro corrompido, o trata como ocupado e não grava nada; limitação: um único registro ruim derruba a disponibilidade do dia inteiro (melhoria: `CHECK (end_at > start_at)` no banco).
7. Contraprova em uma frase: sem o `@Transactional` na criação, o mesmo FI1 falha porque o `PENDING` fica órfão no banco (`evidencias/falhas/m5-fault-injection.md`).
8. Melhorias (tabela final de `docs/fault-injection.md`): `Retry-After` no 503, `Idempotency-Key`, timeout menor que a espera do lock, circuit breaker.
