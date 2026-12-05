package com.agendafacil.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;

import com.agendafacil.error.ErrorResponse;
import com.agendafacil.support.IntegrationTestBase;

/**
 * Mapeamento das exceções do Spring nas rotas reais do M2 (docs/contrato.md):
 * nenhum erro de entrada pode devolver 500, e todo erro sai no formato {code, message}.
 */
class ConsultasErrosDeEntradaTest extends IntegrationTestBase {

    @ParameterizedTest(name = "[{index}] GET {0} -> {1} {2}")
    @DisplayName("Erros de entrada nas consultas")
    @CsvSource(delimiter = '|', textBlock = """
            /appointments/availability?date=2027-03-10                  | 400 | VALIDATION_ERROR | parâmetro serviceId ausente
            /appointments/availability?serviceId=1                      | 400 | VALIDATION_ERROR | parâmetro date ausente
            /appointments/availability                                  | 400 | VALIDATION_ERROR | os dois ausentes
            /appointments/availability?serviceId=1&date=10/03/2027      | 400 | VALIDATION_ERROR | data em formato inválido
            /appointments/availability?serviceId=1&date=2027-03-10T10:00| 400 | VALIDATION_ERROR | data com hora
            /appointments/availability?serviceId=1&date=2027-02-30      | 400 | VALIDATION_ERROR | data inexistente
            /appointments/availability?serviceId=1&date=                | 400 | VALIDATION_ERROR | data vazia
            /appointments/availability?serviceId=abc&date=2027-03-10    | 400 | VALIDATION_ERROR | serviceId não numérico
            /appointments/abc                                           | 400 | VALIDATION_ERROR | id não numérico
            /appointments/1.5                                           | 400 | VALIDATION_ERROR | id decimal
            /appointment                                                | 404 | ROUTE_NOT_FOUND  | rota inexistente
            /services/1                                                 | 404 | ROUTE_NOT_FOUND  | rota inexistente sob /services
            /appointments/1/detalhes                                    | 404 | ROUTE_NOT_FOUND  | sub-rota inexistente
            """)
    void errosDeEntrada(String uri, int status, String code, String caso) {
        var resultado = client.get().uri(uri).exchange()
                .expectBody(ErrorResponse.class).returnResult();

        assertThat(resultado.getStatus().value()).as(caso).isEqualTo(status);
        assertThat(resultado.getResponseBody()).as(caso).isNotNull();
        assertThat(resultado.getResponseBody().code()).as(caso).isEqualTo(code);
        assertThat(resultado.getResponseBody().message()).as(caso).isNotBlank();
    }

    @ParameterizedTest(name = "[{index}] {0} {1} -> 405")
    @DisplayName("Método não suportado nas rotas de consulta devolve 405 METHOD_NOT_ALLOWED")
    @CsvSource(delimiter = '|', textBlock = """
            PUT    | /services
            DELETE | /services
            DELETE | /appointments/1
            PUT    | /appointments/1
            POST   | /appointments/availability
            DELETE | /appointments/availability
            """)
    void metodoNaoSuportado(String metodo, String uri) {
        var resultado = client.method(HttpMethod.valueOf(metodo)).uri(uri).exchange()
                .expectBody(ErrorResponse.class).returnResult();

        assertThat(resultado.getStatus().value()).isEqualTo(405);
        assertThat(resultado.getResponseBody().code()).isEqualTo("METHOD_NOT_ALLOWED");
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @DisplayName("Mensagens de erro de parâmetro dizem qual parâmetro está errado")
    @CsvSource(delimiter = '|', textBlock = """
            /appointments/availability?date=2027-03-10              | Parâmetro obrigatório ausente: serviceId
            /appointments/availability?serviceId=1                  | Parâmetro obrigatório ausente: date
            /appointments/availability?serviceId=1&date=10/03/2027  | Valor inválido para 'date': 10/03/2027
            """)
    void mensagemIndicaOParametro(String uri, String mensagem) {
        ErrorResponse erro = client.get().uri(uri).exchange()
                .expectStatus().isBadRequest()
                .expectBody(ErrorResponse.class).returnResult().getResponseBody();

        assertThat(erro.message()).isEqualTo(mensagem);
    }
}
