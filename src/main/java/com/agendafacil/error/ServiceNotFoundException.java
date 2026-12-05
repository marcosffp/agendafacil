package com.agendafacil.error;

/** RN02 -> SERVICE_NOT_FOUND. */
public class ServiceNotFoundException extends ApiException {

    public ServiceNotFoundException() {
        super(ErrorCode.SERVICE_NOT_FOUND);
    }

    public ServiceNotFoundException(String message) {
        super(ErrorCode.SERVICE_NOT_FOUND, message);
    }
}
