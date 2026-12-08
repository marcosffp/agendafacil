# Contrato da API - AgendaFácil

Fechado no Macro 1. Vale para todos os macros: os steps do BDD, os testes de Fault Injection e o script k6 são escritos só a partir deste arquivo.

Swagger (com a aplicação rodando): http://localhost:8080/swagger-ui.html · OpenAPI JSON: http://localhost:8080/v3/api-docs

## Convenções

- Datas e horários no formato ISO-8601 sem fuso e sem segundos: `2027-03-10T10:00`. Datas sozinhas: `2027-03-10`. Os campos de data e hora usam `@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")`, para que a resposta saia exatamente nesse formato.
- Fuso de referência: `America/Sao_Paulo`, fornecido por um bean `Clock`. Toda regra que depende do "agora" usa esse `Clock`.
- Preço em reais, com duas casas decimais (`BigDecimal`).
- Todo erro devolve o mesmo formato, sem stack trace:

```json
{ "code": "TIME_CONFLICT", "message": "Horário não está disponível" }
```

## Entidades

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

## Rotas

| Rota | RF | Entrada | Sucesso | Erros |
| --- | --- | --- | --- | --- |
| `GET /services` | RF01 | — | 200, lista de serviços com todos os campos | 503 |
| `POST /appointments` | RF02 | corpo abaixo | 201, agendamento com status `CONFIRMED` e cabeçalho `Location` | 400 `VALIDATION_ERROR`, 400 `PAST_DATE`, 400 `OUTSIDE_BUSINESS_HOURS`, 404 `SERVICE_NOT_FOUND`, 409 `TIME_CONFLICT`, 415 `UNSUPPORTED_MEDIA_TYPE`, 503 |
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

Validação dos campos (a primeira regra violada é a que responde; ordem completa em `docs/regras-e-decisoes.md`):

| Campo | Regra | Erro |
| --- | --- | --- |
| `clientName` | obrigatório, não pode ser vazio, só espaços nem só caracteres invisíveis (precisa de ao menos uma letra ou um número), no máximo 120 caracteres; espaços nas pontas são removidos antes de gravar (RN01) | 400 `VALIDATION_ERROR` |
| `clientContact` | mesmas regras de `clientName` (telefone ou e-mail; o formato não é validado) (RN01) | 400 `VALIDATION_ERROR` |
| `serviceId` | obrigatório, número inteiro (decimal como `1.7` é recusado); precisa existir (RN02) | 400 `VALIDATION_ERROR` se ausente; 404 `SERVICE_NOT_FOUND` se não existir |
| `startAt` | obrigatório, formato `yyyy-MM-dd'T'HH:mm` (com segundos é recusado); precisa ser uma data e hora que existem (`2027-02-29`, `2027-04-31` e `24:00` são recusados, nunca ajustados para outro dia), com ano de 4 dígitos; não pode ser antes do "agora" (RN03; o próprio "agora" é aceito); início às 08:00 ou depois e fim às 18:00 ou antes; sem sobreposição com agendamento ativo de qualquer serviço (RN04) | 400 `VALIDATION_ERROR`, 400 `PAST_DATE`, 400 `OUTSIDE_BUSINESS_HOURS`, 409 `TIME_CONFLICT` |

Resposta 201 de `POST /appointments` (o mesmo formato de `GET /appointments/{id}`; o cabeçalho `Location` traz a URL absoluta do agendamento; `createdAt` vem do `Clock`):

```json
{
  "id": 1,
  "clientName": "Ana Souza",
  "clientContact": "ana@email.com",
  "serviceId": 1,
  "startAt": "2027-03-10T10:00",
  "endAt": "2027-03-10T11:00",
  "status": "CONFIRMED",
  "createdAt": "2027-03-01T09:00",
  "cancelledAt": null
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

Regra de cálculo dos horários livres: candidatos a cada 30 minutos, das 08:00 até o último início cujo fim seja no máximo 18:00. Um candidato aparece se não conflita (RN04) com nenhum agendamento ativo. Para a data de hoje, só aparecem candidatos que começam a partir do "agora" do `Clock` (inclusive).

Detalhes fechados no M2:

- "Depois do agora" inclui o próprio instante: com o relógio em 09:00, o candidato das 09:00 aparece. É o mesmo critério do RN03 (só é passado o que começa **antes** do agora), para que todo horário mostrado como livre possa ser agendado.
- Agenda única (decisão 1): agendamentos de **qualquer** serviço ocupam o horário. Os cancelados não ocupam (RN06).
- Dia sem vaga devolve 200 com `"slots": []`, não erro.
- Ordem das verificações: parâmetros (400 `VALIDATION_ERROR`) → serviço existe (404 `SERVICE_NOT_FOUND`) → data não é passada (400 `PAST_DATE`) → consulta dos ativos do dia. Serviço inexistente com data passada devolve 404.
- `GET /appointments` devolve todos os agendamentos, **inclusive os cancelados**, ordenados por `startAt` e depois `id`. Campos de data e hora sempre sem segundos; `cancelledAt` é `null` enquanto o status não for `CANCELLED`.
- `GET /services` devolve os serviços ordenados por `id`; lista vazia é 200 com `[]`.

## Códigos de erro

| Código | HTTP | Quando |
| --- | --- | --- |
| `VALIDATION_ERROR` | 400 | Campo obrigatório ausente ou inválido (RN01), parâmetro ausente, JSON malformado, tipo errado (ex.: `id=abc`, data em formato inválido) |
| `PAST_DATE` | 400 | Data ou horário no passado (RN03) |
| `OUTSIDE_BUSINESS_HOURS` | 400 | Começa antes das 08:00 ou termina depois das 18:00 |
| `SERVICE_NOT_FOUND` | 404 | Serviço inexistente (RN02) |
| `APPOINTMENT_NOT_FOUND` | 404 | Agendamento inexistente (RN05) |
| `ROUTE_NOT_FOUND` | 404 | Rota inexistente |
| `METHOD_NOT_ALLOWED` | 405 | Método HTTP não suportado na rota |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | Corpo enviado com `Content-Type` diferente de `application/json` |
| `TIME_CONFLICT` | 409 | Conflito com agendamento ativo (RN04) |
| `ALREADY_CANCELLED` | 409 | Cancelamento de agendamento já cancelado (RN05) |
| `SERVICE_UNAVAILABLE` | 503 | Falha de acesso ao banco: qualquer `DataAccessException` do Spring, como `QueryTimeoutException` e `DataAccessResourceFailureException`, ou banco fora do ar ao abrir a transação (`CannotCreateTransactionException`) |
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
| `HttpMediaTypeNotSupportedException` | 415 `UNSUPPORTED_MEDIA_TYPE` |
| `HandlerMethodValidationException` e `ConstraintViolationException` (validação de parâmetros) | 400 `VALIDATION_ERROR` |
| Exceções do sistema (`ApiException` e subclasses) | o código da própria exceção |
| `DataAccessException` e subclasses | 503 `SERVICE_UNAVAILABLE` |
| `CannotCreateTransactionException` (conexão não obtida ao abrir a transação; não é uma `DataAccessException`) | 503 `SERVICE_UNAVAILABLE` |
| Qualquer outra `Exception` | 500 `INTERNAL_ERROR` |

Critério 503 × 500: 503 significa que uma dependência (o banco) falhou e a operação pode ser repetida depois; 500 significa defeito inesperado da aplicação. Os cenários FI1 a FI4 simulam falhas de banco e por isso esperam 503; o FI5 (dado corrompido) e a variante do FI1 (defeito inesperado) esperam 500.

## Implementação

| Item | Onde |
| --- | --- |
| Códigos e HTTP | `src/main/java/com/agendafacil/error/ErrorCode.java` |
| Formato `{code, message}` | `error/ErrorResponse.java` |
| Exceções do sistema | `error/ApiException.java` e subclasses (`TimeConflictException`, `PastDateException`, ...) |
| Tratador global | `error/GlobalExceptionHandler.java` |
| Testes do tratador | `src/test/java/com/agendafacil/error/GlobalExceptionHandlerTest.java` |
| Regra de conflito (RN04) | `agenda/Periodo.java` (`sobrepoe`) e `AppointmentRepository.findAtivosQueSobrepoem` |
| Consulta de conflitos (ponto de injeção do FI3, FI4 e FI5) | `agenda/ConsultaDeConflitos.java` |
| Cálculo dos horários livres | `agenda/GradeDeHorarios.java` |
| Consultas RF03 e RF05 (somente leitura) | `agenda/ConsultaDeAgendamentos.java` |
| Rotas | `web/ServiceController.java` (RF01), `web/AppointmentController.java` (RF02 a RF05) |
| Corpo de `POST /appointments` | `web/CreateAppointmentRequest.java` |
| Criação RF02 (transacional) | `agenda/CriacaoDeAgendamento.java` |
| Proteção contra concorrência (decisão 7) | `agenda/ReservaDeHorario.java` |
| Confirmação `PENDING` → `CONFIRMED` (ponto de injeção do FI1) | `agenda/ConfirmacaoDeAgendamento.java` |
| Cancelamento RF04 (transacional) | `agenda/CancelamentoDeAgendamento.java` |
| Mudança para `CANCELLED` (ponto de injeção do FI2) | `agenda/AtualizacaoDeStatus.java` |
| Formato das respostas | `web/ServiceResponse.java`, `web/AppointmentResponse.java`, `web/AvailabilityResponse.java` |
| Horário de funcionamento | `agenda/HorarioDeFuncionamento.java` |
| `Clock` | `config/ClockConfig.java` (propriedade `agendafacil.clock.fixed`) |

## Mudanças em relação ao plano v3

- Acrescentado `415 UNSUPPORTED_MEDIA_TYPE`. Sem ele, um `POST` com `Content-Type: text/plain` cairia no tratador genérico e devolveria 500, violando a regra "nenhum erro de entrada devolve 500".
- M2: detalhes da disponibilidade e das listagens registrados logo abaixo da regra de cálculo (instante "agora" incluído, agenda única, ordem das verificações, cancelados na listagem). Nenhum deles muda rota, campo ou código de erro.
- M3: `clientName` e `clientContact` aceitam no máximo 120 caracteres (tamanho da coluna). Sem o limite, um texto maior chegaria ao banco e voltaria como 503, quando é erro de entrada (400 `VALIDATION_ERROR`). Espaços nas pontas são removidos antes de gravar.
- M3: `startAt` com segundos (`2027-03-10T10:00:00`) é rejeitado com 400 `VALIDATION_ERROR`, porque o formato do contrato é sem segundos. Um início exatamente igual ao "agora" do `Clock` não é passado e é aceito.
- M3: o cabeçalho `Location` do 201 traz a URL absoluta (`http://host:porta/appointments/{id}`).
- M3: ordem das verificações da criação registrada em `docs/regras-e-decisoes.md`. Nenhuma rota, campo ou código de erro mudou.
- `v1.2.1` (correção de defeito): `startAt` passou a ser lido com validação estrita. Antes, uma data inexistente era ajustada em silêncio (`2027-02-29` virava `2027-02-28` e a resposta era 201 com outro dia) e um ano com mais de 4 dígitos podia estourar no cálculo do fim (500). Também passaram a ser recusados `serviceId` decimal (era truncado para outro serviço) e nome ou contato só com caracteres invisíveis (`U+00A0`, `U+200B`). `CannotCreateTransactionException` passou a responder 503, como as demais falhas de banco. Nenhuma rota, campo ou código de erro mudou.
