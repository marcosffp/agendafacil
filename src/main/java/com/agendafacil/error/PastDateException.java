package com.agendafacil.error;

/** RN03 -> PAST_DATE. */
public class PastDateException extends ApiException {

    public PastDateException() {
        super(ErrorCode.PAST_DATE);
    }

    public PastDateException(String message) {
        super(ErrorCode.PAST_DATE, message);
    }
}
