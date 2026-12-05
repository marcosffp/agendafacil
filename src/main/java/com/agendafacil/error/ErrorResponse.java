package com.agendafacil.error;

/** Formato único de erro: { "code": "...", "message": "..." }. Nunca inclui stack trace. */
public record ErrorResponse(String code, String message) {

    public static ErrorResponse of(ErrorCode code, String message) {
        return new ErrorResponse(code.name(), message);
    }
}
