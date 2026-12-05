package com.agendafacil.agenda;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Regra de cálculo dos horários livres (RF05, docs/contrato.md):
 *
 * <ul>
 *   <li>candidatos a cada 30 minutos, das 08:00 até o último início cujo fim seja no máximo 18:00;</li>
 *   <li>um candidato aparece se não conflita (RN04) com nenhum período ocupado (agendamentos ativos);</li>
 *   <li>só aparecem candidatos que começam a partir do "agora" (para a data de hoje, isso corta os já passados).</li>
 * </ul>
 *
 * <p>Função pura, sem banco nem relógio, para ser testada isoladamente.
 */
public final class GradeDeHorarios {

    private GradeDeHorarios() {
    }

    public static List<Periodo> livres(LocalDate data, int duracaoMinutos, List<Periodo> ocupados, LocalDateTime agora) {
        if (duracaoMinutos <= 0) {
            throw new IllegalArgumentException("duração deve ser positiva: " + duracaoMinutos);
        }
        List<Periodo> livres = new ArrayList<>();
        LocalDateTime fechamento = data.atTime(HorarioDeFuncionamento.FECHAMENTO);
        LocalDateTime inicio = data.atTime(HorarioDeFuncionamento.ABERTURA);

        while (!inicio.plusMinutes(duracaoMinutos).isAfter(fechamento)) {
            Periodo candidato = Periodo.de(inicio, duracaoMinutos);
            if (!inicio.isBefore(agora) && ocupados.stream().noneMatch(candidato::sobrepoe)) {
                livres.add(candidato);
            }
            inicio = inicio.plusMinutes(HorarioDeFuncionamento.INTERVALO_CANDIDATOS_MINUTOS);
        }
        return livres;
    }

    /** Janela de atendimento do dia: [08:00, 18:00). Usada para buscar os ocupados numa única consulta. */
    public static Periodo expediente(LocalDate data) {
        return new Periodo(data.atTime(HorarioDeFuncionamento.ABERTURA), data.atTime(HorarioDeFuncionamento.FECHAMENTO));
    }
}
