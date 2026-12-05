package com.agendafacil.agenda;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HorarioDeFuncionamentoTest {

    @ParameterizedTest(name = "{0} + {1} min -> dentro={2}")
    @CsvSource({
            "2027-03-10T08:00, 60,  true",
            "2027-03-10T17:00, 60,  true",
            "2027-03-10T07:30, 60,  false",
            "2027-03-10T17:30, 60,  false",
            "2027-03-10T16:00, 120, true",
            "2027-03-10T23:30, 60,  false"
    })
    void verificaHorario(String inicio, int duracao, boolean esperado) {
        Periodo p = Periodo.de(LocalDateTime.parse(inicio), duracao);

        assertThat(HorarioDeFuncionamento.dentro(p)).isEqualTo(esperado);
    }
}
