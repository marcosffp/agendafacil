package com.agendafacil.agenda;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.error.AlreadyCancelledException;
import com.agendafacil.error.AppointmentNotFoundException;
import com.agendafacil.repository.AppointmentRepository;

/**
 * RF04 - cancelamento, numa única transação:
 *
 * <ol>
 *   <li>RN05: o agendamento existe (404 {@code APPOINTMENT_NOT_FOUND}) e não está cancelado
 *       (409 {@code ALREADY_CANCELLED});</li>
 *   <li>{@link AtualizacaoDeStatus} muda para CANCELLED, registra {@code cancelledAt} e faz {@code saveAndFlush};</li>
 *   <li>commit. RN06: a partir daí o horário deixa de contar como conflito.</li>
 * </ol>
 *
 * <p>Decisão 6: cancelar um agendamento cujo horário já passou é permitido.
 *
 * <p>A leitura usa bloqueio pessimista ({@code SELECT ... FOR UPDATE}): dois cancelamentos simultâneos do
 * mesmo agendamento são serializados pelo banco, e o segundo recebe 409 em vez de também receber 200.
 */
@Service
public class CancelamentoDeAgendamento {

    private final AppointmentRepository appointments;
    private final AtualizacaoDeStatus atualizacao;

    public CancelamentoDeAgendamento(AppointmentRepository appointments, AtualizacaoDeStatus atualizacao) {
        this.appointments = appointments;
        this.atualizacao = atualizacao;
    }

    @Transactional
    public Appointment cancelar(Long id) {
        Appointment agendamento = appointments.findParaAtualizarById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Agendamento " + id + " não encontrado"));

        if (agendamento.getStatus() == AppointmentStatus.CANCELLED) {
            throw new AlreadyCancelledException("Agendamento " + id + " já está cancelado");
        }

        return atualizacao.cancelar(agendamento);
    }
}
