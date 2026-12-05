package com.agendafacil.support;

import org.springframework.stereotype.Component;

import com.agendafacil.repository.AppointmentRepository;
import com.agendafacil.repository.ServiceRepository;

/** Rotina comum de limpeza: apaga agendamentos e depois serviços (ordem da chave estrangeira). */
@Component
public class LimpezaDoBanco {

    private final AppointmentRepository appointments;
    private final ServiceRepository services;

    public LimpezaDoBanco(AppointmentRepository appointments, ServiceRepository services) {
        this.appointments = appointments;
        this.services = services;
    }

    public void limpar() {
        appointments.deleteAllInBatch();
        services.deleteAllInBatch();
    }
}
