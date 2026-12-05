package com.agendafacil.error;

/** Decisão 2 -> OUTSIDE_BUSINESS_HOURS. */
public class OutsideBusinessHoursException extends ApiException {

    public OutsideBusinessHoursException() {
        super(ErrorCode.OUTSIDE_BUSINESS_HOURS);
    }

    public OutsideBusinessHoursException(String message) {
        super(ErrorCode.OUTSIDE_BUSINESS_HOURS, message);
    }
}
