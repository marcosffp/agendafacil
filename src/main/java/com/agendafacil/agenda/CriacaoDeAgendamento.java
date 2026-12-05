package com.agendafacil.agenda;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.error.OutsideBusinessHoursException;
import com.agendafacil.error.PastDateException;
import com.agendafacil.error.ServiceNotFoundException;
import com.agendafacil.error.TimeConflictException;
import com.agendafacil.repository.AppointmentRepository;
import com.agendafacil.repository.ServiceRepository;

/**
 * RF02 - criação de agendamento, numa única transação (RN07):
 *
 * <ol>
 *   <li>RN02: o serviço existe (404 {@code SERVICE_NOT_FOUND});</li>
 *   <li>RN03: o início não está no passado em relação ao {@link Clock} (400 {@code PAST_DATE});</li>
 *   <li>Decisão 2: começa às 08:00 ou depois e termina às 18:00 ou antes (400 {@code OUTSIDE_BUSINESS_HOURS});</li>
 *   <li>RN04: nenhum agendamento ativo se sobrepõe, via {@link ConsultaDeConflitos} (409 {@code TIME_CONFLICT});</li>
 *   <li>grava como PENDING com {@code saveAndFlush} (decisão 5: o INSERT chega ao banco antes da confirmação);</li>
 *   <li>{@link ConfirmacaoDeAgendamento} muda para CONFIRMED com {@code saveAndFlush};</li>
 *   <li>commit ao sair do método. Qualquer exceção desfaz tudo, e o PENDING nunca fica visível.</li>
 * </ol>
 *
 * <p>RN01 (nome e contato obrigatórios) é validada na entrada, pelo Bean Validation do corpo da requisição.
 *
 * <p>Não deve ser chamado direto pelo controller: a proteção contra concorrência (decisão 7) fica em
 * {@link ReservaDeHorario}, que chama este bean de fora para que a transação seja aplicada pelo proxy.
 */
@Service
public class CriacaoDeAgendamento {

    private final ServiceRepository services;
    private final AppointmentRepository appointments;
    private final ConsultaDeConflitos consultaDeConflitos;
    private final ConfirmacaoDeAgendamento confirmacao;
    private final Clock clock;

    public CriacaoDeAgendamento(ServiceRepository services, AppointmentRepository appointments,
                                ConsultaDeConflitos consultaDeConflitos, ConfirmacaoDeAgendamento confirmacao,
                                Clock clock) {
        this.services = services;
        this.appointments = appointments;
        this.consultaDeConflitos = consultaDeConflitos;
        this.confirmacao = confirmacao;
        this.clock = clock;
    }

    @Transactional
    public Appointment criar(NovoAgendamento novo) {
        com.agendafacil.domain.Service servico = services.findById(novo.serviceId())
                .orElseThrow(() -> new ServiceNotFoundException("Serviço " + novo.serviceId() + " não encontrado"));

        LocalDateTime agora = LocalDateTime.now(clock);
        if (novo.startAt().isBefore(agora)) {
            throw new PastDateException("Horário no passado: " + Formatacao.dataHora(novo.startAt()));
        }

        Periodo periodo = Periodo.de(novo.startAt(), servico.getDurationMinutes());
        if (!HorarioDeFuncionamento.dentro(periodo)) {
            throw new OutsideBusinessHoursException("Fora do horário de funcionamento (08:00 às 18:00): "
                    + Formatacao.dataHora(periodo.inicio()) + " a " + Formatacao.dataHora(periodo.fim()));
        }

        if (!consultaDeConflitos.ativosQueSobrepoem(periodo).isEmpty()) {
            throw new TimeConflictException();
        }

        Appointment pendente = appointments.saveAndFlush(new Appointment(
                novo.clientName().strip(), novo.clientContact().strip(), servico, novo.startAt(),
                AppointmentStatus.PENDING, agora));

        return confirmacao.confirmar(pendente);
    }
}
