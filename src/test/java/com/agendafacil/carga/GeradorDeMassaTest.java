package com.agendafacil.carga;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.domain.Service;
import com.agendafacil.support.IntegrationTestBase;
import com.agendafacil.support.MassaDeTeste;
import com.agendafacil.web.AvailabilityResponse;

/**
 * Gerador da massa do M7. Relógio fixo em 2027-03-01T09:00, então a massa de teste começa em 2027-03-02
 * (a de produção começa em 2027-03-01, com o relógio real).
 */
class GeradorDeMassaTest extends IntegrationTestBase {

    private static final LocalDate INICIO = LocalDate.of(2027, 3, 2);

    @Autowired
    private GeradorDeMassa gerador;

    @Autowired
    private MassaDeTeste massa;

    @Test
    @DisplayName("9 registros por dia: 8 CONFIRMED e 1 CANCELLED, sem PENDING; a proporção de 63 dias dá 567")
    void quantidades() {
        Service corte = massa.servico("Corte de cabelo", 60);

        GeradorDeMassa.Resumo resumo = gerador.gerar(INICIO, 3, corte.getId());

        assertThat(resumo.confirmados()).isEqualTo(24);
        assertThat(resumo.cancelados()).isEqualTo(3);
        assertThat(resumo.total()).isEqualTo(27);
        assertThat(appointmentRepository.count()).isEqualTo(27);
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.CONFIRMED)).isEqualTo(24);
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.CANCELLED)).isEqualTo(3);
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.PENDING)).isZero();
        assertThat(63 * (GeradorDeMassa.CONFIRMADOS.size() + 1)).as("massa do M7").isEqualTo(567);
    }

    @Test
    @DisplayName("Cada dia fica com 2 horários livres na disponibilidade: 12:00 (liberado pelo cancelamento) e 17:00")
    void disponibilidadeDeUmDiaDaMassa() {
        Service corte = massa.servico("Corte de cabelo", 60);
        gerador.gerar(INICIO, 2, corte.getId());

        for (LocalDate dia : List.of(INICIO, INICIO.plusDays(1))) {
            AvailabilityResponse resposta = client.get()
                    .uri("/appointments/availability?serviceId={s}&date={d}", corte.getId(), dia)
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(AvailabilityResponse.class).returnResult().getResponseBody();

            assertThat(resposta.slots()).extracting(s -> s.startAt().toLocalTime().toString())
                    .containsExactly("12:00", "17:00");
        }

        List<Appointment> cancelados = appointmentRepository.findAll().stream()
                .filter(a -> a.getStatus() == AppointmentStatus.CANCELLED).toList();
        assertThat(cancelados).allSatisfy(a -> {
            assertThat(a.getStartAt().toLocalTime()).isEqualTo(GeradorDeMassa.CANCELADO);
            assertThat(a.getCancelledAt()).isNotNull();
        });
    }
}
