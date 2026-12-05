package com.agendafacil.error;

/** RN01 / entrada inválida -> VALIDATION_ERROR. */
public class ValidationException extends ApiException {

    public ValidationException() {
        super(ErrorCode.VALIDATION_ERROR);
    }

    public ValidationException(String message) {
        super(ErrorCode.VALIDATION_ERROR, message);
    }
}
