package com.agendafacil.agenda;

import java.util.List;

import org.springframework.stereotype.Component;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.repository.AppointmentRepository;

/**
 * Busca os agendamentos ativos (status diferente de CANCELLED) que se sobrepõem a um período,
 * com a mesma regra de {@link Periodo#sobrepoe}: {@code inicio < fimExistente e fim > inicioExistente}.
 *
 * <p>Usado pela disponibilidade (RF05, M2) e pela criação de agendamentos (RF02, M3).
 * É o ponto de injeção do FI3 (timeout na consulta de conflitos), do FI4 (latência com a agenda
 * presa) e do FI5 (dado malformado): por ser um componente da
 * própria aplicação, pode ser espionado com {@code @MockitoSpyBean} sem depender do proxy
 * gerado pelo Spring Data.
 */
@Component
public class ConsultaDeConflitos {

    private final AppointmentRepository appointments;

    public ConsultaDeConflitos(AppointmentRepository appointments) {
        this.appointments = appointments;
    }

    /** Agendamentos ativos que se sobrepõem a {@code periodo}, ordenados pelo início. */
    public List<Appointment> ativosQueSobrepoem(Periodo periodo) {
        return appointments.findAtivosQueSobrepoem(periodo.inicio(), periodo.fim(), AppointmentStatus.CANCELLED);
    }
}
