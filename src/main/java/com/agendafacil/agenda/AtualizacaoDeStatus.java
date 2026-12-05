package com.agendafacil.agenda;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Component;

import com.agendafacil.domain.Appointment;
import com.agendafacil.repository.AppointmentRepository;

/**
 * RF04: muda o status para CANCELLED, registra {@code cancelledAt} (pelo {@link Clock}) e força a
 * escrita no banco ({@code saveAndFlush}).
 *
 * <p>Não tem {@code @Transactional} próprio: participa da transação de {@link CancelamentoDeAgendamento}.
 *
 * <p>Ponto de injeção do FI2 (falha depois de atualizar o status): o spy executa o método real, confere
 * que o UPDATE já foi escrito na transação e só então lança a exceção, provando o rollback.
 */
@Component
public class AtualizacaoDeStatus {

    private final AppointmentRepository appointments;
    private final Clock clock;

    public AtualizacaoDeStatus(AppointmentRepository appointments, Clock clock) {
        this.appointments = appointments;
        this.clock = clock;
    }

    public Appointment cancelar(Appointment agendamento) {
        agendamento.cancelar(LocalDateTime.now(clock));
        return appointments.saveAndFlush(agendamento);
    }
}
