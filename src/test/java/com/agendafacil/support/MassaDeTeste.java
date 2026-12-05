package com.agendafacil.support;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.domain.Service;
import com.agendafacil.repository.AppointmentRepository;
import com.agendafacil.repository.ServiceRepository;

/**
 * Cria dados direto pelos repositórios, sem passar pelas rotas.
 * Serve para montar cenários das consultas (M2) antes de existir POST/PATCH (M3),
 * inclusive agendamentos já cancelados.
 */
@Component
public class MassaDeTeste {

    private final ServiceRepository services;
    private final AppointmentRepository appointments;
    private final Clock clock;

    public MassaDeTeste(ServiceRepository services, AppointmentRepository appointments, Clock clock) {
        this.services = services;
        this.appointments = appointments;
        this.clock = clock;
    }

    public Service servico(String nome, int duracaoMinutos) {
        return services.save(new Service(nome, "Descrição de " + nome, new BigDecimal("50.00"), duracaoMinutos));
    }

    public Appointment confirmado(Service servico, String cliente, LocalDateTime inicio) {
        return appointments.save(new Appointment(cliente, cliente.toLowerCase().replace(' ', '.') + "@email.com",
                servico, inicio, AppointmentStatus.CONFIRMED, LocalDateTime.now(clock)));
    }

    public Appointment cancelado(Service servico, String cliente, LocalDateTime inicio) {
        Appointment a = new Appointment(cliente, cliente.toLowerCase().replace(' ', '.') + "@email.com",
                servico, inicio, AppointmentStatus.CONFIRMED, LocalDateTime.now(clock));
        a.cancelar(LocalDateTime.now(clock));
        return appointments.save(a);
    }
}
