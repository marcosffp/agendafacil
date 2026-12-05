package com.agendafacil.web;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

import com.agendafacil.domain.Service;
import com.agendafacil.support.IntegrationTestBase;
import com.agendafacil.support.MassaDeTeste;

/** RF03 - GET /appointments e GET /appointments/{id}. Relógio fixo: 2027-03-01T09:00. */
class AppointmentQueryTest extends IntegrationTestBase {

    private static final LocalDateTime DIA_10_AS_10 = LocalDateTime.of(2027, 3, 10, 10, 0);

    @Autowired
    private MassaDeTeste massa;

    private Service corte;

    @BeforeEach
    void criarServico() {
        corte = massa.servico("Corte de cabelo", 60);
    }

    @Test
    @DisplayName("GET /appointments sem agendamentos devolve 200 com lista vazia")
    void listaVazia() {
        client.get().uri("/appointments").exchange()
                .expectStatus().isOk()
                .expectBody().json("[]");
    }

    @Test
    @DisplayName("GET /appointments lista todos, inclusive cancelados, ordenados por startAt")
    void listaTodosOrdenados() {
        massa.confirmado(corte, "Carla", DIA_10_AS_10.plusDays(1));
        massa.cancelado(corte, "Bruno", DIA_10_AS_10.withHour(14));
        massa.confirmado(corte, "Ana", DIA_10_AS_10);

        client.get().uri("/appointments").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(3)
                .jsonPath("$[0].clientName").isEqualTo("Ana")
                .jsonPath("$[0].status").isEqualTo("CONFIRMED")
                .jsonPath("$[1].clientName").isEqualTo("Bruno")
                .jsonPath("$[1].status").isEqualTo("CANCELLED")
                .jsonPath("$[2].clientName").isEqualTo("Carla");
    }

    @Test
    @DisplayName("GET /appointments/{id} devolve todos os campos, datas sem segundos")
    void buscaPorIdComTodosOsCampos() {
        var a = massa.confirmado(corte, "Ana Souza", DIA_10_AS_10);

        client.get().uri("/appointments/{id}", a.getId()).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(a.getId())
                .jsonPath("$.clientName").isEqualTo("Ana Souza")
                .jsonPath("$.clientContact").isEqualTo("ana.souza@email.com")
                .jsonPath("$.serviceId").isEqualTo(corte.getId())
                .jsonPath("$.startAt").isEqualTo("2027-03-10T10:00")
                .jsonPath("$.endAt").isEqualTo("2027-03-10T11:00")
                .jsonPath("$.status").isEqualTo("CONFIRMED")
                .jsonPath("$.createdAt").isEqualTo("2027-03-01T09:00")
                .jsonPath("$.cancelledAt").isEmpty();
    }

    @Test
    @DisplayName("Agendamento cancelado mostra status CANCELLED e cancelledAt")
    void buscaCancelado() {
        var a = massa.cancelado(corte, "Bruno", DIA_10_AS_10);

        client.get().uri("/appointments/{id}", a.getId()).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("CANCELLED")
                .jsonPath("$.cancelledAt").isEqualTo("2027-03-01T09:00");
    }

    @Test
    @DisplayName("Id inexistente devolve 404 APPOINTMENT_NOT_FOUND")
    void idInexistente() {
        client.get().uri("/appointments/999999").exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo("APPOINTMENT_NOT_FOUND")
                .jsonPath("$.message").isEqualTo("Agendamento 999999 não encontrado");
    }

    @Test
    @DisplayName("Id não numérico devolve 400 VALIDATION_ERROR (nunca 500)")
    void idNaoNumerico() {
        client.get().uri("/appointments/abc").exchange()
                .expectStatus().isEqualTo(HttpStatus.BAD_REQUEST)
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_ERROR")
                .jsonPath("$.message").isEqualTo("Valor inválido para 'id': abc");
    }

    @Test
    @DisplayName("Id maior que Long devolve 400 VALIDATION_ERROR")
    void idEstouraLong() {
        client.get().uri("/appointments/99999999999999999999").exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("VALIDATION_ERROR");
    }
}
