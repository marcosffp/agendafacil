package com.agendafacil.error;

/** RN05 -> APPOINTMENT_NOT_FOUND. */
public class AppointmentNotFoundException extends ApiException {

    public AppointmentNotFoundException() {
        super(ErrorCode.APPOINTMENT_NOT_FOUND);
    }

    public AppointmentNotFoundException(String message) {
        super(ErrorCode.APPOINTMENT_NOT_FOUND, message);
    }
}
