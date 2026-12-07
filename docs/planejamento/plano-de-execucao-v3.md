# AgendaFácil - Plano de execução do TP (v3)

> **Documento histórico.** Este é o plano usado para guiar a execução do trabalho (revisão 3, de 2026-12-04). Ele **não** representa o estado atual do projeto: números como "plano: 7 cenários" e "fichas das 3 falhas" e o checklist desmarcado são do planejamento. O estado atual está no [README](../../README.md) e em [docs/](../). Movido da raiz do repositório na `v1.1`, sem alteração do conteúdo abaixo.


Dec 4, 2026 · @marcos · revisão 3

## Resumo e decisões iniciais

O trabalho está dividido em 8 macros. Cada macro tem dependências, tarefas, entrega e um critério objetivo de "pronto". O plano não atribui pessoas: quem executar segue a ordem dos macros.

O enunciado não informa prazo, tamanho de equipe nem duração do vídeo (ver "Perguntas ao professor").

| Decisão | Escolha | Motivo |
| --- | --- | --- |
| Backend | Java 21 + Spring Boot 4.1.x, com patch fixado no `pom.xml` e Maven Wrapper (`mvnw` / `mvnw.cmd`) | Spring Boot é uma das tecnologias sugeridas no enunciado (p.5). Fixar a versão evita "funciona na minha máquina" |
| Testes | JUnit 6 (gerenciado pelo Spring Boot 4) | É a versão que acompanha o Spring Boot 4 / Spring Framework 7 |
| BDD | Cucumber 8.x via `cucumber-bom` (cucumber-java, cucumber-spring, cucumber-junit-platform-engine), cenários em português | O Cucumber 8 roda sobre a JUnit Platform 6. O Cucumber 7 foi feito para o JUnit 5 e não deve ser usado com Boot 4 |
| Cliente HTTP dos testes | `RestTestClient` (módulo `spring-boot-resttestclient`) | É o cliente de teste novo do Boot 4. O `TestRestTemplate` está a caminho de ser descontinuado |
| Documentação da API | springdoc-openapi 3.1.x (a linha 3.x é a compatível com Spring Boot 4) | Swagger serve também para a demonstração no vídeo |
| Plano B de versões | Spring Boot 3.5.x + springdoc 2.x + Cucumber 7.x + JUnit 5 + `TestRestTemplate` | Combinação estável e conhecida |
| Gatilho do plano B | Se em 2 horas de Macro 1 o projeto não subir com Swagger **e** um cenário Cucumber de exemplo passando, trocar para o plano B e registrar no README | Não deixar a configuração consumir o macro inteiro |
| Banco | H2 em arquivo na aplicação, H2 em memória nos testes | Persiste os dados sem exigir instalação (H2 está no enunciado, p.5) |
| Criação das tabelas | Perfil padrão: `spring.jpa.hibernate.ddl-auto=update`. Perfil `carga`: `create`. Testes: `create-drop` | `update` preserva os dados entre reinícios. `create` zera o banco a cada subida do perfil de carga. Com H2 em arquivo, o padrão do Spring pode não criar tabela nenhuma, então a escolha é explícita |
| Fault Injection | Mockito (`@MockitoSpyBean`) em componentes da própria aplicação | Falha controlada e repetível. Mockito é citado no enunciado (p.4) |
| Desempenho | k6, versão registrada no README | Script curto que entrega média, p95, RPS e erros |
| Docker | Usado (atualizado no M1): aplicação, testes e k6 rodam via `docker compose`; o Maven Wrapper continua funcionando sem Docker | É recomendado pelo enunciado (p.6) e elimina a instalação de JDK e k6. Ver decisão 8 em `docs/regras-e-decisoes.md` |
| Escopo | RF01 a RF05 e RN01 a RN07 | Não é obrigatório, mas o sistema é pequeno e dá mais material de teste |

Se a equipe trocar para Node ou Python (Express + Jest + cucumber-js ou FastAPI + Pytest + Behave), a ordem dos macros continua a mesma. Porém o Macro 5 precisa ser redesenhado, porque `@MockitoSpyBean` e o controle de transação do Spring não existem nessas pilhas.

## Ordem dos macros

```text
M1 Fundação
 ├── M2 Consultas (RF01, RF03, RF05) ......... script k6 pode ser escrito aqui
 └── M3 Agendar, cancelar e concorrência (RF02, RF04)
        ├── M4 BDD ............ (escrita dos .feature pode começar logo após M1)
        ├── M5 Fault Injection  (desenho das fichas pode começar logo após M1)
        └── gerador de massa do M7
              └── M6 Congelamento (tag v1.0), depois de M4 e M5
                    ├── M7 Desempenho (medição)
                    └── M8 Documentação, vídeo e entrega
```

| Macro | Depende de | Pode adiantar sem esperar | Horas (estimativa) |
| --- | --- | --- | --- |
| M1 Fundação | nada | — | 8 a 10 |
| M2 Consultas | M1 | — | 4 a 5 |
| M3 Agendar, cancelar e concorrência | M1 | — | 7 a 9 |
| M4 BDD | M3 | escrever os `.feature` a partir do contrato | 5 a 7 |
| M5 Fault Injection | M3 | escrever as fichas e escolher os pontos de injeção | 6 a 8 |
| M6 Congelamento | M4 e M5 | — | 1 |
| M7 Desempenho | M6 (medição) | script k6 após M2; gerador de massa após M3 | 6 a 8 |
| M8 Documentação, vídeo e entrega | M6 (gravação), M7 (resultados) | README cresce desde o M1; roteiro do vídeo | 6 a 8 |
| **Total** | | | **43 a 56** |

Se mais de uma pessoa trabalhar ao mesmo tempo: M2 e M3 podem correr em paralelo depois do M1, e M4, M5 e a preparação do M7 também. Nesse caso, combinar no M1 quais arquivos cada frente altera, para evitar conflito no mesmo controller.

### Regras de trabalho

1. Toda mudança entra na branch principal por pull request, com os testes passando.
2. Defeito encontrado durante M4, M5 ou M7 é corrigido em um pull request próprio e pequeno, separado do pull request dos testes, com a descrição do defeito e a evidência de antes e depois.
3. Depois do M6 (tag `v1.0`), só entram correções de defeito. Qualquer correção depois da tag gera uma nova tag (`v1.0.1`) e obriga a repetir as medições do M7 e regravar os trechos de vídeo afetados.
4. Um macro só está pronto quando cumpre o seu critério de "pronto" e tem:
   - código na branch principal, rodando;
   - evidências em `evidencias/`;
   - conteúdo do desafio atualizado em `docs/`;
   - roteiro do trecho de vídeo correspondente escrito em `docs/roteiro-video.md`. A gravação acontece só no M8.

## Contrato da API

Este contrato é fechado no Macro 1, antes de qualquer outro macro começar. Ele vale para todos os macros e fica em `docs/contrato.md`.

### Convenções

- Datas e horários no formato ISO-8601 sem fuso e sem segundos: `2027-03-10T10:00`. Datas sozinhas: `2027-03-10`. Os campos de data e hora usam `@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")`, para que a resposta saia exatamente nesse formato.
- Fuso de referência: `America/Sao_Paulo`, fornecido por um bean `Clock`. Toda regra que depende do "agora" usa esse `Clock`.
- Preço em reais, com duas casas decimais (`BigDecimal`).
- Todo erro devolve o mesmo formato, sem stack trace:

```json
{ "code": "TIME_CONFLICT", "message": "Horário não está disponível" }
```

### Entidades

| Entidade | Campos |
| --- | --- |
| Serviço (`Service`) | `id`, `name`, `description`, `price`, `durationMinutes` |
| Agendamento (`Appointment`) | `id`, `clientName`, `clientContact`, `serviceId`, `startAt`, `endAt` (calculado: início + duração), `status`, `createdAt`, `cancelledAt` |

Status do agendamento:

| Status | Significado |
| --- | --- |
| `PENDING` | Gravado e ainda não confirmado. Existe só dentro da transação de criação e nunca fica visível depois de um commit |
| `CONFIRMED` | Agendamento ativo |
| `CANCELLED` | Cancelado. Não conta para conflito |

"Ativo" significa qualquer status diferente de `CANCELLED`.

### Rotas

| Rota | RF | Entrada | Sucesso | Erros |
| --- | --- | --- | --- | --- |
| `GET /services` | RF01 | — | 200, lista de serviços com todos os campos | 503 |
| `POST /appointments` | RF02 | corpo abaixo | 201, agendamento com status `CONFIRMED` e cabeçalho `Location` | 400 `VALIDATION_ERROR`, 400 `PAST_DATE`, 400 `OUTSIDE_BUSINESS_HOURS`, 404 `SERVICE_NOT_FOUND`, 409 `TIME_CONFLICT`, 503 |
| `GET /appointments` | RF03 | — | 200, lista de agendamentos | 503 |
| `GET /appointments/{id}` | RF03 | — | 200, agendamento | 400 `VALIDATION_ERROR` (id não numérico), 404 `APPOINTMENT_NOT_FOUND`, 503 |
| `PATCH /appointments/{id}/cancel` | RF04 | — | 200, agendamento com status `CANCELLED` e `cancelledAt` | 400 `VALIDATION_ERROR` (id não numérico), 404 `APPOINTMENT_NOT_FOUND`, 409 `ALREADY_CANCELLED`, 503 |
| `GET /appointments/availability?serviceId=&date=` | RF05 | parâmetros obrigatórios | 200, corpo abaixo | 400 `VALIDATION_ERROR`, 400 `PAST_DATE`, 404 `SERVICE_NOT_FOUND`, 503 |

Corpo de `POST /appointments`:

```json
{
  "clientName": "Ana Souza",
  "clientContact": "ana@email.com",
  "serviceId": 1,
  "startAt": "2027-03-10T10:00"
}
```

Resposta de `GET /appointments/availability?serviceId=1&date=2027-03-10`:

```json
{
  "serviceId": 1,
  "date": "2027-03-10",
  "durationMinutes": 60,
  "slots": [
    { "startAt": "2027-03-10T08:00", "endAt": "2027-03-10T09:00" },
    { "startAt": "2027-03-10T11:00", "endAt": "2027-03-10T12:00" }
  ]
}
```

Regra de cálculo dos horários livres: candidatos a cada 30 minutos, das 08:00 até o último início cujo fim seja no máximo 18:00. Um candidato aparece se não conflita (RN04) com nenhum agendamento ativo. Para a data de hoje, só aparecem candidatos depois do "agora" do `Clock`.

### Códigos de erro

| Código | HTTP | Quando |
| --- | --- | --- |
| `VALIDATION_ERROR` | 400 | Campo obrigatório ausente ou inválido (RN01), parâmetro ausente, JSON malformado, tipo errado (ex.: `id=abc`, data em formato inválido) |
| `PAST_DATE` | 400 | Data ou horário no passado (RN03) |
| `OUTSIDE_BUSINESS_HOURS` | 400 | Começa antes das 08:00 ou termina depois das 18:00 |
| `SERVICE_NOT_FOUND` | 404 | Serviço inexistente (RN02) |
| `APPOINTMENT_NOT_FOUND` | 404 | Agendamento inexistente (RN05) |
| `ROUTE_NOT_FOUND` | 404 | Rota inexistente |
| `METHOD_NOT_ALLOWED` | 405 | Método HTTP não suportado na rota |
| `TIME_CONFLICT` | 409 | Conflito com agendamento ativo (RN04) |
| `ALREADY_CANCELLED` | 409 | Cancelamento de agendamento já cancelado (RN05) |
| `SERVICE_UNAVAILABLE` | 503 | Falha de acesso ao banco: qualquer `DataAccessException` do Spring, como `QueryTimeoutException` e `DataAccessResourceFailureException` |
| `INTERNAL_ERROR` | 500 | Qualquer outra exceção inesperada |

Mapeamento das exceções do Spring no tratador global (precisam ser tratadas **antes** do tratador genérico de 500):

| Exceção do Spring | Código |
| --- | --- |
| `MethodArgumentNotValidException` (Bean Validation no corpo) | 400 `VALIDATION_ERROR` |
| `HttpMessageNotReadableException` (JSON malformado ou data inválida no corpo) | 400 `VALIDATION_ERROR` |
| `MissingServletRequestParameterException` (parâmetro ausente) | 400 `VALIDATION_ERROR` |
| `MethodArgumentTypeMismatchException` (tipo errado em parâmetro ou caminho) | 400 `VALIDATION_ERROR` |
| `NoResourceFoundException` (rota inexistente) | 404 `ROUTE_NOT_FOUND` |
| `HttpRequestMethodNotSupportedException` | 405 `METHOD_NOT_ALLOWED` |
| `DataAccessException` e subclasses | 503 `SERVICE_UNAVAILABLE` |
| Qualquer outra `Exception` | 500 `INTERNAL_ERROR` |

Critério 503 × 500: 503 significa que uma dependência (o banco) falhou e a operação pode ser repetida depois; 500 significa defeito inesperado da aplicação. Os testes de Fault Injection simulam falhas de banco e por isso esperam 503.

## Regras de negócio e decisões

| Regra | Como implementar |
| --- | --- |
| RN01 nome e contato | Validação obrigatória na entrada (`@NotBlank`) |
| RN02 serviço cadastrado | Buscar o serviço antes de agendar |
| RN03 sem data passada | Comparar com o "agora" do `Clock` injetado |
| RN04 sem conflito | Há conflito se `novoInicio < fimExistente` e `novoFim > inicioExistente`, só entre ativos. A consulta fica no componente `ConsultaDeConflitos`. A criação é protegida contra requisições simultâneas (decisão 7) |
| RN05 cancelar só ativo | Rejeitar id inexistente (404) ou já cancelado (409) |
| RN06 liberar horário | Cancelados ficam fora da checagem de conflito e voltam a aparecer na disponibilidade |
| RN07 confirmar após validar | Na mesma transação: validar → gravar como `PENDING` com `saveAndFlush` → componente `ConfirmacaoDeAgendamento` muda para `CONFIRMED` com `saveAndFlush` → commit |

Decisões da equipe (documentadas em `docs/regras-e-decisoes.md`):

1. Agenda única: um atendimento por vez, para qualquer serviço.
2. Horário de funcionamento: das 08:00 às 18:00, todos os dias.
3. Encostar um horário no outro não é conflito (10:00–11:00 e 11:00–12:00 convivem).
4. RN02 responde 404, porque o serviço referenciado não existe.
5. A criação força a escrita no banco (`saveAndFlush`) antes da confirmação, para que o rollback seja verificável (ver Macro 5).
6. Cancelar um agendamento cujo horário já passou é permitido. RN05 só proíbe cancelar o que não existe ou já foi cancelado, e permitir mantém a regra simples.
7. Proteção contra concorrência: sem ela, duas requisições simultâneas podem consultar conflitos ao mesmo tempo, não ver nada e gravar as duas, violando RN04. A criação passa por um componente `ReservaDeHorario` **sem** `@Transactional`, que adquire um `ReentrantLock` único (agenda única), chama o serviço transacional de criação (que é **outro bean**, para que a transação seja aplicada) e só libera o lock depois que o serviço retornar, ou seja, depois do commit. Vale para uma única instância da aplicação, que é o cenário do trabalho.

---

## Macro 1 — Fundação

**Depende de:** nada.

Tarefas:

- [ ] Criar o repositório e o projeto com as versões da tabela de decisões, mais o Maven Wrapper.
- [ ] Criar um README mínimo (pré-requisitos, como rodar a aplicação e os testes). Ele cresce em todos os macros e é finalizado no M8.
- [ ] Validar a pilha dentro do limite do gatilho: aplicação sobe, Swagger abre e um cenário Cucumber de exemplo roda com `./mvnw test`. Se não, aplicar o plano B e registrar.
- [ ] Validar a instalação do k6 rodando um script mínimo contra `GET /services`, e registrar a versão no README.
- [ ] Publicar `docs/contrato.md` (seção "Contrato da API") e `docs/regras-e-decisoes.md`.
- [ ] Criar as entidades, os repositórios e o banco H2 em arquivo (`./data/agendafacil`), com a estratégia de criação de tabelas de cada perfil.
- [ ] Carregar os serviços iniciais só se a tabela estiver vazia, para não duplicar a cada reinício.
- [ ] Criar o bean `Clock` (produção: relógio do sistema em `America/Sao_Paulo`; testes: relógio fixo em `2027-03-01T09:00`).
- [ ] Criar o tratador global de erros (`@RestControllerAdvice`), as exceções do sistema e o formato `{code, message}`, com o mapeamento completo das exceções do Spring.
- [ ] Implementar a função de conflito de horário com teste unitário, incluindo a borda "encostar não é conflito".
- [ ] Configurar o perfil de teste com H2 em memória **sem URL fixa** (o Spring gera um nome único por contexto) e uma rotina comum de limpeza (apaga agendamentos e depois serviços) para usar antes de cada teste de integração.
- [ ] Definir o cliente HTTP dos testes (`RestTestClient`, ou `TestRestTemplate` no plano B) e criar a classe base dos testes de integração com a aplicação em porta aleatória.
- [ ] Testar um clone limpo: clonar em outra pasta e rodar os testes e a aplicação seguindo só o README.

**Entrega:** projeto rodando, contrato publicado, dados persistindo, tratador de erros pronto, teste da função de conflito passando, README mínimo.

**Pronto quando:**
- dá para escrever os steps do BDD e o script k6 só lendo `docs/contrato.md`;
- um serviço consultado, a aplicação reiniciada e a consulta repetida mostram os mesmos dados (persistência comprovada);
- o clone limpo funciona.

## Macro 2 — Consultas

**Depende de:** M1.

- [ ] RF01: `GET /services`.
- [ ] RF03: `GET /appointments` e `GET /appointments/{id}`.
- [ ] RF05: `GET /appointments/availability`, com a regra de cálculo do contrato, usando o componente `ConsultaDeConflitos`.
- [ ] Testes de integração das três rotas, incluindo 400, 404 e a exclusão de cancelados (cancelados inseridos direto pelo repositório).
- [ ] Testes de integração do mapeamento das exceções do Spring: parâmetro ausente, data inválida, `id=abc`, rota inexistente e método não suportado.
- [ ] Anotações do Swagger com exemplos.
- [ ] Prints da API funcionando em `evidencias/api/`.
- [ ] README atualizado.

**Pronto quando:** as rotas GET respondem exatamente como o contrato descreve, inclusive nos erros, e nenhum erro de entrada devolve 500.

## Macro 3 — Agendar, cancelar e concorrência

**Depende de:** M1.

- [ ] RF02: `POST /appointments`, com RN01 a RN04 e RN07 no fluxo descrito na tabela de regras.
- [ ] Componente `ConsultaDeConflitos` (busca de agendamentos ativos que se sobrepõem a um período). Ele é o ponto de injeção do FI3.
- [ ] Componente `ConfirmacaoDeAgendamento`, chamado depois do `saveAndFlush` do `PENDING`. Ele é o ponto de injeção do FI1.
- [ ] Componente `ReservaDeHorario` (decisão 7), que o controller chama para criar agendamentos.
- [ ] RF04: `PATCH /appointments/{id}/cancel`, com RN05, RN06 e a decisão 6.
- [ ] Componente `AtualizacaoDeStatus`, que muda o status para `CANCELLED` e faz `saveAndFlush`. Ele é o ponto de injeção do FI2.
- [ ] Os serviços de criação e cancelamento marcados com `@Transactional`, para que qualquer exceção desfaça tudo.
- [ ] Testes de integração dos sucessos e de cada código de erro.
- [ ] Teste de concorrência: 10 threads tentam o mesmo horário ao mesmo tempo (liberadas juntas por um `CountDownLatch`). Esperado: exatamente 1 resposta 201, 9 respostas 409 e 1 agendamento ativo no banco.
- [ ] Prints da API funcionando em `evidencias/api/`.
- [ ] README atualizado.

**Pronto quando:** POST e PATCH respondem como o contrato descreve, o teste de concorrência passa de forma repetida (rodar 5 vezes seguidas) e os três componentes de injeção existem.

## Macro 4 — BDD

**Depende de:** M3. Os `.feature` podem ser escritos logo após o M1.

O mínimo do enunciado são 3 cenários (sucesso, falha e regra de negócio, p.2). O plano entrega 7, para cobrir todas as regras documentadas.

| Cenário | Tipo | Regra |
| --- | --- | --- |
| C1 Agendamento com sucesso | sucesso | RN07 |
| C2 Rejeitar horário conflitante (esquema com exata, parcial antes e parcial depois) | falha e regra | RN04 |
| C3 Aceitar horário encostado no fim de outro | sucesso e regra | decisão 3 |
| C4 Cancelar libera o horário | sucesso e regra | RN06 |
| C5 Rejeitar data passada | falha e regra | RN03 |
| C6 Rejeitar agendamento sem contato | falha | RN01 |
| C7 Rejeitar cancelamento repetido | falha e regra | RN05 |

Modelo de `agendamento.feature`:

```gherkin
# language: pt
Funcionalidade: Agendamento de serviços

  Contexto:
    Dado que existe o serviço "Corte de cabelo" com duração de 60 minutos

  Esquema do Cenário: Rejeitar horário que conflita com agendamento ativo
    Dado que existe um agendamento ativo amanhã às "10:00"
    Quando outro cliente solicita um agendamento amanhã às "<horario>"
    Então o sistema deve rejeitar a solicitação com status 409
    E deve informar que o horário não está disponível
    E deve continuar existindo apenas 1 agendamento ativo amanhã

    Exemplos:
      | horario |
      | 10:00   |
      | 10:30   |
      | 09:30   |

  Cenário: Aceitar horário encostado no fim de outro agendamento
    Dado que existe um agendamento ativo amanhã às "10:00"
    Quando outro cliente solicita um agendamento amanhã às "11:00"
    Então o sistema deve confirmar o agendamento com status 201
    E devem existir 2 agendamentos ativos amanhã
```

Regras de implementação:

- [ ] Os steps usam a classe base de integração do M1 (aplicação em porta aleatória e cliente HTTP definido) e conferem status, código de erro, mensagem e estado no banco.
- [ ] A rotina comum de limpeza roda antes de cada cenário (hook `@Before` do Cucumber).
- [ ] "Hoje" e "amanhã" são calculados a partir do mesmo bean `Clock` fixo da aplicação, nunca de `LocalDate.now()`.

Entregáveis:

- [ ] Descrição dos cenários em `docs/bdd.md`.
- [ ] Código em `src/test` (`.feature` e steps).
- [ ] Relatório HTML do Cucumber e print do terminal em `evidencias/bdd/`.

**Pronto quando:** os 7 cenários passam a partir de um clone limpo com os testes do Maven Wrapper, e toda regra documentada tem pelo menos um cenário.

## Macro 5 — Fault Injection

**Depende de:** M3. As fichas podem ser escritas logo após o M1.

O mínimo do enunciado são 2 cenários (p.3). O plano entrega 3, com falhas diferentes, sempre conferindo o banco depois.

| Falha | Ponto de injeção | Como injetar | Comportamento esperado | Verificação de consistência |
| --- | --- | --- | --- | --- |
| FI1 exceção depois de gravar, antes de confirmar (RF02) | `ConfirmacaoDeAgendamento.confirmar()` | Spy com `doAnswer`: conta os registros pelo repositório (prova que o `PENDING` já foi gravado na transação) e lança `DataAccessResourceFailureException` | 503 `SERVICE_UNAVAILABLE` e rollback | Contagem dentro do spy = antes + 1; contagem depois da resposta = antes; o horário continua aparecendo na disponibilidade |
| FI2 falha depois de atualizar o status (RF04) | `AtualizacaoDeStatus.cancelar()` | Spy com `doAnswer`: executa o método real (muda para `CANCELLED` e faz `saveAndFlush`), confere pelo repositório que o status gravado na transação é `CANCELLED` e só então lança `DataAccessResourceFailureException` | 503 e rollback | Status dentro do spy = `CANCELLED`; depois da resposta, o agendamento continua `CONFIRMED` e o horário continua ocupado |
| FI3 timeout na consulta de conflitos (RF05 e RF02) | `ConsultaDeConflitos` | Spy lança `QueryTimeoutException` (do pacote `org.springframework.dao`) | 503, sem confirmar nada e sem informar horário livre | Contagem inalterada e nenhum `slots` devolvido |

Cuidados que fazem a diferença:

- Com JPA, gravar não é o mesmo que escrever no banco: o INSERT ou UPDATE pode ficar na memória até o commit. Por isso FI1 e FI2 só valem com `saveAndFlush` antes do ponto de falha. A conferência feita **dentro do spy** prova que a escrita aconteceu na transação; a conferência **depois da resposta** prova que ela foi desfeita.
- A verificação depois da resposta é feita por consulta nova ao banco, fora da transação da requisição.
- Os testes não usam `@Transactional`, porque a transação do teste esconderia o rollback real. A rotina comum de limpeza roda antes de cada teste.
- Os três testes ficam numa única classe, com os três spies declarados juntos. Cada classe com spies diferentes cria um contexto Spring novo e deixa a suíte mais lenta.
- Os pontos de injeção são componentes da própria aplicação, não repositórios Spring Data. Espionar repositórios gerados pelo Spring Data é frágil.
- Depois de remover a falha, repetir a requisição e mostrar que o sistema se recupera.
- FI3 prova "falhar de forma segura" (nunca dizer que um horário está livre quando a consulta falhou). Como a falha acontece antes de qualquer escrita, ele não prova rollback; isso é papel do FI1 e do FI2.
- Limitação a registrar em cada ficha: a exceção lançada pelo Mockito simula o **sintoma** de uma falha de banco, não a falha em si (não há queda real de conexão nem comportamento do pool). O enunciado autoriza essa técnica (p.4).

Ficha de cada falha em `docs/fault-injection.md` (os 6 itens que o enunciado pede na p.4):

1. Funcionalidade e ponto de processamento.
2. Falha introduzida.
3. Comportamento esperado.
4. Teste automatizado (link para o código).
5. Resposta obtida e estado dos dados.
6. Análise e melhorias (ex.: retry com idempotência, timeout configurado, circuit breaker, logs com id da requisição).

Se um teste revelar um defeito: guardar a evidência de antes, corrigir em pull request próprio e guardar a evidência de depois.

Entregáveis: testes em `src/test`, evidências em `evidencias/falhas/`, fichas em `docs/fault-injection.md`.

**Pronto quando:** cada teste de FI1 e FI2 mostra a escrita dentro da transação e a ausência dela depois da resposta, e as três fichas estão completas.

## Macro 6 — Congelamento

**Depende de:** M4 e M5.

- [ ] Todos os testes passando na branch principal (unitários, integração, concorrência, BDD e FI).
- [ ] Clone limpo testado de novo.
- [ ] Criar a tag `v1.0` e anotar o hash do commit em `docs/desempenho.md`.

**Pronto quando:** a tag existe e é ela que será medida e gravada.

## Macro 7 — Desempenho

**Depende de:** M6 para medir. O script pode ser escrito logo após o M2; o gerador de massa, logo após o M3 (ele usa a criação e o cancelamento).

Endpoint: `GET /appointments/availability`, nos dois experimentos. Ele calcula conflitos e não grava dados, então os dois experimentos partem das mesmas condições.

### Massa de dados

Com agenda única e horário das 08:00 às 18:00, cabem no máximo 10 agendamentos de 60 minutos por dia. A massa respeita isso:

- 8 agendamentos `CONFIRMED` por dia, em 63 dias seguidos a partir de 2027-03-01 (504 registros), deixando 2 horários livres por dia.
- 1 agendamento por dia criado num dos horários livres e depois cancelado (63 registros `CANCELLED`), para exercitar o filtro de ativos.
- Total: 567 registros.
- Criada por um gerador sempre igual, no perfil `carga` (`CommandLineRunner`), que passa pelos serviços de criação e cancelamento e por isso nunca cria conflito.
- Ao terminar, o gerador escreve no log a linha `MASSA PRONTA: 567 registros`.
- A data consultada (`2027-03-10`) está dentro da massa.

Atenção às datas: a massa começa em 2027-03-01 e o RN03 impede criar agendamentos no passado. Se as medições forem feitas depois dessa data, avançar o início da massa e a data consultada.

### Zerar o banco

O perfil `carga` usa `ddl-auto=create`: a cada subida com esse perfil, as tabelas são recriadas e a massa é gerada de novo. Não há script de reset, e o procedimento funciona igual em Windows, Linux e macOS.

```bash
# Linux / macOS
./mvnw spring-boot:run -Dspring-boot.run.profiles=carga
# Windows
mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=carga
```

### Script `desempenho/carga.js`

```javascript
import http from 'k6/http';
import { check, sleep } from 'k6';
import { textSummary } from 'https://jslib.k6.io/k6-summary/0.0.2/index.js';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const SERVICE_ID = __ENV.SERVICE_ID || '1';
const DATA = __ENV.DATA || '2027-03-10';
const VUS = Number(__ENV.VUS || 10);
const DURACAO = __ENV.DURACAO || '1m';
const NOME = __ENV.NOME || `exp-${VUS}vus`;
const MASSA_MINIMA = Number(__ENV.MASSA_MINIMA || 567);

export const options = {
  vus: VUS,
  duration: DURACAO,
  summaryTrendStats: ['avg', 'min', 'med', 'p(95)', 'max'],
};

export function setup() {
  const servicos = http.get(`${BASE}/services`);
  if (servicos.status !== 200) {
    throw new Error(`API indisponível (status ${servicos.status}). Teste abortado.`);
  }
  const agendamentos = http.get(`${BASE}/appointments`);
  const total = agendamentos.status === 200 ? agendamentos.json().length : 0;
  if (total < MASSA_MINIMA) {
    throw new Error(`Massa incompleta: ${total} de ${MASSA_MINIMA}. Aguarde "MASSA PRONTA" no log.`);
  }
}

export default function () {
  const res = http.get(`${BASE}/appointments/availability?serviceId=${SERVICE_ID}&date=${DATA}`);
  check(res, {
    'status 200': (r) => r.status === 200,
    'tem lista de horários': (r) => r.status === 200 && Array.isArray(r.json('slots')),
  });
  sleep(0.1);
}

export function handleSummary(data) {
  const m = data.metrics;
  const resumo = {
    experimento: NOME,
    vus: VUS,
    duracao: DURACAO,
    data_consultada: DATA,
    tempo_medio_ms: m.http_req_duration.values.avg,
    p95_ms: m.http_req_duration.values['p(95)'],
    rps: m.http_reqs.values.rate,
    taxa_erros_pct: m.http_req_failed.values.rate * 100,
    total_requisicoes: m.http_reqs.values.count,
  };
  return {
    stdout: textSummary(data, { indent: ' ', enableColors: true }),
    [`resultados/${NOME}.json`]: JSON.stringify(data, null, 2),
    [`resultados/${NOME}-resumo.json`]: JSON.stringify(resumo, null, 2),
  };
}
```

Observações sobre o script:

- Rodar o k6 de dentro da pasta `desempenho/`. A subpasta `resultados/` fica versionada (com um arquivo `.gitkeep`) para existir no clone.
- `handleSummary()` substitui o `--summary-export`, que tem formato limitado e confuso. O resumo já traz as quatro métricas exigidas.
- A taxa de erros vem do campo `rate` de `http_req_failed`. Não usar `passes` e `fails` desse campo: neles, "passes" conta as requisições que falharam.
- O `import` do `textSummary` baixa um arquivo da internet na primeira execução. Sem internet, remover a linha `stdout` e o `import` (o README explica isso).
- Se o `setup()` não conseguir falar com a API, ou se a massa estiver incompleta, o teste aborta em vez de medir um estado errado.

### Procedimento de cada rodada

1. Subir a tag `v1.0` com o perfil `carga` (isso zera o banco) e esperar a linha `MASSA PRONTA` no log.
2. Aquecimento descartado: `k6 run -e VUS=10 -e DURACAO=30s -e NOME=aquecimento carga.js` (importante em Java, por causa do JIT).
3. Rodar o experimento.
4. Parar a aplicação e repetir os passos 1 a 3 para o próximo experimento.

```bash
cd desempenho
k6 run -e VUS=10 -e NOME=A-rodada1 carga.js
k6 run -e VUS=30 -e NOME=B-rodada1 carga.js
```

Fazer 3 rodadas de cada experimento, alternando A e B, e reportar a mediana de cada métrica. Guardar os arquivos de todas as rodadas.

Condições iguais: mesma máquina, mesma massa, banco zerado e aplicação reiniciada a cada rodada, aquecimento descartado e nada pesado aberto. Anotar CPU, memória, sistema operacional, versões e o hash da tag.

Limitações a registrar:

- O k6 e a aplicação rodam na mesma máquina e disputam CPU, o que pode inflar os tempos no experimento B.
- As duas requisições do `setup()` entram em `http_reqs` e a taxa é calculada sobre o tempo total do teste. A distorção é desprezível.
- O modelo é fechado (usuários fixos com pausa de 0,1 s): as conclusões valem para esse perfil de carga e para essa máquina.

| Métrica | Campo no k6 | A (10) | B (30) | Variação |
| --- | --- | --- | --- | --- |
| Tempo médio (ms) | `http_req_duration` avg | a medir | a medir | a calcular |
| p95 (ms) | `http_req_duration` p(95) | a medir | a medir | a calcular |
| Requisições por segundo | `http_reqs` rate | a medir | a medir | a calcular |
| Taxa de erros (%) | `http_req_failed` rate × 100 | a medir | a medir | a calcular |

A análise (em `docs/desempenho.md`) precisa responder:

- O RPS cresceu perto de 3 vezes? Se cresceu bem menos e o p95 subiu, há sinal de saturação.
- Média e p95 se afastaram? Isso indica filas ou pausas.
- Houve erros? De qual tipo?
- Qual o gargalo provável (CPU, conexões do pool, consulta sem índice, disputa com o próprio k6)? Apoiar em evidência.
- Que melhorias propor: índice por data e status, filtro no banco, cache com invalidação, ajuste do pool, PostgreSQL.

Entregáveis: script em `desempenho/`, gerador em `src/main` (perfil `carga`), resultados em `desempenho/resultados/`, prints em `evidencias/desempenho/`, análise em `docs/desempenho.md`.

**Pronto quando:** as 3 rodadas de cada experimento foram executadas a partir de um clone limpo da tag `v1.0`, seguindo só o README, e os arquivos de todas as rodadas estão guardados.

## Macro 8 — Documentação, vídeo e entrega

**Depende de:** M6 para gravar e M7 para os resultados. O README cresce desde o M1, e o roteiro do vídeo pode ser escrito antes.

### Documentação

Regra: o README é o índice e o resumo; o conteúdo completo de cada desafio fica em `docs/`. Nada é escrito duas vezes.

```text
agendafacil/
  README.md                 índice, resumo e instruções
  mvnw, mvnw.cmd, pom.xml
  src/main/                 aplicação (inclui o gerador de massa do perfil carga)
  src/test/                 testes unitários, integração, concorrência, BDD e fault injection
  desempenho/               carga.js, resultados/ (.gitkeep)
  evidencias/               api/  bdd/  falhas/  desempenho/
  docs/
    contrato.md             rotas, campos, erros
    regras-e-decisoes.md    RN01 a RN07 e decisões da equipe
    bdd.md                  descrição dos cenários
    fault-injection.md      fichas das 3 falhas
    desempenho.md           método, resultados, comparação, limitações e melhorias
    roteiro-video.md        roteiro dos trechos
```

O README deve ter: funcionalidades escolhidas, tecnologias e versões (indicando se o plano B foi usado), pré-requisitos (JDK 21 e k6), instalação, como rodar a aplicação (`mvnw` e `mvnw.cmd`), como rodar cada tipo de teste, como repetir os experimentos de desempenho (incluindo a observação sobre internet no `textSummary`), links para `docs/` e `evidencias/`, link do vídeo e integrantes.

### Vídeo

O enunciado não informa a duração. A proposta abaixo soma cerca de 10 minutos e cobre os 5 pontos obrigatórios (p.6).

| Trecho | Tempo | O que mostrar | Ponto do enunciado |
| --- | --- | --- | --- |
| Apresentação | 1 min | Contexto, funcionalidades escolhidas, tecnologias, estrutura e banco | 1 |
| Consultas | 45 s | Serviços, agendamentos e disponibilidade no Swagger | 1 |
| Agendar e cancelar | 45 s | Sucesso, conflito e cancelamento no Swagger | 1 |
| BDD | 2 min | Arquivo `.feature`, execução, relatório | 2 |
| Fault Injection | 2,5 min | Pontos de injeção, testes rodando, banco consistente, discussão | 3 |
| Desempenho | 2,5 min | k6 rodando (cortar a espera), métricas de A e B, comparação | 4 |
| Conclusão | 1 min | Aprendizados, limitações e melhorias tirados de `docs/` | 5 |

Regras de gravação:

- Gravar só depois do Macro 6, a partir da tag `v1.0`.
- Gravar a tela com a aplicação e os testes reais, porque o vídeo não pode ser só slides.
- Padrão comum: 1920×1080, fonte grande no terminal e no editor, mesmo tema e mesmo microfone ou ajuste de volume.

### Entrega

- [ ] Clone limpo final: aplicação, testes e um experimento de desempenho rodando só pelo README.
- [ ] Vídeo publicado e link no README.
- [ ] Acesso do professor ao repositório e ao vídeo testado (em janela anônima ou com outra conta).
- [ ] Envio pela forma combinada com o professor.

**Pronto quando:** o checklist final está todo marcado.

---

## Riscos conhecidos

| Risco | Como está tratado |
| --- | --- |
| Configuração do Spring Boot 4 consumir o Macro 1 | Gatilho objetivo de 2 horas para o plano B |
| Datas fixas em 2027 (massa e `Clock` dos testes) | Funcionam até março de 2027; se a entrega passar disso, avançar as datas da massa |
| Suíte lenta por muitos contextos Spring | Spies de FI agrupados numa única classe |
| Prazo desconhecido | Pergunta ao professor; o plano soma 43 a 56 horas |
| Proteção de concorrência vale só para uma instância | Registrado na decisão 7; é o cenário do trabalho |

## Perguntas ao professor

O enunciado não responde:

1. Qual é a data de entrega?
2. Existe limite de integrantes por equipe? Equipe de 7 é permitida?
3. O vídeo tem duração mínima ou máxima?
4. Como entregar: onde enviar o link do repositório e onde hospedar o vídeo?
5. O repositório pode ser privado? Se sim, quem deve ser convidado?
6. Existe avaliação individual ou exigência de participação de todos no vídeo?

Já respondido pelo enunciado, não precisa perguntar: tecnologia livre, H2 aceito, Mockito aceito, Swagger aceito, interface gráfica dispensada, Docker opcional.

## Checklist final

O enunciado não traz a pontuação por item, então a estratégia é não deixar nenhum entregável de fora.

Base

- [ ] Versões fixadas (Boot 4.1 + Cucumber 8 + JUnit 6, ou plano B registrado) e Maven Wrapper no repositório
- [ ] `docs/contrato.md` com campos, data e fuso, status, disponibilidade, erros e mapeamento das exceções do Spring
- [ ] `docs/regras-e-decisoes.md` com RN01 a RN07 e as 7 decisões da equipe
- [ ] API REST funcionando e persistindo dados entre reinícios
- [ ] Tratador de erros único, sem stack trace e sem 500 para erro de entrada
- [ ] Proteção contra concorrência com teste passando de forma repetida

BDD

- [ ] Pelo menos 3 cenários, com sucesso, falha e regra de negócio (plano: 7)
- [ ] Estrutura Dado, Quando, Então
- [ ] Toda regra documentada coberta por um cenário, inclusive "encostar não é conflito"
- [ ] Datas a partir do mesmo `Clock` da aplicação; banco limpo antes de cada cenário
- [ ] Descrição, código e evidências de execução

Fault Injection

- [ ] Pelo menos 2 cenários automatizados e executados (plano: 3)
- [ ] Pontos de injeção em componentes próprios (nenhum repositório espionado)
- [ ] FI1 e FI2 provam a escrita dentro da transação e o rollback depois
- [ ] Exceções injetadas resultam no status esperado (503)
- [ ] Ficha de 6 itens por cenário, com a limitação da simulação registrada
- [ ] Evidências, análise e melhorias

Desempenho

- [ ] Mesmo endpoint, 10 e 30 usuários, 1 minuto cada
- [ ] Medição feita na tag `v1.0`, com hash anotado
- [ ] Massa coerente com as regras, banco zerado pelo perfil `carga` a cada rodada
- [ ] `setup()` confere a massa completa antes de medir
- [ ] Aquecimento descartado
- [ ] Média, p95, RPS e taxa de erros (taxa lida do campo `rate`)
- [ ] Scripts, evidências, resultados, comparação, limitações e melhorias

Entrega

- [ ] README como índice, conteúdo em `docs/`, sem duplicação
- [ ] Instruções de instalação, configuração e execução (Windows e Linux/macOS)
- [ ] Clone limpo reproduz aplicação, testes e desempenho
- [ ] Vídeo gravado depois do congelamento, com apresentação, BDD, falhas, desempenho e conclusão
- [ ] Vídeo com evidências reais, não só slides
- [ ] Professor consegue abrir o repositório e o vídeo
- [ ] Perguntas enviadas ao professor
