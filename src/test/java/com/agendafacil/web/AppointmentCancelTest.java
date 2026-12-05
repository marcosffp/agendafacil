package com.agendafacil.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.domain.Service;
import com.agendafacil.support.IntegrationTestBase;
import com.agendafacil.support.MassaDeTeste;

/** RF04 - PATCH /appointments/{id}/cancel, com RN05, RN06 e decisão 6. Relógio fixo: 2027-03-01T09:00. */
class AppointmentCancelTest extends IntegrationTestBase {

    private static final LocalDateTime DIA_10_AS_10 = LocalDateTime.of(2027, 3, 10, 10, 0);

    @Autowired
    private MassaDeTeste massa;

    private Service corte;

    @BeforeEach
    void criarServico() {
        corte = massa.servico("Corte de cabelo", 60);
    }

    @Test
    @DisplayName("Cancela com 200, status CANCELLED e cancelledAt do Clock; o banco é atualizado")
    void cancelaComSucesso() {
        Appointment a = massa.confirmado(corte, "Ana Souza", DIA_10_AS_10);

        client.patch().uri("/appointments/{id}/cancel", a.getId()).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(a.getId())
                .jsonPath("$.status").isEqualTo("CANCELLED")
                .jsonPath("$.cancelledAt").isEqualTo("2027-03-01T09:00")
                .jsonPath("$.startAt").isEqualTo("2027-03-10T10:00")
                .jsonPath("$.endAt").isEqualTo("2027-03-10T11:00");

        Appointment salvo = appointmentRepository.findById(a.getId()).orElseThrow();
        assertThat(salvo.getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(salvo.getCancelledAt()).isEqualTo(LocalDateTime.of(2027, 3, 1, 9, 0));
    }

    @Test
    @DisplayName("RN06: depois de cancelar, o horário volta à disponibilidade e aceita novo agendamento")
    void cancelarLiberaHorario() {
        String corpo = """
                {"clientName":"Ana","clientContact":"ana@email.com","serviceId":%d,"startAt":"2027-03-10T10:00"}"""
                .formatted(corte.getId());
        Long id = client.post().uri("/appointments").contentType(MediaType.APPLICATION_JSON).body(corpo).exchange()
                .expectStatus().isCreated()
                .returnResult(Map.class).getResponseBody().get("id") instanceof Number n ? n.longValue() : null;

        client.post().uri("/appointments").contentType(MediaType.APPLICATION_JSON).body(corpo).exchange()
                .expectStatus().isEqualTo(409);

        client.patch().uri("/appointments/{id}/cancel", id).exchange().expectStatus().isOk();

        client.get().uri("/appointments/availability?serviceId={s}&date=2027-03-10", corte.getId()).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.slots.length()").isEqualTo(19);

        client.post().uri("/appointments").contentType(MediaType.APPLICATION_JSON).body(corpo).exchange()
                .expectStatus().isCreated();
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.CANCELLED)).isEqualTo(1);
        assertThat(appointmentRepository.countByStatus(AppointmentStatus.CONFIRMED)).isEqualTo(1);
    }

    @Test
    @DisplayName("RN05: cancelar de novo devolve 409 ALREADY_CANCELLED e não muda cancelledAt")
    void cancelamentoRepetido() {
        Appointment a = massa.cancelado(corte, "Bruno", DIA_10_AS_10);
        LocalDateTime cancelledAtOriginal = appointmentRepository.findById(a.getId()).orElseThrow().getCancelledAt();

        client.patch().uri("/appointments/{id}/cancel", a.getId()).exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo("ALREADY_CANCELLED")
                .jsonPath("$.message").isEqualTo("Agendamento " + a.getId() + " já está cancelado");

        assertThat(appointmentRepository.findById(a.getId()).orElseThrow().getCancelledAt())
                .isEqualTo(cancelledAtOriginal);
    }

    @Test
    @DisplayName("RN05: agendamento inexistente devolve 404 APPOINTMENT_NOT_FOUND")
    void inexistente() {
        client.patch().uri("/appointments/999999/cancel").exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo("APPOINTMENT_NOT_FOUND")
                .jsonPath("$.message").isEqualTo("Agendamento 999999 não encontrado");
    }

    @Test
    @DisplayName("Id não numérico devolve 400 VALIDATION_ERROR")
    void idNaoNumerico() {
        client.patch().uri("/appointments/abc/cancel").exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.message").isEqualTo("Valor inválido para 'id': abc");
    }

    @Test
    @DisplayName("Decisão 6: cancelar um agendamento cujo horário já passou é permitido")
    void cancelaAgendamentoPassado() {
        Appointment a = massa.confirmado(corte, "Ana", LocalDateTime.of(2027, 2, 20, 10, 0));

        client.patch().uri("/appointments/{id}/cancel", a.getId()).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("CANCELLED");
    }

    @Test
    @DisplayName("Cancelar um agendamento não altera os outros")
    void naoAlteraOutros() {
        Appointment a = massa.confirmado(corte, "Ana", DIA_10_AS_10);
        Appointment b = massa.confirmado(corte, "Bruno", DIA_10_AS_10.plusHours(2));

        client.patch().uri("/appointments/{id}/cancel", a.getId()).exchange().expectStatus().isOk();

        assertThat(appointmentRepository.findById(b.getId()).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.CONFIRMED);
    }

    @Test
    @DisplayName("Método não suportado na rota de cancelamento: 405 METHOD_NOT_ALLOWED")
    void metodoNaoSuportado() {
        Appointment a = massa.confirmado(corte, "Ana", DIA_10_AS_10);

        client.get().uri("/appointments/{id}/cancel", a.getId()).exchange()
                .expectStatus().isEqualTo(405)
                .expectBody().jsonPath("$.code").isEqualTo("METHOD_NOT_ALLOWED");
    }
}
