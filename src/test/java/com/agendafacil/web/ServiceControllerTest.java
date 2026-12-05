package com.agendafacil.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.agendafacil.support.IntegrationTestBase;
import com.agendafacil.support.MassaDeTeste;

/** RF01 - GET /services. */
class ServiceControllerTest extends IntegrationTestBase {

    @Autowired
    private MassaDeTeste massa;

    @Test
    @DisplayName("Sem serviços cadastrados devolve 200 com lista vazia")
    void listaVazia() {
        client.get().uri("/services").exchange()
                .expectStatus().isOk()
                .expectBody().json("[]");
    }

    @Test
    @DisplayName("Devolve todos os campos do contrato, ordenados pelo id, com preço em duas casas")
    void listaComTodosOsCampos() {
        var corte = massa.servico("Corte de cabelo", 60);
        var barba = massa.servico("Barba", 30);

        client.get().uri("/services").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].id").isEqualTo(corte.getId())
                .jsonPath("$[0].name").isEqualTo("Corte de cabelo")
                .jsonPath("$[0].description").isEqualTo("Descrição de Corte de cabelo")
                .jsonPath("$[0].price").isEqualTo(50.00)
                .jsonPath("$[0].durationMinutes").isEqualTo(60)
                .jsonPath("$[1].id").isEqualTo(barba.getId())
                .jsonPath("$[1].durationMinutes").isEqualTo(30);
    }

    @Test
    @DisplayName("Preço sai com duas casas decimais no JSON (50.00, não 50)")
    void precoComDuasCasas() {
        massa.servico("Corte de cabelo", 60);

        client.get().uri("/services").exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .value(corpo -> org.assertj.core.api.Assertions.assertThat(corpo).contains("\"price\":50.00"));
    }
}
