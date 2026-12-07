package com.agendafacil.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import com.agendafacil.support.IntegrationTestBase;

/** Garante o formato {code, message} e o mapeamento das exceções do Spring (docs/contrato.md). */
class GlobalExceptionHandlerTest extends IntegrationTestBase {

    @Test
    void excecaoDeNegocioUsaSeuCodigo() {
        assertErro(get("/test-probe/conflict"), HttpStatus.CONFLICT, "TIME_CONFLICT", "Horário não está disponível");
    }

    @Test
    void beanValidationNoCorpoVira400() {
        ErrorResponse erro = postJson("/test-probe/body", "{\"startAt\":\"2027-03-10T10:00\"}", HttpStatus.BAD_REQUEST);

        assertThat(erro.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(erro.message()).contains("clientName");
    }

    @Test
    void jsonMalformadoVira400() {
        ErrorResponse erro = postJson("/test-probe/body", "{ isto não é json", HttpStatus.BAD_REQUEST);

        assertThat(erro.code()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void dataInvalidaNoCorpoVira400() {
        ErrorResponse erro = postJson("/test-probe/body",
                "{\"clientName\":\"Ana\",\"startAt\":\"10/03/2027 10:00\"}", HttpStatus.BAD_REQUEST);

        assertThat(erro.code()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void parametroAusenteVira400() {
        assertErro(get("/test-probe/param"), HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", null);
    }

    @Test
    void tipoErradoNoParametroVira400() {
        assertErro(get("/test-probe/param?when=amanha"), HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", null);
    }

    @Test
    void idNaoNumericoNoCaminhoVira400() {
        assertErro(get("/test-probe/path/abc"), HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", null);
    }

    @Test
    void rotaInexistenteVira404() {
        assertErro(get("/nao-existe"), HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", null);
    }

    @Test
    void metodoNaoSuportadoVira405() {
        ErrorResponse erro = client.delete().uri("/services")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.METHOD_NOT_ALLOWED)
                .expectBody(ErrorResponse.class).returnResult().getResponseBody();

        assertThat(erro.code()).isEqualTo("METHOD_NOT_ALLOWED");
    }

    @Test
    void contentTypeNaoSuportadoVira415() {
        ErrorResponse erro = client.post().uri("/test-probe/body")
                .contentType(MediaType.TEXT_PLAIN).body("texto")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .expectBody(ErrorResponse.class).returnResult().getResponseBody();

        assertThat(erro.code()).isEqualTo("UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void falhaDeBancoVira503() {
        assertErro(get("/test-probe/db-down"), HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", null);
        assertErro(get("/test-probe/db-timeout"), HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", null);
    }

    @Test
    void bancoForaDoArAoAbrirTransacaoVira503() {
        assertErro(get("/test-probe/db-no-transaction"), HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", null);
    }

    @Test
    void defeitoInesperadoVira500SemStackTrace() {
        String corpo = client.get().uri("/test-probe/bug")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody(String.class).returnResult().getResponseBody();

        assertThat(corpo).contains("\"code\":\"INTERNAL_ERROR\"")
                .doesNotContain("IllegalStateException")
                .doesNotContain("at com.agendafacil");
    }

    private Resposta get(String uri) {
        var result = client.get().uri(uri).exchange().expectBody(ErrorResponse.class).returnResult();
        return new Resposta(result.getStatus(), result.getResponseBody());
    }

    private ErrorResponse postJson(String uri, String json, HttpStatus esperado) {
        return client.post().uri(uri)
                .contentType(MediaType.APPLICATION_JSON).body(json)
                .exchange()
                .expectStatus().isEqualTo(esperado)
                .expectBody(ErrorResponse.class).returnResult().getResponseBody();
    }

    private static void assertErro(Resposta r, HttpStatus status, String code, String message) {
        assertThat(r.status().value()).isEqualTo(status.value());
        assertThat(r.body()).isNotNull();
        assertThat(r.body().code()).isEqualTo(code);
        assertThat(r.body().message()).isNotBlank();
        if (message != null) {
            assertThat(r.body().message()).isEqualTo(message);
        }
    }

    private record Resposta(org.springframework.http.HttpStatusCode status, ErrorResponse body) {
    }
}
