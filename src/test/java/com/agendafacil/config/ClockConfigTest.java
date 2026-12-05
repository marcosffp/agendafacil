package com.agendafacil.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class ClockConfigTest {

    private final ClockConfig config = new ClockConfig();

    @Test
    void relogioFixoUsaFusoDeSaoPaulo() {
        Clock clock = config.clock("2027-03-01T09:00");

        assertThat(clock.getZone()).isEqualTo(ClockConfig.ZONA);
        assertThat(LocalDateTime.now(clock)).isEqualTo(LocalDateTime.of(2027, 3, 1, 9, 0));
    }

    @Test
    void semValorUsaRelogioDoSistemaEmSaoPaulo() {
        Clock clock = config.clock("");

        assertThat(clock.getZone()).isEqualTo(ClockConfig.ZONA);
    }
}
