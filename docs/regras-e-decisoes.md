# Regras de negócio e decisões da equipe

Fonte: enunciado do trabalho (RF01 a RF05, RN01 a RN07) e decisões tomadas no plano de execução v3.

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
| Nenhum erro de entrada devolve 500 | `error/GlobalExceptionHandler.java` | `web/ConsultasErrosDeEntradaTest.java` |

As demais regras (RN01, RN05, RN07, decisões 5 a 7) e o uso de RN02 a RN04 na criação são implementados no M3.
