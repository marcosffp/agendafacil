package com.agendafacil.falhas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.agendafacil.agenda.AtualizacaoDeStatus;
import com.agendafacil.agenda.ConfirmacaoDeAgendamento;
import com.agendafacil.agenda.ConsultaDeConflitos;
import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.domain.Service;
import com.agendafacil.error.ErrorCode;
import com.agendafacil.support.IntegrationTestBase;
import com.agendafacil.support.MassaDeTeste;
import com.agendafacil.web.AvailabilityResponse;

/**
 * M5 - Fault Injection (docs/fault-injection.md).
 *
 * <p>As falhas são injetadas com {@code @MockitoSpyBean} em componentes da própria aplicação (nunca em
 * repositórios do Spring Data). Os três spies ficam juntos nesta classe para criar um único contexto Spring.
 * O reset padrão do spy, depois de cada teste, devolve o comportamento real.
 *
 * <p>Regras que valem para todos os cenários:
 * <ul>
 *   <li>a requisição vai pela API real (porta aleatória), passando por validação, {@code ReservaDeHorario},
 *       transação e tratador de erros;</li>
 *   <li>o spy roda na thread do servidor, não na do teste. Por isso ele <b>não</b> faz asserções: só guarda o
 *       que observou e lança a falha. As asserções ficam aqui, depois da resposta;</li>
 *   <li>"dentro da transação" é conferido com {@link JdbcTemplate} na mesma conexão da transação. SQL puro não
 *       dispara o flush automático do Hibernate, então o que ele vê é o que o {@code saveAndFlush} já escreveu;</li>
 *   <li>"depois da resposta" é conferido por consulta nova ao repositório, fora da transação da requisição;</li>
 *   <li>sem {@code @Transactional} no teste: a transação do teste esconderia o rollback real.</li>
 * </ul>
 */
@DisplayName("Fault Injection (M5)")
class InjecaoDeFalhasTest extends IntegrationTestBase {

    private static final Logger log = LoggerFactory.getLogger(InjecaoDeFalhasTest.class);

    private static final String DIA = "2027-03-10";
    private static final LocalDateTime DIA_10_AS_10 = LocalDateTime.of(2027, 3, 10, 10, 0);
    private static final LocalDateTime DIA_10_AS_14 = LocalDateTime.of(2027, 3, 10, 14, 0);
    private static final String MENSAGEM_503 = ErrorCode.SERVICE_UNAVAILABLE.mensagemPadrao();

    /** Candidatos de 60 min entre 08:00 e 17:00, a cada 30 min, num dia sem agendamentos. */
    private static final int SLOTS_DIA_LIVRE = 19;

    /** Mesmo valor de {@code ReservaDeHorario.ESPERA_MAXIMA_SEGUNDOS} (package-private, por isso repetido aqui). */
    private static final Duration ESPERA_MAXIMA_DA_AGENDA = Duration.ofSeconds(10);

    @MockitoSpyBean
    private ConfirmacaoDeAgendamento confirmacao;

    @MockitoSpyBean
    private AtualizacaoDeStatus atualizacao;

    @MockitoSpyBean
    private ConsultaDeConflitos consultaDeConflitos;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MassaDeTeste massa;

    private Service corte;

    @BeforeEach
    void criarServico() {
        corte = massa.servico("Corte de cabelo", 60);
    }

    // ---------------------------------------------------------------------------------------------
    // FI1 - RF02: exceção depois de gravar o PENDING e antes de confirmar
    // ---------------------------------------------------------------------------------------------

    @Test
    @DisplayName("FI1 (RF02): falha de banco depois de gravar o PENDING e antes de confirmar -> 503 e rollback do INSERT")
    void fi1FalhaDepoisDeGravarAntesDeConfirmar() {
        long antes = appointmentRepository.count();
        AtomicLong linhasDentro = new AtomicLong(-1);
        AtomicReference<String> statusDentro = new AtomicReference<>();

        doAnswer(invocacao -> {
            Appointment pendente = invocacao.getArgument(0);
            linhasDentro.set(linhasNaTransacao());
            statusDentro.set(statusNaTransacao(pendente.getId()));
            throw new DataAccessResourceFailureException("conexão com o banco perdida (falha injetada no FI1)");
        }).when(confirmacao).confirmar(any());

        criar("Ana Souza", DIA_10_AS_10)
                .expectStatus().isEqualTo(503)
                .expectBody()
                .jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.message").isEqualTo(MENSAGEM_503)
                .jsonPath("$.id").doesNotExist();

        // Dentro da transação: o INSERT do PENDING já tinha chegado ao banco.
        assertThat(linhasDentro.get()).as("linhas dentro da transação").isEqualTo(antes + 1);
        assertThat(statusDentro.get()).as("status gravado dentro da transação").isEqualTo("PENDING");

        // Depois da resposta: rollback. Nada gravado, nenhum PENDING, horário continua livre.
        long depois = appointmentRepository.count();
        assertThat(depois).as("linhas depois da resposta").isEqualTo(antes);
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.PENDING)).isZero();
        List<String> slots = slotsLivres();
        assertThat(slots).hasSize(SLOTS_DIA_LIVRE).contains("2027-03-10T10:00");

        // Recuperação: sem a falha, o mesmo pedido é aceito na hora. Se o lock da agenda não tivesse sido
        // liberado no finally do ReservaDeHorario, este POST esperaria 10 s e receberia 503.
        reset(confirmacao);
        long inicio = System.nanoTime();
        criar("Ana Souza", DIA_10_AS_10)
                .expectStatus().isCreated()
                .expectBody().jsonPath("$.status").isEqualTo("CONFIRMED");
        Duration recuperacao = desde(inicio);
        assertThat(recuperacao).isLessThan(Duration.ofSeconds(5));
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.CONFIRMED)).isEqualTo(1);

        log.info("FI1 | antes={} | dentro da transação: {} linha(s), status {} | resposta 503 SERVICE_UNAVAILABLE "
                        + "| depois: {} linha(s), 0 PENDING, 10:00 livre ({} slots) | recuperação: 201 em {} ms",
                antes, linhasDentro.get(), statusDentro.get(), depois, slots.size(), recuperacao.toMillis());
    }

    @Test
    @DisplayName("FI1, variante (RF02): defeito inesperado no mesmo ponto -> 500 sem stack trace e o mesmo rollback")
    void fi1VarianteDefeitoInesperado() {
        long antes = appointmentRepository.count();
        AtomicLong linhasDentro = new AtomicLong(-1);

        doAnswer(invocacao -> {
            linhasDentro.set(linhasNaTransacao());
            throw new IllegalStateException("defeito simulado (variante do FI1)");
        }).when(confirmacao).confirmar(any());

        String corpo = criar("Ana Souza", DIA_10_AS_10)
                .expectStatus().isEqualTo(500)
                .expectBody(String.class).returnResult().getResponseBody();

        assertThat(corpo).contains("\"code\":\"INTERNAL_ERROR\"")
                .doesNotContain("IllegalStateException")
                .doesNotContain("defeito simulado")
                .doesNotContain("at com.agendafacil");
        assertThat(linhasDentro.get()).as("linhas dentro da transação").isEqualTo(antes + 1);
        long depois = appointmentRepository.count();
        assertThat(depois).as("linhas depois da resposta").isEqualTo(antes);
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.PENDING)).isZero();

        log.info("FI1-variante | antes={} | dentro da transação: {} linha(s) | resposta 500 INTERNAL_ERROR sem stack trace "
                + "| depois: {} linha(s)", antes, linhasDentro.get(), depois);
    }

    // ---------------------------------------------------------------------------------------------
    // FI2 - RF04: falha depois de atualizar o status
    // ---------------------------------------------------------------------------------------------

    @Test
    @DisplayName("FI2 (RF04): falha de banco depois de gravar CANCELLED -> 503 e rollback do UPDATE")
    void fi2FalhaDepoisDeAtualizarStatus() {
        Long id = criarConfirmado("Ana Souza", DIA_10_AS_10);
        AtomicReference<String> statusDentro = new AtomicReference<>();
        AtomicReference<Object> cancelledAtDentro = new AtomicReference<>();

        doAnswer(invocacao -> {
            Appointment cancelado = (Appointment) invocacao.callRealMethod(); // CANCELLED + saveAndFlush
            Map<String, Object> linha = linhaNaTransacao(cancelado.getId());
            statusDentro.set(String.valueOf(linha.get("STATUS")));
            cancelledAtDentro.set(linha.get("CANCELLED_AT"));
            throw new DataAccessResourceFailureException(
                    "conexão com o banco perdida depois do UPDATE (falha injetada no FI2)");
        }).when(atualizacao).cancelar(any());

        client.patch().uri("/appointments/{id}/cancel", id).exchange()
                .expectStatus().isEqualTo(503)
                .expectBody()
                .jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.message").isEqualTo(MENSAGEM_503)
                .jsonPath("$.status").doesNotExist();

        // Dentro da transação: o UPDATE já tinha chegado ao banco.
        assertThat(statusDentro.get()).as("status gravado dentro da transação").isEqualTo("CANCELLED");
        assertThat(cancelledAtDentro.get()).as("cancelled_at dentro da transação").isNotNull();

        // Depois da resposta: rollback. Continua CONFIRMED, sem cancelledAt, e o horário continua ocupado.
        Appointment depois = appointmentRepository.findById(id).orElseThrow();
        assertThat(depois.getStatus()).isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(depois.getCancelledAt()).isNull();
        assertThat(slotsLivres()).doesNotContain("2027-03-10T10:00");
        criar("Bruno Lima", DIA_10_AS_10)
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("TIME_CONFLICT");

        // Recuperação: sem a falha, o mesmo cancelamento funciona.
        reset(atualizacao);
        client.patch().uri("/appointments/{id}/cancel", id).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("CANCELLED")
                .jsonPath("$.cancelledAt").isEqualTo("2027-03-01T09:00");
        assertThat(appointmentRepository.findById(id).orElseThrow().getStatus()).isEqualTo(AppointmentStatus.CANCELLED);

        log.info("FI2 | antes: CONFIRMED | dentro da transação: status {}, cancelled_at {} | resposta 503 SERVICE_UNAVAILABLE "
                        + "| depois: {}, cancelledAt {}, 10:00 ocupado (novo POST -> 409) | recuperação: 200 CANCELLED",
                statusDentro.get(), cancelledAtDentro.get(), depois.getStatus(), depois.getCancelledAt());
    }

    // ---------------------------------------------------------------------------------------------
    // FI3 - RF05 e RF02: timeout na consulta de conflitos
    // ---------------------------------------------------------------------------------------------

    @Test
    @DisplayName("FI3 (RF05 e RF02): timeout na consulta de conflitos -> 503, nenhum horário informado e nada gravado")
    void fi3TimeoutNaConsultaDeConflitos() {
        massa.confirmado(corte, "Ana Souza", DIA_10_AS_10);
        long antes = appointmentRepository.count();

        doThrow(new QueryTimeoutException("consulta de conflitos excedeu o tempo (falha injetada no FI3)"))
                .when(consultaDeConflitos).ativosQueSobrepoem(any());

        // RF05: nunca dizer que um horário está livre quando a consulta falhou.
        disponibilidade()
                .expectStatus().isEqualTo(503)
                .expectBody()
                .jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.message").isEqualTo(MENSAGEM_503)
                .jsonPath("$.slots").doesNotExist();

        // RF02: sem a checagem de conflito, nada é gravado nem confirmado (RN04 e RN07 preservadas).
        criar("Bruno Lima", DIA_10_AS_14)
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE");
        long depois = appointmentRepository.count();
        assertThat(depois).isEqualTo(antes);
        verify(confirmacao, never()).confirmar(any());

        // Recuperação: a disponibilidade volta (10:00 ocupado) e a criação é aceita.
        reset(consultaDeConflitos);
        List<String> slots = slotsLivres();
        assertThat(slots).hasSize(16).doesNotContain("2027-03-10T10:00").contains("2027-03-10T14:00");
        criar("Bruno Lima", DIA_10_AS_14).expectStatus().isCreated();
        assertThat(appointmentRepository.count()).isEqualTo(antes + 1);

        log.info("FI3 | antes={} | disponibilidade: 503 sem slots | criação: 503 | depois: {} linha(s), confirmar() "
                + "nunca chamado | recuperação: disponibilidade 200 ({} slots) e criação 201", antes, depois, slots.size());
    }

    // ---------------------------------------------------------------------------------------------
    // FI4 - RF02: latência na consulta de conflitos com o lock da agenda preso
    // ---------------------------------------------------------------------------------------------

    @Test
    @DisplayName("FI4 (RF02): latência na consulta de conflitos segura a agenda -> outra criação recebe 503 após a espera máxima, sem duplicar")
    void fi4LatenciaNaConsultaDeConflitosSeguraAAgenda() throws Exception {
        CountDownLatch entrou = new CountDownLatch(1);
        CountDownLatch liberar = new CountDownLatch(1);
        AtomicBoolean primeiraChamada = new AtomicBoolean(true);

        // Só a 1ª chamada fica presa (latência); as seguintes são reais.
        doAnswer(invocacao -> {
            if (primeiraChamada.compareAndSet(true, false)) {
                entrou.countDown();
                liberar.await(30, TimeUnit.SECONDS);
            }
            return invocacao.callRealMethod();
        }).when(consultaDeConflitos).ativosQueSobrepoem(any());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Resposta> lenta = null;
        try {
            lenta = pool.submit(() -> medir(() -> criar("Ana Souza", DIA_10_AS_10)));
            assertThat(entrou.await(10, TimeUnit.SECONDS)).as("POST lento chegou à consulta de conflitos").isTrue();

            Resposta outra;
            Duration disponibilidade;
            try {
                // A disponibilidade não passa pelo lock da agenda: continua respondendo normalmente.
                long inicio = System.nanoTime();
                assertThat(slotsLivres()).hasSize(SLOTS_DIA_LIVRE);
                disponibilidade = desde(inicio);
                assertThat(disponibilidade).isLessThan(Duration.ofSeconds(5));

                // Outra criação, num horário sem conflito, espera a agenda até o limite e desiste com 503.
                outra = pool.submit(() -> medir(() -> criar("Bruno Lima", DIA_10_AS_14))).get(30, TimeUnit.SECONDS);
                assertThat(appointmentRepository.count()).as("nada gravado enquanto a agenda está presa").isZero();
            } finally {
                liberar.countDown(); // nunca deixar a thread do servidor presa
            }

            assertThat(outra.status()).isEqualTo(503);
            assertThat(outra.corpo()).contains("\"code\":\"SERVICE_UNAVAILABLE\"").contains(MENSAGEM_503);
            assertThat(outra.tempo())
                    .isGreaterThanOrEqualTo(ESPERA_MAXIMA_DA_AGENDA.minusMillis(500))
                    .isLessThan(ESPERA_MAXIMA_DA_AGENDA.plusSeconds(5));

            Resposta resultadoDaLenta = lenta.get(30, TimeUnit.SECONDS);
            assertThat(resultadoDaLenta.status()).isEqualTo(201);
            assertThat(appointmentRepository.count()).as("só o pedido lento foi gravado").isEqualTo(1);

            // Recuperação: com a agenda livre, o pedido recusado é aceito na hora.
            long inicio = System.nanoTime();
            criar("Bruno Lima", DIA_10_AS_14).expectStatus().isCreated();
            Duration recuperacao = desde(inicio);
            assertThat(recuperacao).isLessThan(Duration.ofSeconds(5));
            assertThat(appointmentRepository.countByStatus(AppointmentStatus.CONFIRMED)).isEqualTo(2);

            log.info("FI4 | POST lento segurando a agenda | disponibilidade durante a espera: 200 em {} ms "
                            + "| outra criação: {} {} após {} ms | POST lento: {} | depois: 1 linha (sem duplicar) "
                            + "| recuperação: 201 em {} ms",
                    disponibilidade.toMillis(), outra.status(), "SERVICE_UNAVAILABLE", outra.tempo().toMillis(),
                    resultadoDaLenta.status(), recuperacao.toMillis());
        } finally {
            liberar.countDown(); // também se uma asserção falhar antes do try interno
            aguardarFim(lenta);  // isolamento: o POST lento não pode gravar depois da limpeza do próximo teste
            pool.shutdownNow();
        }
    }

    /**
     * Espera (no máximo 30 s) a requisição lenta do FI4 terminar. Sem isso, se uma asserção falhar no meio do
     * FI4, o POST lento continua no servidor depois do fim do teste e grava 10:00 depois da limpeza do teste
     * seguinte, contaminando-o. O latch já foi liberado antes, então a espera não fica presa; no caminho de
     * sucesso a requisição já terminou e o retorno é imediato. Erros aqui são ignorados: o resultado já foi
     * verificado (ou o teste já falhou por outro motivo).
     */
    private static void aguardarFim(Future<Resposta> lenta) {
        if (lenta == null) {
            return;
        }
        try {
            lenta.get(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            log.warn("FI4: a requisição lenta não terminou normalmente no encerramento do teste: {}", e.toString());
        }
    }

    // ---------------------------------------------------------------------------------------------
    // FI5 - RF05 e RF02: consulta de conflitos devolve dado malformado (fim antes do início)
    // ---------------------------------------------------------------------------------------------

    @Test
    @DisplayName("FI5 (RF05 e RF02): consulta de conflitos devolve registro corrompido -> nenhum horário informado, "
            + "criação recusada com base no registro corrompido e nada gravado")
    void fi5DadoMalformadoNaConsultaDeConflitos() {
        Appointment real = massa.confirmado(corte, "Ana Souza", DIA_10_AS_10);
        long antes = appointmentRepository.count();

        // A consulta "funciona" (não lança exceção), mas cada registro volta corrompido: fim 60 min ANTES do
        // início, como uma linha editada à mão no banco. As cópias são objetos novos, fora do contexto de
        // persistência, então a corrupção nunca é gravada. O spy guarda quantas vezes foi chamado e o que
        // entregou, para provar que a falha chegou a cada fluxo (as asserções ficam fora do spy).
        AtomicInteger chamadas = new AtomicInteger();
        AtomicReference<List<Appointment>> entregues = new AtomicReference<>();
        doAnswer(invocacao -> {
            @SuppressWarnings("unchecked")
            List<Appointment> reais = (List<Appointment>) invocacao.callRealMethod();
            List<Appointment> corrompidos = reais.stream().map(InjecaoDeFalhasTest::corrompido).toList();
            entregues.set(corrompidos);
            chamadas.incrementAndGet();
            return corrompidos;
        }).when(consultaDeConflitos).ativosQueSobrepoem(any());

        // RF05: com um dado inválido, a disponibilidade não pode adivinhar o que está livre.
        String corpo = disponibilidade()
                .expectStatus().isEqualTo(500)
                .expectBody(String.class).returnResult().getResponseBody();
        assertThat(corpo).contains("\"code\":\"INTERNAL_ERROR\"")
                .doesNotContain("\"slots\"")
                .doesNotContain("IllegalArgumentException")
                .doesNotContain("at com.agendafacil");
        assertThat(chamadas.get()).as("a disponibilidade passou pela consulta corrompida").isEqualTo(1);
        assertCorrompido(entregues.get());

        // RF02: a criação às 10:00 recebe o registro corrompido e mesmo assim o trata como ocupado (RN04).
        // Sem as duas conferências do spy, o 409 poderia vir de um caminho que nem passou pela falha.
        chamadas.set(0);
        entregues.set(null);
        criar("Bruno Lima", DIA_10_AS_10)
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("TIME_CONFLICT");
        assertThat(chamadas.get()).as("a criação passou pela consulta corrompida").isEqualTo(1);
        assertCorrompido(entregues.get());

        // Nada gravado: nenhuma linha nova, nenhuma confirmação, nenhum PENDING, registro real intacto.
        long depois = appointmentRepository.count();
        assertThat(depois).isEqualTo(antes);
        verify(confirmacao, never()).confirmar(any());
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.PENDING)).isZero();
        Appointment original = appointmentRepository.findById(real.getId()).orElseThrow();
        assertThat(original.getClientName()).as("o registro real não foi alterado").isEqualTo("Ana Souza");
        assertThat(original.getStartAt()).isEqualTo(DIA_10_AS_10);
        assertThat(original.getEndAt()).isEqualTo(DIA_10_AS_10.plusHours(1));
        assertThat(original.getStatus()).isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(original.getCancelledAt()).isNull();

        // Recuperação: com a consulta íntegra, a disponibilidade volta (10:00 ocupado).
        reset(consultaDeConflitos);
        List<String> slots = slotsLivres();
        assertThat(slots).hasSize(16).doesNotContain("2027-03-10T10:00");

        log.info("FI5 | antes={} | disponibilidade: consulta corrompida chamada 1 vez, 500 INTERNAL_ERROR sem slots e "
                + "sem stack trace | criação às 10:00: consulta corrompida chamada 1 vez (fim antes do início), "
                + "409 TIME_CONFLICT | depois: {} linha(s), 0 PENDING, confirmar() nunca chamado, registro real intacto "
                + "| recuperação: disponibilidade 200 ({} slots)", antes, depois, slots.size());
    }

    /** O spy entregou exatamente o registro das 10:00, com o fim antes do início. */
    private static void assertCorrompido(List<Appointment> entregues) {
        assertThat(entregues).as("registros entregues pela consulta corrompida").hasSize(1);
        Appointment corrompido = entregues.getFirst();
        assertThat(corrompido.getStartAt()).isEqualTo(DIA_10_AS_10);
        assertThat(corrompido.getEndAt()).as("fim antes do início").isEqualTo(DIA_10_AS_10.minusHours(1));
    }

    // ---------------------------------------------------------------------------------------------
    // Apoio
    // ---------------------------------------------------------------------------------------------

    private RestTestClient.ResponseSpec criar(String cliente, LocalDateTime inicio) {
        Map<String, Object> corpo = Map.of(
                "clientName", cliente,
                "clientContact", cliente.toLowerCase().replace(' ', '.') + "@email.com",
                "serviceId", corte.getId(),
                "startAt", inicio.toString());
        return client.post().uri("/appointments").contentType(MediaType.APPLICATION_JSON).body(corpo).exchange();
    }

    private Long criarConfirmado(String cliente, LocalDateTime inicio) {
        Map<?, ?> criado = criar(cliente, inicio)
                .expectStatus().isCreated()
                .expectBody(Map.class).returnResult().getResponseBody();
        return ((Number) criado.get("id")).longValue();
    }

    private RestTestClient.ResponseSpec disponibilidade() {
        return client.get().uri("/appointments/availability?serviceId={s}&date={d}", corte.getId(), DIA).exchange();
    }

    /** Inícios dos horários livres em {@value #DIA}, no formato do contrato (ex.: 2027-03-10T10:00). */
    private List<String> slotsLivres() {
        AvailabilityResponse resposta = disponibilidade()
                .expectStatus().isOk()
                .expectBody(AvailabilityResponse.class).returnResult().getResponseBody();
        return resposta.slots().stream().map(s -> s.startAt().toString()).toList();
    }

    /** Chamado de dentro do spy: conta as linhas na conexão da transação em andamento. */
    private long linhasNaTransacao() {
        return jdbc.queryForObject("select count(*) from appointments", Long.class);
    }

    /** Chamado de dentro do spy: status gravado na conexão da transação em andamento. */
    private String statusNaTransacao(Long id) {
        List<String> status = jdbc.queryForList("select status from appointments where id = ?", String.class, id);
        return status.isEmpty() ? "<nenhuma linha>" : status.getFirst();
    }

    /** Chamado de dentro do spy: status e cancelled_at gravados na conexão da transação em andamento. */
    private Map<String, Object> linhaNaTransacao(Long id) {
        return jdbc.queryForMap("select status, cancelled_at from appointments where id = ?", id);
    }

    /** Executa a requisição e mede o tempo total até a resposta (o {@code exchange()} já faz a chamada). */
    private static Resposta medir(Supplier<RestTestClient.ResponseSpec> requisicao) {
        long inicio = System.nanoTime();
        EntityExchangeResult<String> resultado = requisicao.get().expectBody(String.class).returnResult();
        return new Resposta(resultado.getStatus().value(), resultado.getResponseBody(), desde(inicio));
    }

    /** Cópia nova (não gerenciada pelo JPA) do agendamento, com o fim 60 min antes do início. */
    private static Appointment corrompido(Appointment real) {
        Service duracaoNegativa = new Service("corrompido", null, BigDecimal.ZERO, -60);
        return new Appointment(real.getClientName(), real.getClientContact(), duracaoNegativa,
                real.getStartAt(), real.getStatus(), real.getCreatedAt());
    }

    private static Duration desde(long inicioNanos) {
        return Duration.ofNanos(System.nanoTime() - inicioNanos);
    }

    private record Resposta(int status, String corpo, Duration tempo) {
    }
}
