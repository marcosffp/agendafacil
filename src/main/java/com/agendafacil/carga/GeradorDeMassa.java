package com.agendafacil.carga;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Component;

import com.agendafacil.agenda.CancelamentoDeAgendamento;
import com.agendafacil.agenda.NovoAgendamento;
import com.agendafacil.agenda.ReservaDeHorario;
import com.agendafacil.domain.Appointment;

/**
 * Gerador da massa de dados dos testes de desempenho (M7), sempre igual.
 *
 * <p>Para cada dia, com um serviço de 60 minutos e a agenda única das 08:00 às 18:00 (cabem 10 atendimentos):
 * <ul>
 *   <li>8 agendamentos CONFIRMED, às 08, 09, 10, 11, 13, 14, 15 e 16 horas;</li>
 *   <li>1 agendamento criado às 12:00 e depois cancelado (CANCELLED), para exercitar o filtro de ativos;</li>
 *   <li>sobram 2 horários livres por dia: 12:00 (liberado pelo cancelamento, RN06) e 17:00.</li>
 * </ul>
 *
 * <p>Tudo passa pelos mesmos caminhos da API ({@link ReservaDeHorario} e {@link CancelamentoDeAgendamento}):
 * as regras (RN01 a RN07) valem para a massa, e ela nunca cria conflito.
 */
@Component
public class GeradorDeMassa {

    static final List<LocalTime> CONFIRMADOS = List.of(
            LocalTime.of(8, 0), LocalTime.of(9, 0), LocalTime.of(10, 0), LocalTime.of(11, 0),
            LocalTime.of(13, 0), LocalTime.of(14, 0), LocalTime.of(15, 0), LocalTime.of(16, 0));

    static final LocalTime CANCELADO = LocalTime.of(12, 0);

    private final ReservaDeHorario reserva;
    private final CancelamentoDeAgendamento cancelamento;

    public GeradorDeMassa(ReservaDeHorario reserva, CancelamentoDeAgendamento cancelamento) {
        this.reserva = reserva;
        this.cancelamento = cancelamento;
    }

    /** Gera a massa de {@code dias} dias seguidos a partir de {@code inicio}, para o serviço {@code serviceId}. */
    public Resumo gerar(LocalDate inicio, int dias, Long serviceId) {
        int confirmados = 0;
        int cancelados = 0;
        for (int d = 0; d < dias; d++) {
            LocalDate dia = inicio.plusDays(d);
            for (LocalTime hora : CONFIRMADOS) {
                reserva.reservar(novo("Cliente " + (confirmados + 1), dia, hora, serviceId));
                confirmados++;
            }
            Appointment aCancelar = reserva.reservar(novo("Cliente cancelado " + (cancelados + 1), dia, CANCELADO, serviceId));
            cancelamento.cancelar(aCancelar.getId());
            cancelados++;
        }
        return new Resumo(confirmados, cancelados);
    }

    private static NovoAgendamento novo(String nome, LocalDate dia, LocalTime hora, Long serviceId) {
        String contato = nome.toLowerCase().replace(' ', '.') + "@carga.agendafacil";
        return new NovoAgendamento(nome, contato, serviceId, dia.atTime(hora));
    }

    /** Quantidade de registros gerados. */
    public record Resumo(int confirmados, int cancelados) {
        public int total() {
            return confirmados + cancelados;
        }
    }
}
