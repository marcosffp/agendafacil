package com.agendafacil.error;

/** Base das exceções de negócio. O tratador global converte em {code, message} com o HTTP do código. */
public class ApiException extends RuntimeException {

    private final ErrorCode code;

    public ApiException(ErrorCode code) {
        this(code, code.mensagemPadrao());
    }

    public ApiException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode getCode() {
        return code;
    }
}
