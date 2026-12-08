# Regras de negócio e decisões da equipe

Fonte: enunciado do trabalho (RF01 a RF05, RN01 a RN07) e decisões tomadas no [plano de execução v3](planejamento/plano-de-execucao-v3.md) (documento histórico).

## Regras de negócio

| Regra | Como implementar |
| --- | --- |
| RN01 nome e contato | Validação obrigatória na entrada (`@NotBlank`) |
| RN02 serviço cadastrado | Buscar o serviço antes de agendar |
| RN03 sem data passada | Comparar com o "agora" do `Clock` injetado |
| RN04 sem conflito | Há conflito se `novoInicio < fimExistente` e `novoFim > inicioExistente`, só entre ativos. A consulta fica no componente `ConsultaDeConflitos`. A criação é protegida contra requisições simultâneas (decisão 7) |
| RN05 cancelar só ativo | Rejeitar id inexistente (404) ou já cancelado (409) |
| RN06 liberar horário | Cancelados ficam fora da checagem de conflito e voltam a aparecer na disponibilidade |
| RN07 confirmar após validar | Na mesma transação: validar → gravar como `PENDING` com `saveAndFlush` → componente `ConfirmacaoDeAgendamento` muda para `CONFIRMED` com `saveAndFlush` → commit |

## Decisões da equipe

1. Agenda única: um atendimento por vez, para qualquer serviço.
2. Horário de funcionamento: das 08:00 às 18:00, todos os dias.
3. Encostar um horário no outro não é conflito (10:00–11:00 e 11:00–12:00 convivem).
4. RN02 responde 404, porque o serviço referenciado não existe.
5. A criação força a escrita no banco (`saveAndFlush`) antes da confirmação, para que o rollback seja verificável (ver Macro 5).
6. Cancelar um agendamento cujo horário já passou é permitido. RN05 só proíbe cancelar o que não existe ou já foi cancelado, e permitir mantém a regra simples.
7. Proteção contra concorrência: sem ela, duas requisições simultâneas podem consultar conflitos ao mesmo tempo, não ver nada e gravar as duas, violando RN04. A criação passa por um componente `ReservaDeHorario` **sem** `@Transactional`, que adquire um `ReentrantLock` único (agenda única), chama o serviço transacional de criação (que é **outro bean**, para que a transação seja aplicada) e só libera o lock depois que o serviço retornar, ou seja, depois do commit. Vale para uma única instância da aplicação, que é o cenário do trabalho.
8. Execução em Docker: a aplicação, os testes e o k6 rodam em containers (`Dockerfile` e `docker-compose.yml`). O Maven Wrapper continua funcionando fora do Docker, como alternativa para quem tem JDK 21 instalado. O banco H2 em arquivo fica no volume `agendafacil-data`, que sobrevive a `docker compose down` (só `docker compose down -v` apaga).

## Onde cada regra está no código (M1)

| Item | Arquivo | Teste |
| --- | --- | --- |
| RN04 e decisão 3 (função de conflito) | `agenda/Periodo.java` | `agenda/PeriodoTest.java` |
| Decisão 2 (horário de funcionamento) | `agenda/HorarioDeFuncionamento.java` | `agenda/HorarioDeFuncionamentoTest.java` |
| RN03 ("agora" do `Clock`) | `config/ClockConfig.java` | `config/ClockConfigTest.java` |
| Status e "ativo" | `domain/AppointmentStatus.java` | — |

## Onde cada regra está no código (M2 - consultas)

| Item | Arquivo | Teste |
| --- | --- | --- |
| RN04 na disponibilidade (só ativos ocupam; encostar não é conflito) | `agenda/GradeDeHorarios.java`, `agenda/ConsultaDeConflitos.java` | `agenda/GradeDeHorariosTest.java`, `web/AvailabilityTest.java` |
| RN06 (cancelado volta a aparecer na disponibilidade) | `ConsultaDeConflitos` filtra `status <> CANCELLED` | `web/AvailabilityTest.canceladoNaoOcupa` |
| Decisão 1 (agenda única) na disponibilidade | `ConsultaDeAgendamentos.disponibilidade` busca ativos de qualquer serviço | `web/AvailabilityTest.outroServicoOcupa` |
| Decisão 2 (08:00 às 18:00) na grade | `agenda/GradeDeHorarios.java` | `agenda/GradeDeHorariosTest.java` |
| RN02 na disponibilidade (404) | `agenda/ConsultaDeAgendamentos.java` | `web/AvailabilityTest.servicoInexistente` |
| RN03 na disponibilidade (data passada, 400) | `agenda/ConsultaDeAgendamentos.java` | `web/AvailabilityTest.dataPassada` |
| Nenhum erro de entrada devolve 500 | `error/GlobalExceptionHandler.java` | `web/ConsultasErrosDeEntradaTest.java`; na criação, `web/AppointmentCreationTest.corpoIlegivel`, `dataInexistente`, `serviceIdDecimal` |

## Onde cada regra está no código (M3 - agendar, cancelar e concorrência)

| Item | Arquivo | Teste |
| --- | --- | --- |
| RN01 (nome e contato obrigatórios, até 120 caracteres, com ao menos uma letra ou um número) | `web/CreateAppointmentRequest.java` (`@NotBlank`, `@Size`, `@Pattern`) | `web/AppointmentCreationTest.camposObrigatorios`, `nomeLongoDemais`, `soCaracteresInvisiveis`; BDD C6 (sem nome e sem contato) |
| Data e hora de início que existem (data inexistente nunca é ajustada para outro dia; `v1.2.1`) | `web/CreateAppointmentRequest.java` (`@JsonFormat` estrito, `uuuu-MM-dd'T'HH:mm`) | `web/AppointmentCreationTest.dataInexistente`, `vinteENoveDeFevereiroEmAnoBissexto` |
| RN02 na criação (404) | `agenda/CriacaoDeAgendamento.java` | `web/AppointmentCreationTest.servicoInexistente` |
| RN03 na criação (400 `PAST_DATE`; exatamente o "agora" é aceito) | `agenda/CriacaoDeAgendamento.java` | `web/AppointmentCreationTest.horarioPassado`, `hojeAntesEDepoisDoAgora` |
| Decisão 2 na criação (400 `OUTSIDE_BUSINESS_HOURS`) | `agenda/CriacaoDeAgendamento.java` + `HorarioDeFuncionamento.dentro` | `web/AppointmentCreationTest.foraDoHorario`, `limitesDoDiaAceitos` |
| RN04 na criação (409; exata, parcial antes, parcial depois, englobando) | `agenda/ConsultaDeConflitos.java` | `web/AppointmentCreationTest.conflito`, `englobaExistente` |
| Decisões 1 e 3 na criação | `agenda/ConsultaDeConflitos.java` (ativos de qualquer serviço, intervalo semiaberto) | `web/AppointmentCreationTest.outroServicoConflita`, `encostarNaoEConflito` |
| RN07 e decisão 5 (`PENDING` com `saveAndFlush` → `CONFIRMED` com `saveAndFlush` → commit) | `agenda/CriacaoDeAgendamento.java`, `agenda/ConfirmacaoDeAgendamento.java` (ponto do FI1) | `web/AppointmentCreationTest.criaComSucesso`, `nenhumPendenteVisivel` |
| RN05 (404 inexistente, 409 já cancelado) | `agenda/CancelamentoDeAgendamento.java` | `web/AppointmentCancelTest.inexistente`, `cancelamentoRepetido`; BDD C10 (inexistente) e C7 (repetido) |
| RF04 (status `CANCELLED`, `cancelledAt` pelo `Clock`) | `agenda/AtualizacaoDeStatus.java` (ponto do FI2) | `web/AppointmentCancelTest.cancelaComSucesso` |
| RN06 (cancelar libera o horário para disponibilidade e criação) | `ConsultaDeConflitos` filtra `status <> CANCELLED` | `web/AppointmentCancelTest.cancelarLiberaHorario`, `web/AppointmentCreationTest.canceladoNaoConflita` |
| Decisão 6 (cancelar horário passado é permitido) | `agenda/CancelamentoDeAgendamento.java` (não compara com o `Clock`) | `web/AppointmentCancelTest.cancelaAgendamentoPassado` |
| Decisão 7 (concorrência na criação) | `agenda/ReservaDeHorario.java` (sem `@Transactional`) chama `CriacaoDeAgendamento` (outro bean, `@Transactional`) | `web/ConcorrenciaTest` (10 threads, 5 rodadas por cenário) |
| Cancelamentos simultâneos do mesmo agendamento (complemento da decisão 7) | `AppointmentRepository.findParaAtualizarById` (`PESSIMISTIC_WRITE`) | `web/ConcorrenciaTest.cancelamentosSimultaneos` |

Ordem das verificações na criação: corpo (RN01, 400) → serviço (RN02, 404) → passado (RN03, 400) → horário de funcionamento (400) → conflito (RN04, 409) → grava `PENDING` → confirma. A primeira regra violada é a que responde.

Detalhes do M3 que completam a decisão 7:

- O lock é justo (`new ReentrantLock(true)`) e a espera tem limite de 10 s. Se o limite estourar (ex.: o banco travou segurando outra criação), a aplicação lança `CannotAcquireLockException`, que é uma `DataAccessException`, e responde 503 `SERVICE_UNAVAILABLE`, como qualquer falha de dependência.
- O cancelamento não passa pelo lock da agenda, porque não cria conflito. Para que dois cancelamentos simultâneos do mesmo agendamento não recebam 200 os dois, a leitura usa `SELECT ... FOR UPDATE`: o segundo espera o primeiro terminar, vê `CANCELLED` e recebe 409.
- Evidência de que a proteção é necessária: com o lock removido, o teste de concorrência falhou em 10 de 10 rodadas, com até 8 agendamentos aceitos para o mesmo horário e até 10 para horários sobrepostos (ver `evidencias/api/m3-concorrencia.md`).

## Onde cada regra está no código (M5 - fault injection)

Fichas completas em [fault-injection.md](fault-injection.md). Todos os testes estão em `falhas/InjecaoDeFalhasTest.java`.

| Cenário | Regra preservada sob falha | Ponto de injeção | Teste |
| --- | --- | --- | --- |
| FI1 exceção depois de gravar, antes de confirmar | RN07 e decisão 5 (rollback do INSERT; nenhum `PENDING` visível) | `agenda/ConfirmacaoDeAgendamento.confirmar` | `fi1FalhaDepoisDeGravarAntesDeConfirmar` |
| FI1 variante: defeito inesperado | critério 503 × 500 (500 sem stack trace, mesmo rollback) | `agenda/ConfirmacaoDeAgendamento.confirmar` | `fi1VarianteDefeitoInesperado` |
| FI2 falha depois de atualizar o status | RF04 e RN06 (rollback do UPDATE; horário não é liberado) | `agenda/AtualizacaoDeStatus.cancelar` | `fi2FalhaDepoisDeAtualizarStatus` |
| FI3 timeout na consulta de conflitos | RN04 e RF05 (nenhum horário informado como livre; nada gravado) | `agenda/ConsultaDeConflitos.ativosQueSobrepoem` | `fi3TimeoutNaConsultaDeConflitos` |
| FI4 latência com a agenda presa | decisão 7 (espera limitada a 10 s → 503; sem duplicar) | `agenda/ConsultaDeConflitos.ativosQueSobrepoem` | `fi4LatenciaNaConsultaDeConflitosSeguraAAgenda` |
| FI5 dado malformado (fim antes do início) na consulta de conflitos | RN04 e RF05 (nenhum horário informado como livre; a criação recebe o registro corrompido e o trata como ocupado; nada gravado) | `agenda/ConsultaDeConflitos.ativosQueSobrepoem` | `fi5DadoMalformadoNaConsultaDeConflitos` |
