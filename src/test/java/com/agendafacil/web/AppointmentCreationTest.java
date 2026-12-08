package com.agendafacil.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.domain.Service;
import com.agendafacil.support.IntegrationTestBase;
import com.agendafacil.support.MassaDeTeste;

/**
 * RF02 - POST /appointments, com RN01 a RN04 e RN07. Relógio fixo: 2027-03-01T09:00.
 * Cada erro confere status, código, mensagem e que nada foi gravado.
 */
class AppointmentCreationTest extends IntegrationTestBase {

    private static final LocalDateTime DIA_10_AS_10 = LocalDateTime.of(2027, 3, 10, 10, 0);

    @Autowired
    private MassaDeTeste massa;

    private Service corte;

    @BeforeEach
    void criarServico() {
        corte = massa.servico("Corte de cabelo", 60);
    }

    private RestTestClient.ResponseSpec post(Object corpo) {
        return client.post().uri("/appointments").contentType(MediaType.APPLICATION_JSON).body(corpo).exchange();
    }

    private Map<String, Object> corpo(String inicio) {
        return Map.of("clientName", "Ana Souza", "clientContact", "ana@email.com",
                "serviceId", corte.getId(), "startAt", inicio);
    }

    // ---- Sucesso (RN07) ----

    @Test
    @DisplayName("Cria com 201, status CONFIRMED, endAt calculado, createdAt do Clock e cabeçalho Location")
    void criaComSucesso() {
        var resultado = post(corpo("2027-03-10T10:00"))
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").isNotEmpty()
                .jsonPath("$.clientName").isEqualTo("Ana Souza")
                .jsonPath("$.clientContact").isEqualTo("ana@email.com")
                .jsonPath("$.serviceId").isEqualTo(corte.getId())
                .jsonPath("$.startAt").isEqualTo("2027-03-10T10:00")
                .jsonPath("$.endAt").isEqualTo("2027-03-10T11:00")
                .jsonPath("$.status").isEqualTo("CONFIRMED")
                .jsonPath("$.createdAt").isEqualTo("2027-03-01T09:00")
                .jsonPath("$.cancelledAt").isEmpty()
                .returnResult();

        var salvo = appointmentRepository.findAll();
        assertThat(salvo).hasSize(1);
        assertThat(salvo.get(0).getStatus()).isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(resultado.getResponseHeaders().getLocation())
                .isNotNull()
                .satisfies(uri -> assertThat(uri.getPath()).isEqualTo("/appointments/" + salvo.get(0).getId()));
    }

    @Test
    @DisplayName("O Location aponta para o agendamento criado (GET devolve o mesmo)")
    void locationConsultavel() {
        var location = post(corpo("2027-03-10T10:00")).expectStatus().isCreated()
                .returnResult().getResponseHeaders().getLocation();

        client.get().uri(location.getPath()).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.startAt").isEqualTo("2027-03-10T10:00")
                .jsonPath("$.status").isEqualTo("CONFIRMED");
    }

    @Test
    @DisplayName("RN07: nenhum agendamento fica PENDING depois do commit")
    void nenhumPendenteVisivel() {
        post(corpo("2027-03-10T10:00")).expectStatus().isCreated();
        post(corpo("2027-03-10T14:00")).expectStatus().isCreated();

        assertThat(appointmentRepository.countByStatus(AppointmentStatus.PENDING)).isZero();
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.CONFIRMED)).isEqualTo(2);
    }

    @Test
    @DisplayName("Nome e contato são gravados sem espaços nas pontas")
    void removeEspacosDasPontas() {
        post(Map.of("clientName", "  Ana Souza ", "clientContact", " ana@email.com ",
                "serviceId", corte.getId(), "startAt", "2027-03-10T10:00"))
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.clientName").isEqualTo("Ana Souza")
                .jsonPath("$.clientContact").isEqualTo("ana@email.com");
    }

    @Test
    @DisplayName("Depois de criar, o horário some da disponibilidade")
    void ocupaDisponibilidade() {
        post(corpo("2027-03-10T10:00")).expectStatus().isCreated();

        client.get().uri("/appointments/availability?serviceId={s}&date=2027-03-10", corte.getId()).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.slots.length()").isEqualTo(16)
                .jsonPath("$.slots[?(@.startAt == '2027-03-10T10:00')]").doesNotExist();
    }

    // ---- Decisão 2: limites do horário de funcionamento ----

    @ParameterizedTest(name = "início {0} (60 min) é aceito")
    @CsvSource({"2027-03-10T08:00", "2027-03-10T17:00"})
    @DisplayName("Primeiro e último horários do dia são aceitos")
    void limitesDoDiaAceitos(String inicio) {
        post(corpo(inicio)).expectStatus().isCreated();
    }

    @ParameterizedTest(name = "início {0} (60 min) é rejeitado")
    @CsvSource({"2027-03-10T07:30", "2027-03-10T17:30", "2027-03-10T23:30", "2027-03-10T00:00"})
    @DisplayName("Antes das 08:00 ou terminando depois das 18:00: 400 OUTSIDE_BUSINESS_HOURS")
    void foraDoHorario(String inicio) {
        post(corpo(inicio))
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("OUTSIDE_BUSINESS_HOURS")
                .jsonPath("$.message").value(m -> assertThat((String) m).startsWith("Fora do horário de funcionamento"));
        assertThat(appointmentRepository.count()).isZero();
    }

    // ---- RN03: passado ----

    @Test
    @DisplayName("RN03: horário no passado devolve 400 PAST_DATE")
    void horarioPassado() {
        post(corpo("2027-02-28T10:00"))
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("PAST_DATE")
                .jsonPath("$.message").isEqualTo("Horário no passado: 2027-02-28T10:00");
        assertThat(appointmentRepository.count()).isZero();
    }

    @Test
    @DisplayName("RN03: hoje, antes do 'agora' do Clock (08:30 < 09:00), é passado; exatamente 09:00 é aceito")
    void hojeAntesEDepoisDoAgora() {
        post(corpo("2027-03-01T08:30")).expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("PAST_DATE");
        post(corpo("2027-03-01T09:00")).expectStatus().isCreated();
    }

    // ---- RN02: serviço ----

    @Test
    @DisplayName("RN02: serviço inexistente devolve 404 SERVICE_NOT_FOUND")
    void servicoInexistente() {
        post(Map.of("clientName", "Ana", "clientContact", "ana@email.com", "serviceId", 999999,
                "startAt", "2027-03-10T10:00"))
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo("SERVICE_NOT_FOUND")
                .jsonPath("$.message").isEqualTo("Serviço 999999 não encontrado");
        assertThat(appointmentRepository.count()).isZero();
    }

    // ---- RN04: conflito ----

    @ParameterizedTest(name = "existente 10:00-11:00, novo às {0}: 409")
    @CsvSource({"2027-03-10T10:00", "2027-03-10T10:30", "2027-03-10T09:30"})
    @DisplayName("RN04: sobreposição exata, parcial depois e parcial antes devolve 409 TIME_CONFLICT")
    void conflito(String inicio) {
        massa.confirmado(corte, "Bruno", DIA_10_AS_10);

        post(corpo(inicio))
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo("TIME_CONFLICT")
                .jsonPath("$.message").isEqualTo("Horário não está disponível");
        assertThat(appointmentRepository.countByStatusNot(AppointmentStatus.CANCELLED)).isEqualTo(1);
    }

    @Test
    @DisplayName("RN04: novo agendamento que engloba um existente também conflita")
    void englobaExistente() {
        Service coloracao = massa.servico("Coloração", 120);
        massa.confirmado(corte, "Bruno", DIA_10_AS_10.plusMinutes(30));

        post(Map.of("clientName", "Ana", "clientContact", "ana@email.com", "serviceId", coloracao.getId(),
                "startAt", "2027-03-10T10:00"))
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("TIME_CONFLICT");
    }

    @Test
    @DisplayName("Decisão 3: encostar no fim (11:00) ou no início (09:00) de outro não é conflito")
    void encostarNaoEConflito() {
        massa.confirmado(corte, "Bruno", DIA_10_AS_10);

        post(corpo("2027-03-10T11:00")).expectStatus().isCreated();
        post(corpo("2027-03-10T09:00")).expectStatus().isCreated();
        assertThat(appointmentRepository.countByStatusNot(AppointmentStatus.CANCELLED)).isEqualTo(3);
    }

    @Test
    @DisplayName("Decisão 1: agenda única, um agendamento de outro serviço também ocupa o horário")
    void outroServicoConflita() {
        Service barba = massa.servico("Barba", 30);
        massa.confirmado(barba, "Bruno", DIA_10_AS_10.plusMinutes(15));

        post(corpo("2027-03-10T10:00"))
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("TIME_CONFLICT");
    }

    @Test
    @DisplayName("RN06: agendamento cancelado no mesmo horário não impede a criação")
    void canceladoNaoConflita() {
        massa.cancelado(corte, "Bruno", DIA_10_AS_10);

        post(corpo("2027-03-10T10:00")).expectStatus().isCreated();
        assertThat(appointmentRepository.count()).isEqualTo(2);
    }

    // ---- RN01 e entrada inválida: 400 VALIDATION_ERROR, nunca 500 ----

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "sem clientName        | {\"clientContact\":\"a@b.com\",\"serviceId\":1,\"startAt\":\"2027-03-10T10:00\"}                       | clientName: é obrigatório",
            "clientName em branco  | {\"clientName\":\"   \",\"clientContact\":\"a@b.com\",\"serviceId\":1,\"startAt\":\"2027-03-10T10:00\"} | clientName: é obrigatório",
            "sem clientContact     | {\"clientName\":\"Ana\",\"serviceId\":1,\"startAt\":\"2027-03-10T10:00\"}                            | clientContact: é obrigatório",
            "clientContact vazio   | {\"clientName\":\"Ana\",\"clientContact\":\"\",\"serviceId\":1,\"startAt\":\"2027-03-10T10:00\"}       | clientContact: é obrigatório",
            "sem serviceId         | {\"clientName\":\"Ana\",\"clientContact\":\"a@b.com\",\"startAt\":\"2027-03-10T10:00\"}               | serviceId: é obrigatório",
            "sem startAt           | {\"clientName\":\"Ana\",\"clientContact\":\"a@b.com\",\"serviceId\":1}                                | startAt: é obrigatório",
            "corpo vazio           | {}                                                                                                     | clientContact: é obrigatório; clientName: é obrigatório; serviceId: é obrigatório; startAt: é obrigatório"
    })
    @DisplayName("RN01 e campos obrigatórios: 400 VALIDATION_ERROR com o campo na mensagem")
    void camposObrigatorios(String caso, String json, String mensagem) {
        client.post().uri("/appointments").contentType(MediaType.APPLICATION_JSON).body(json).exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.message").isEqualTo(mensagem);
        assertThat(appointmentRepository.count()).isZero();
    }

    @Test
    @DisplayName("Nome com mais de 120 caracteres: 400 VALIDATION_ERROR (não chega ao banco como 503)")
    void nomeLongoDemais() {
        post(Map.of("clientName", "A".repeat(121), "clientContact", "ana@email.com",
                "serviceId", corte.getId(), "startAt", "2027-03-10T10:00"))
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.message").isEqualTo("clientName: deve ter no máximo 120 caracteres");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "JSON malformado          | {\"clientName\":\"Ana\",",
            "data em formato inválido | {\"clientName\":\"Ana\",\"clientContact\":\"a@b.com\",\"serviceId\":1,\"startAt\":\"10/03/2027 10:00\"}",
            "data com segundos        | {\"clientName\":\"Ana\",\"clientContact\":\"a@b.com\",\"serviceId\":1,\"startAt\":\"2027-03-10T10:00:00\"}",
            "serviceId não numérico   | {\"clientName\":\"Ana\",\"clientContact\":\"a@b.com\",\"serviceId\":\"abc\",\"startAt\":\"2027-03-10T10:00\"}"
    })
    @DisplayName("Corpo ilegível ou com tipo errado: 400 VALIDATION_ERROR")
    void corpoIlegivel(String caso, String json) {
        client.post().uri("/appointments").contentType(MediaType.APPLICATION_JSON).body(json).exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_ERROR");
        assertThat(appointmentRepository.count()).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "29 de fevereiro em ano não bissexto | 2027-02-29T10:00",
            "31 de abril                         | 2027-04-31T10:00",
            "hora 24:00                          | 2027-03-10T24:00",
            "ano fora do intervalo               | +999999999-12-31T10:00"
    })
    @DisplayName("Data ou hora inexistente: 400 VALIDATION_ERROR, sem ajustar para outro dia e sem gravar")
    void dataInexistente(String caso, String inicio) {
        post(corpo(inicio))
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_ERROR");
        assertThat(appointmentRepository.count()).isZero();
    }

    @Test
    @DisplayName("29 de fevereiro em ano bissexto continua aceito (a validação estrita não rejeita data válida)")
    void vinteENoveDeFevereiroEmAnoBissexto() {
        post(corpo("2028-02-29T10:00"))
                .expectStatus().isCreated()
                .expectBody().jsonPath("$.startAt").isEqualTo("2028-02-29T10:00");
    }

    @Test
    @DisplayName("serviceId decimal: 400 VALIDATION_ERROR (não é arredondado para outro serviço)")
    void serviceIdDecimal() {
        client.post().uri("/appointments").contentType(MediaType.APPLICATION_JSON)
                .body("{\"clientName\":\"Ana\",\"clientContact\":\"a@b.com\",\"serviceId\":"
                        + corte.getId() + ".7,\"startAt\":\"2027-03-10T10:00\"}")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_ERROR");
        assertThat(appointmentRepository.count()).isZero();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "nome só com espaço não separável (U+00A0)    | clientName    | 00A0",
            "nome só com espaço de largura zero (U+200B)  | clientName    | 200B",
            "contato só com espaço não separável (U+00A0) | clientContact | 00A0 00A0"
    })
    @DisplayName("RN01: nome ou contato só com caracteres invisíveis: 400 VALIDATION_ERROR")
    void soCaracteresInvisiveis(String caso, String campo, String codigos) {
        StringBuilder valor = new StringBuilder();
        for (String codigo : codigos.split(" ")) {
            valor.appendCodePoint(Integer.parseInt(codigo, 16));
        }
        var corpo = new java.util.HashMap<>(corpo("2027-03-10T10:00"));
        corpo.put(campo, valor.toString());
        post(corpo)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.message").isEqualTo(campo + ": deve conter letras ou números");
        assertThat(appointmentRepository.count()).isZero();
    }

    @Test
    @DisplayName("Sem corpo: 400 VALIDATION_ERROR")
    void semCorpo() {
        client.post().uri("/appointments").contentType(MediaType.APPLICATION_JSON).exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_ERROR");
    }

    @Test
    @DisplayName("Content-Type text/plain: 415 UNSUPPORTED_MEDIA_TYPE (nunca 500)")
    void contentTypeErrado() {
        client.post().uri("/appointments").contentType(MediaType.TEXT_PLAIN).body("oi").exchange()
                .expectStatus().isEqualTo(415)
                .expectBody().jsonPath("$.code").isEqualTo("UNSUPPORTED_MEDIA_TYPE");
    }
}
