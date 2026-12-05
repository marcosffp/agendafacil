package com.agendafacil.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PeriodoTest {

    private static final LocalDateTime DIA = LocalDateTime.of(2027, 3, 10, 0, 0);

    /** Agendamento existente: 10:00–11:00. */
    private static final Periodo EXISTENTE = periodo("10:00", "11:00");

    @ParameterizedTest(name = "{0}–{1} contra 10:00–11:00 -> conflito={2} ({3})")
    @CsvSource({
            "10:00, 11:00, true,  mesmo horário",
            "10:30, 11:30, true,  parcial depois",
            "09:30, 10:30, true,  parcial antes",
            "10:15, 10:45, true,  contido",
            "09:00, 12:00, true,  contém o existente",
            "11:00, 12:00, false, encosta no fim (decisão 3)",
            "09:00, 10:00, false, encosta no início (decisão 3)",
            "12:00, 13:00, false, depois",
            "08:00, 09:00, false, antes"
    })
    void detectaConflito(String inicio, String fim, boolean esperado, String caso) {
        Periodo novo = periodo(inicio, fim);

        assertThat(novo.sobrepoe(EXISTENTE)).as(caso).isEqualTo(esperado);
        assertThat(EXISTENTE.sobrepoe(novo)).as("simetria: " + caso).isEqualTo(esperado);
    }

    @Test
    @DisplayName("Periodo.de calcula o fim a partir da duração")
    void calculaFimPelaDuracao() {
        Periodo p = Periodo.de(DIA.withHour(10), 90);

        assertThat(p.fim()).isEqualTo(DIA.withHour(11).withMinute(30));
    }

    @Test
    @DisplayName("Rejeita período vazio ou invertido")
    void rejeitaPeriodoInvalido() {
        assertThatThrownBy(() -> periodo("10:00", "10:00")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> periodo("11:00", "10:00")).isInstanceOf(IllegalArgumentException.class);
    }

    private static Periodo periodo(String inicio, String fim) {
        return new Periodo(at(inicio), at(fim));
    }

    private static LocalDateTime at(String hhmm) {
        String[] p = hhmm.split(":");
        return DIA.withHour(Integer.parseInt(p[0])).withMinute(Integer.parseInt(p[1]));
    }
}
