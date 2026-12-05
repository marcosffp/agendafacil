package com.agendafacil.error;

import org.springframework.http.HttpStatus;

/** Códigos de erro do contrato (docs/contrato.md). */
public enum ErrorCode {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Requisição inválida"),
    PAST_DATE(HttpStatus.BAD_REQUEST, "Data ou horário no passado"),
    OUTSIDE_BUSINESS_HOURS(HttpStatus.BAD_REQUEST, "Fora do horário de funcionamento (08:00 às 18:00)"),
    SERVICE_NOT_FOUND(HttpStatus.NOT_FOUND, "Serviço não encontrado"),
    APPOINTMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "Agendamento não encontrado"),
    ROUTE_NOT_FOUND(HttpStatus.NOT_FOUND, "Rota não encontrada"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Método HTTP não suportado nesta rota"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Content-Type não suportado; use application/json"),
    TIME_CONFLICT(HttpStatus.CONFLICT, "Horário não está disponível"),
    ALREADY_CANCELLED(HttpStatus.CONFLICT, "Agendamento já está cancelado"),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Serviço temporariamente indisponível; tente novamente"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno inesperado");

    private final HttpStatus status;
    private final String mensagemPadrao;

    ErrorCode(HttpStatus status, String mensagemPadrao) {
        this.status = status;
        this.mensagemPadrao = mensagemPadrao;
    }

    public HttpStatus status() { return status; }
    public String mensagemPadrao() { return mensagemPadrao; }
}
