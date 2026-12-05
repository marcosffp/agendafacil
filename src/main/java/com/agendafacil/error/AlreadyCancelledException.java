package com.agendafacil.error;

/** RN05 -> ALREADY_CANCELLED. */
public class AlreadyCancelledException extends ApiException {

    public AlreadyCancelledException() {
        super(ErrorCode.ALREADY_CANCELLED);
    }

    public AlreadyCancelledException(String message) {
        super(ErrorCode.ALREADY_CANCELLED, message);
    }
}
