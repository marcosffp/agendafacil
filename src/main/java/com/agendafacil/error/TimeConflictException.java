package com.agendafacil.error;

/** RN04 -> TIME_CONFLICT. */
public class TimeConflictException extends ApiException {

    public TimeConflictException() {
        super(ErrorCode.TIME_CONFLICT);
    }

    public TimeConflictException(String message) {
        super(ErrorCode.TIME_CONFLICT, message);
    }
}
