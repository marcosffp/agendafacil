package com.agendafacil.error;

import io.swagger.v3.oas.annotations.media.Schema;

/** Formato único de erro: { "code": "...", "message": "..." }. Nunca inclui stack trace. */
@Schema(name = "Error", description = "Formato único de erro (docs/contrato.md)")
public record ErrorResponse(
        @Schema(example = "TIME_CONFLICT") String code,
        @Schema(example = "Horário não está disponível") String message) {

    public static ErrorResponse of(ErrorCode code, String message) {
        return new ErrorResponse(code.name(), message);
    }
}
