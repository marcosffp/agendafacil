package com.agendafacil.agenda;

import java.time.LocalTime;

/** Decisão 2: atendimento das 08:00 às 18:00, todos os dias. */
public final class HorarioDeFuncionamento {

    public static final LocalTime ABERTURA = LocalTime.of(8, 0);
    public static final LocalTime FECHAMENTO = LocalTime.of(18, 0);
    public static final int INTERVALO_CANDIDATOS_MINUTOS = 30;

    private HorarioDeFuncionamento() {
    }

    /** Começa às 08:00 ou depois e termina às 18:00 ou antes, no mesmo dia. */
    public static boolean dentro(Periodo periodo) {
        return periodo.inicio().toLocalDate().equals(periodo.fim().toLocalDate())
                && !periodo.inicio().toLocalTime().isBefore(ABERTURA)
                && !periodo.fim().toLocalTime().isAfter(FECHAMENTO);
    }
}
