package com.agendafacil.bdd;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.domain.Service;
import com.agendafacil.repository.AppointmentRepository;
import com.agendafacil.repository.ServiceRepository;
import com.agendafacil.support.RelogioDeTeste;

import io.cucumber.java.ParameterType;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.E;
import io.cucumber.java.pt.Entao;
import io.cucumber.java.pt.Quando;

/**
 * Steps de agendamento.feature e cancelamento.feature (M4).
 *
 * <p>As ações passam pela API real (porta aleatória, {@link RestTestClient}); as verificações conferem
 * status, código de erro, mensagem e o estado no banco. "Hoje", "amanhã" e "ontem" vêm do mesmo
 * {@link Clock} da aplicação, parado em 2027-03-01T09:00, nunca de {@code LocalDate.now()}. Nos testes esse
 * relógio é o {@link RelogioDeTeste}: o C7 o avança, e ele volta às 09:00 antes de cada cenário.
 * A limpeza do banco antes de cada cenário é o hook {@code @Before} de {@link ServicoSteps}.
 */
public class AgendamentoSteps {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON =
            new ParameterizedTypeReference<>() { };

    @Autowired
    private RestTestClient client;

    @Autowired
    private Clock clock;

    @Autowired
    private RelogioDeTeste relogio;

    @Autowired
    private ServiceRepository serviceRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    /** Última resposta HTTP do cenário. */
    private EntityExchangeResult<Map<String, Object>> resposta;

    /** Agendamento criado no "Dado" ou no último POST bem-sucedido. */
    private Long idAgendamento;

    private LocalDateTime cancelledAtOriginal;

    @ParameterType("hoje|amanhã|ontem")
    public LocalDate dia(String dia) {
        LocalDate hoje = LocalDate.now(clock);
        return switch (dia) {
            case "hoje" -> hoje;
            case "amanhã" -> hoje.plusDays(1);
            case "ontem" -> hoje.minusDays(1);
            default -> throw new IllegalArgumentException(dia);
        };
    }

    @ParameterType("nome|contato")
    public String campoObrigatorio(String campo) {
        return campo;
    }

    // ---------------------------------------------------------------- Dado

    @Dado("que existe um agendamento ativo {dia} às {string}")
    public void queExisteUmAgendamentoAtivo(LocalDate dia, String horario) {
        solicitar("Cliente Existente", "existente@email.com", dia, horario);
        assertThat(resposta.getStatus().value()).as("pré-condição: criar o agendamento").isEqualTo(201);
        idAgendamento = idDaResposta();
    }

    /**
     * Primeiro cancelamento (pré-condição do C7). Guarda o instante em que ele aconteceu e confere que a
     * resposta e o banco registraram exatamente esse instante.
     */
    @E("esse agendamento já foi cancelado")
    public void esseAgendamentoJaFoiCancelado() {
        LocalDateTime momentoDoCancelamento = LocalDateTime.now(clock);
        cancelar();
        assertThat(resposta.getStatus().value()).as("pré-condição: primeiro cancelamento").isEqualTo(200);
        assertThat(corpo().get("status")).as("pré-condição: status do primeiro cancelamento").isEqualTo("CANCELLED");
        assertThat(corpo().get("cancelledAt")).as("pré-condição: cancelledAt na resposta")
                .isEqualTo(momentoDoCancelamento.toString());
        cancelledAtOriginal = appointmentRepository.findById(idAgendamento).orElseThrow().getCancelledAt();
        assertThat(cancelledAtOriginal).as("pré-condição: cancelledAt gravado").isEqualTo(momentoDoCancelamento);
    }

    /**
     * Faz o tempo passar para toda a aplicação (o {@link Clock} é o {@link RelogioDeTeste}). Sem isso, uma
     * regravação indevida do {@code cancelledAt} gravaria o mesmo valor e não seria detectada.
     */
    @E("passaram-se {int} minutos desde o cancelamento")
    public void passaramSeMinutos(int minutos) {
        LocalDateTime antes = LocalDateTime.now(clock);
        relogio.avancar(Duration.ofMinutes(minutos));
        assertThat(LocalDateTime.now(clock)).as("o relógio da aplicação avançou").isEqualTo(antes.plusMinutes(minutos));
    }

    // ---------------------------------------------------------------- Quando

    @Quando("o cliente {string} com contato {string} solicita um agendamento {dia} às {string}")
    public void oClienteSolicita(String nome, String contato, LocalDate dia, String horario) {
        solicitar(nome, contato, dia, horario);
    }

    /** Usado quando já existe o agendamento de outra pessoa no "Dado" (C2, C3). */
    @Quando("outro cliente solicita um agendamento {dia} às {string}")
    public void outroClienteSolicita(LocalDate dia, String horario) {
        solicitar("Bruno Lima", "bruno@email.com", dia, horario);
    }

    /** Usado quando não existe nenhum agendamento antes (C5, C9). */
    @Quando("um cliente solicita um agendamento {dia} às {string}")
    public void umClienteSolicita(LocalDate dia, String horario) {
        solicitar("Bruno Lima", "bruno@email.com", dia, horario);
    }

    /** RN01 (C6): o corpo vai sem o campo indicado ("nome" = {@code clientName}, "contato" = {@code clientContact}). */
    @Quando("um cliente solicita um agendamento {dia} às {string} sem informar o {campoObrigatorio}")
    public void clienteSolicitaSemCampo(LocalDate dia, String horario, String campo) {
        switch (campo) {
            case "nome" -> solicitar(null, "carla@email.com", dia, horario);
            case "contato" -> solicitar("Carla Dias", null, dia, horario);
            default -> throw new IllegalArgumentException(campo);
        }
    }

    @Quando("um cliente solicita um agendamento {dia} às {string} para um serviço que não existe")
    public void clienteSolicitaServicoInexistente(LocalDate dia, String horario) {
        solicitar("Diego Alves", "diego@email.com", servico().getId() + 1000, dia, horario);
    }

    @Quando("o cliente cancela esse agendamento")
    public void oClienteCancela() {
        cancelar();
    }

    @Quando("o cliente tenta cancelar esse agendamento novamente")
    public void oClienteTentaCancelarNovamente() {
        cancelar();
    }

    /** RN05 (C10): um id que não pertence a nenhum agendamento gravado. */
    @Quando("o cliente tenta cancelar um agendamento que não existe")
    public void oClienteTentaCancelarInexistente() {
        long inexistente = idAgendamento + 1000;
        assertThat(appointmentRepository.existsById(inexistente)).as("pré-condição: id inexistente").isFalse();
        cancelar(inexistente);
    }

    // ---------------------------------------------------------------- Então

    /**
     * "Confirmar" na linguagem do negócio. Por baixo, confere também o banco (RN07): o agendamento ficou
     * gravado como CONFIRMED e nenhum registro ficou PENDING, que é um estado interno da transação.
     */
    @Entao("o sistema deve confirmar o agendamento com status {int}")
    public void deveConfirmarOAgendamento(int status) {
        assertThat(resposta.getStatus().value()).isEqualTo(status);
        assertThat(corpo().get("status")).isEqualTo("CONFIRMED");
        idAgendamento = idDaResposta();
        assertThat(appointmentRepository.findById(idAgendamento).orElseThrow().getStatus())
                .as("status gravado no banco").isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.PENDING))
                .as("nenhum agendamento pendente").isZero();
    }

    @Entao("o sistema deve confirmar o cancelamento com status {int}")
    public void deveConfirmarOCancelamento(int status) {
        assertThat(resposta.getStatus().value()).isEqualTo(status);
        assertThat(corpo().get("status")).isEqualTo("CANCELLED");
        assertThat(corpo().get("cancelledAt")).isEqualTo(LocalDateTime.now(clock).toString());
        assertThat(appointmentRepository.findById(idAgendamento).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.CANCELLED);
    }

    @Entao("o sistema deve rejeitar a solicitação com status {int}")
    public void deveRejeitar(int status) {
        assertThat(resposta.getStatus().value()).isEqualTo(status);
    }

    @E("deve informar o código {string}")
    public void deveInformarOCodigo(String codigo) {
        assertThat(corpo().get("code")).isEqualTo(codigo);
    }

    @E("deve informar que o horário não está disponível")
    public void deveInformarHorarioIndisponivel() {
        assertThat(corpo().get("message")).isEqualTo("Horário não está disponível");
    }

    @E("a mensagem deve ser {string}")
    public void aMensagemDeveSer(String mensagem) {
        assertThat(corpo().get("message")).isEqualTo(mensagem);
    }

    @E("o agendamento deve terminar {dia} às {string}")
    public void oAgendamentoDeveTerminar(LocalDate dia, String horario) {
        String esperado = LocalDateTime.of(dia, LocalTime.parse(horario)).toString();
        assertThat(corpo().get("endAt")).isEqualTo(esperado);
        assertThat(appointmentRepository.findById(idAgendamento).orElseThrow().getEndAt().toString())
                .isEqualTo(esperado);
    }

    @E("nenhum agendamento deve ter sido gravado")
    public void nenhumAgendamentoGravado() {
        assertThat(appointmentRepository.count()).isZero();
    }

    @E("deve continuar existindo apenas {int} agendamento ativo {dia}")
    public void deveContinuarExistindo(int quantidade, LocalDate dia) {
        assertThat(ativosNoDia(dia)).hasSize(quantidade);
    }

    @E("deve existir {int} agendamento ativo {dia}")
    public void deveExistirAtivo(int quantidade, LocalDate dia) {
        assertThat(ativosNoDia(dia)).hasSize(quantidade);
    }

    @E("devem existir {int} agendamentos ativos {dia}")
    public void devemExistirAtivos(int quantidade, LocalDate dia) {
        assertThat(ativosNoDia(dia)).hasSize(quantidade);
    }

    /** RN06: depois do cancelamento, uma nova solicitação para o mesmo horário é aceita. */
    @E("outro cliente deve conseguir agendar {dia} às {string}")
    public void outroClienteDeveConseguirAgendar(LocalDate dia, String horario) {
        solicitar("Bruno Lima", "bruno@email.com", dia, horario);
        deveConfirmarOAgendamento(201);
        assertThat(ativosNoDia(dia)).as("ativos no dia").hasSize(1);
    }

    @E("o horário das {string} de {dia} deve aparecer na disponibilidade")
    public void horarioDeveAparecerNaDisponibilidade(String horario, LocalDate dia) {
        Map<String, Object> disponibilidade = client.get()
                .uri("/appointments/availability?serviceId={s}&date={d}", servico().getId(), dia)
                .exchange()
                .expectStatus().isOk()
                .expectBody(JSON)
                .returnResult()
                .getResponseBody();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> slots = (List<Map<String, Object>>) disponibilidade.get("slots");
        assertThat(slots).extracting(s -> s.get("startAt"))
                .contains(LocalDateTime.of(dia, LocalTime.parse(horario)).toString());
    }

    /**
     * RN05: a tentativa repetida não altera o registro. O relógio já avançou desde o primeiro cancelamento,
     * então uma regravação do {@code cancelledAt} teria um valor diferente e seria detectada aqui.
     */
    @E("o agendamento deve continuar cancelado com a data do primeiro cancelamento")
    public void continuaCanceladoComDataDoPrimeiroCancelamento() {
        Appointment a = appointmentRepository.findById(idAgendamento).orElseThrow();
        assertThat(a.getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(a.getCancelledAt()).as("cancelledAt continua o do primeiro cancelamento")
                .isEqualTo(cancelledAtOriginal);
        assertThat(a.getCancelledAt()).as("cancelledAt não foi regravado com o horário da nova tentativa")
                .isNotEqualTo(LocalDateTime.now(clock));
        assertThat(appointmentRepository.count()).as("nenhum registro novo").isEqualTo(1);
    }

    /** RN05 (C10): a tentativa com id inexistente não altera o agendamento que existe. */
    @E("o agendamento existente deve continuar ativo, sem cancelamento registrado")
    public void existenteContinuaAtivo() {
        Appointment a = appointmentRepository.findById(idAgendamento).orElseThrow();
        assertThat(a.getStatus()).isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(a.getCancelledAt()).isNull();
        assertThat(appointmentRepository.count()).as("nenhum registro novo").isEqualTo(1);
    }

    // ---------------------------------------------------------------- apoio

    private void solicitar(String nome, String contato, LocalDate dia, String horario) {
        solicitar(nome, contato, servico().getId(), dia, horario);
    }

    private void solicitar(String nome, String contato, Long serviceId, LocalDate dia, String horario) {
        Map<String, Object> corpo = new HashMap<>();
        if (nome != null) {
            corpo.put("clientName", nome);
        }
        if (contato != null) {
            corpo.put("clientContact", contato);
        }
        corpo.put("serviceId", serviceId);
        corpo.put("startAt", LocalDateTime.of(dia, LocalTime.parse(horario)).toString());

        resposta = client.post().uri("/appointments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(corpo)
                .exchange()
                .expectBody(JSON)
                .returnResult();
    }

    private void cancelar() {
        cancelar(idAgendamento);
    }

    private void cancelar(long id) {
        resposta = client.patch().uri("/appointments/{id}/cancel", id)
                .exchange()
                .expectBody(JSON)
                .returnResult();
    }

    private Map<String, Object> corpo() {
        assertThat(resposta.getResponseBody()).as("corpo da resposta").isNotNull();
        return resposta.getResponseBody();
    }

    private Long idDaResposta() {
        return ((Number) corpo().get("id")).longValue();
    }

    /** O serviço criado pelo "Contexto" do cenário (o banco é limpo antes de cada cenário). */
    private Service servico() {
        List<Service> servicos = serviceRepository.findAll();
        assertThat(servicos).as("serviço do Contexto").hasSize(1);
        return servicos.get(0);
    }

    private List<Appointment> ativosNoDia(LocalDate dia) {
        return appointmentRepository.findAtivosQueSobrepoem(
                dia.atStartOfDay(), dia.plusDays(1).atStartOfDay(), AppointmentStatus.CANCELLED);
    }
}
