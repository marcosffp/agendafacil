package com.agendafacil.agenda;

import org.springframework.stereotype.Component;

import com.agendafacil.domain.Appointment;
import com.agendafacil.repository.AppointmentRepository;

/**
 * RN07: muda o agendamento de PENDING para CONFIRMED e força a escrita no banco ({@code saveAndFlush}).
 *
 * <p>É chamado por {@link CriacaoDeAgendamento} depois do {@code saveAndFlush} do PENDING, dentro da
 * mesma transação. Não tem {@code @Transactional} próprio: participa da transação de quem o chama.
 *
 * <p>Ponto de injeção do FI1 (exceção depois de gravar, antes de confirmar): por ser um componente da
 * própria aplicação, pode ser espionado com {@code @MockitoSpyBean}.
 */
@Component
public class ConfirmacaoDeAgendamento {

    private final AppointmentRepository appointments;

    public ConfirmacaoDeAgendamento(AppointmentRepository appointments) {
        this.appointments = appointments;
    }

    public Appointment confirmar(Appointment agendamento) {
        agendamento.confirmar();
        return appointments.saveAndFlush(agendamento);
    }
}
