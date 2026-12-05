package com.agendafacil.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.agendafacil.domain.Service;
import com.agendafacil.support.IntegrationTestBase;
import com.agendafacil.support.MassaDeTeste;

/**
 * RF05 - GET /appointments/availability. Relógio fixo: 2027-03-01T09:00 (hoje = 2027-03-01).
 * Cancelados são inseridos direto pelo repositório (o PATCH só existe no M3).
 */
class AvailabilityTest extends IntegrationTestBase {

    private static final LocalDate DIA = LocalDate.of(2027, 3, 10);

    @Autowired
    private MassaDeTeste massa;

    private Service corte;

    @BeforeEach
    void criarServico() {
        corte = massa.servico("Corte de cabelo", 60);
    }

    @Test
    @DisplayName("Dia sem agendamentos: 19 horários de 60 min, de 08:00 a 17:00, no formato do contrato")
    void diaLivre() {
        client.get().uri("/appointments/availability?serviceId={s}&date=2027-03-10", corte.getId()).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.serviceId").isEqualTo(corte.getId())
                .jsonPath("$.date").isEqualTo("2027-03-10")
                .jsonPath("$.durationMinutes").isEqualTo(60)
                .jsonPath("$.slots.length()").isEqualTo(19)
                .jsonPath("$.slots[0].startAt").isEqualTo("2027-03-10T08:00")
                .jsonPath("$.slots[0].endAt").isEqualTo("2027-03-10T09:00")
                .jsonPath("$.slots[18].startAt").isEqualTo("2027-03-10T17:00")
                .jsonPath("$.slots[18].endAt").isEqualTo("2027-03-10T18:00");
    }

    @Test
    @DisplayName("Agendamento ativo às 10:00 tira 09:30, 10:00 e 10:30; 09:00 e 11:00 encostam e continuam livres")
    void ativoOcupaHorario() {
        massa.confirmado(corte, "Ana", DIA.atTime(10, 0));

        List<String> inicios = inicios(corte, DIA);

        assertThat(inicios).doesNotContain("10:00", "10:30", "09:30").contains("09:00", "11:00").hasSize(16);
    }

    @Test
    @DisplayName("RN06: agendamento cancelado não ocupa horário")
    void canceladoNaoOcupa() {
        massa.cancelado(corte, "Bruno", DIA.atTime(10, 0));

        assertThat(inicios(corte, DIA)).contains("09:30", "10:00", "10:30").hasSize(19);
    }

    @Test
    @DisplayName("Cancelado e ativo no mesmo horário: só o ativo conta")
    void canceladoEAtivoNoMesmoHorario() {
        massa.cancelado(corte, "Bruno", DIA.atTime(10, 0));
        massa.confirmado(corte, "Ana", DIA.atTime(10, 0));

        assertThat(inicios(corte, DIA)).doesNotContain("10:00").hasSize(16);
    }

    @Test
    @DisplayName("Agenda única (decisão 1): agendamento de outro serviço também ocupa o horário")
    void outroServicoOcupa() {
        Service barba = massa.servico("Barba", 30);
        massa.confirmado(barba, "Caio", DIA.atTime(14, 0));

        assertThat(inicios(corte, DIA)).doesNotContain("13:30", "14:00").contains("13:00", "14:30");
    }

    @Test
    @DisplayName("Agendamentos de outros dias não afetam a data consultada")
    void outroDiaNaoAfeta() {
        massa.confirmado(corte, "Ana", DIA.minusDays(1).atTime(10, 0));
        massa.confirmado(corte, "Ana", DIA.plusDays(1).atTime(8, 0));

        assertThat(inicios(corte, DIA)).hasSize(19);
    }

    @Test
    @DisplayName("Duração do serviço muda a grade: 120 min termina em 16:00 e respeita os ocupados")
    void duracaoDoServico() {
        Service coloracao = massa.servico("Coloração", 120);
        massa.confirmado(corte, "Ana", DIA.atTime(12, 0));

        List<String> inicios = inicios(coloracao, DIA);

        assertThat(inicios.getLast()).isEqualTo("16:00");
        assertThat(inicios).doesNotContain("10:30", "11:00", "11:30", "12:00", "12:30").contains("10:00", "13:00");
    }

    @Test
    @DisplayName("Hoje (agora = 09:00): só aparecem horários a partir das 09:00")
    void hojeSoAPartirDoAgora() {
        List<String> inicios = inicios(corte, LocalDate.of(2027, 3, 1));

        assertThat(inicios.getFirst()).isEqualTo("09:00");
        assertThat(inicios).doesNotContain("08:00", "08:30").hasSize(17);
    }

    @Test
    @DisplayName("Dia todo ocupado devolve 200 com lista vazia")
    void diaCheio() {
        for (int h = 8; h < 18; h++) {
            massa.confirmado(corte, "Cliente " + h, DIA.atTime(h, 0));
        }

        client.get().uri("/appointments/availability?serviceId={s}&date=2027-03-10", corte.getId()).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.slots").isEmpty();
    }

    @Test
    @DisplayName("Consulta não grava nada (GET é somente leitura)")
    void naoGrava() {
        massa.confirmado(corte, "Ana", DIA.atTime(10, 0));
        long antes = appointmentRepository.count();

        inicios(corte, DIA);

        assertThat(appointmentRepository.count()).isEqualTo(antes);
    }

    // ---- Erros ----

    @Test
    @DisplayName("Data passada devolve 400 PAST_DATE")
    void dataPassada() {
        client.get().uri("/appointments/availability?serviceId={s}&date=2027-02-28", corte.getId()).exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("PAST_DATE")
                .jsonPath("$.message").isEqualTo("Data no passado: 2027-02-28");
    }

    @Test
    @DisplayName("Serviço inexistente devolve 404 SERVICE_NOT_FOUND")
    void servicoInexistente() {
        client.get().uri("/appointments/availability?serviceId=999999&date=2027-03-10").exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo("SERVICE_NOT_FOUND")
                .jsonPath("$.message").isEqualTo("Serviço 999999 não encontrado");
    }

    @Test
    @DisplayName("Serviço inexistente tem prioridade sobre data passada (404 antes de 400)")
    void servicoInexistenteComDataPassada() {
        client.get().uri("/appointments/availability?serviceId=999999&date=2027-02-28").exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.code").isEqualTo("SERVICE_NOT_FOUND");
    }

    @SuppressWarnings("unchecked")
    private List<String> inicios(Service servico, LocalDate data) {
        Map<String, Object> corpo = client.get()
                .uri("/appointments/availability?serviceId={s}&date={d}", servico.getId(), data)
                .exchange()
                .expectStatus().isOk()
                .expectBody(Map.class).returnResult().getResponseBody();
        return ((List<Map<String, String>>) corpo.get("slots")).stream()
                .map(s -> LocalDateTime.parse(s.get("startAt")).toLocalTime().toString())
                .toList();
    }
}
