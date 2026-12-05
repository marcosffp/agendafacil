package com.agendafacil.agenda;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.agendafacil.domain.Appointment;
import com.agendafacil.error.AppointmentNotFoundException;
import com.agendafacil.error.PastDateException;
import com.agendafacil.error.ServiceNotFoundException;
import com.agendafacil.repository.AppointmentRepository;
import com.agendafacil.repository.ServiceRepository;

/** Consultas somente leitura: RF03 (agendamentos) e RF05 (disponibilidade). */
@Service
@Transactional(readOnly = true)
public class ConsultaDeAgendamentos {

    private static final Sort ORDEM = Sort.by("startAt", "id");

    private final AppointmentRepository appointments;
    private final ServiceRepository services;
    private final ConsultaDeConflitos consultaDeConflitos;
    private final Clock clock;

    public ConsultaDeAgendamentos(AppointmentRepository appointments, ServiceRepository services,
                                  ConsultaDeConflitos consultaDeConflitos, Clock clock) {
        this.appointments = appointments;
        this.services = services;
        this.consultaDeConflitos = consultaDeConflitos;
        this.clock = clock;
    }

    /** RF03: todos os agendamentos (inclusive cancelados), do mais cedo para o mais tarde. */
    public List<Appointment> listar() {
        return appointments.findAll(ORDEM);
    }

    /** RF03: um agendamento pelo id. */
    public Appointment buscar(Long id) {
        return appointments.findById(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Agendamento " + id + " não encontrado"));
    }

    /**
     * RF05: horários livres de um serviço numa data.
     *
     * <p>Ordem das verificações: serviço existe (RN02, 404) → data não é passada (RN03, 400) →
     * uma única consulta dos ativos do dia via {@link ConsultaDeConflitos} → cálculo em memória.
     * Se a consulta de conflitos falhar, a exceção sobe e nenhum horário é informado como livre.
     */
    public Disponibilidade disponibilidade(Long serviceId, LocalDate data) {
        com.agendafacil.domain.Service servico = services.findById(serviceId)
                .orElseThrow(() -> new ServiceNotFoundException("Serviço " + serviceId + " não encontrado"));

        LocalDateTime agora = LocalDateTime.now(clock);
        if (data.isBefore(agora.toLocalDate())) {
            throw new PastDateException("Data no passado: " + data);
        }

        List<Periodo> ocupados = consultaDeConflitos.ativosQueSobrepoem(GradeDeHorarios.expediente(data)).stream()
                .map(Appointment::getPeriodo)
                .toList();

        List<Periodo> livres = GradeDeHorarios.livres(data, servico.getDurationMinutes(), ocupados, agora);
        return new Disponibilidade(servico.getId(), data, servico.getDurationMinutes(), livres);
    }
}
