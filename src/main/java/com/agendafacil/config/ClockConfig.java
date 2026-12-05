package com.agendafacil.config;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Único "relógio" da aplicação. Toda regra que depende do "agora" (RN03, disponibilidade)
 * recebe este bean em vez de chamar LocalDateTime.now().
 *
 * <p>Produção: relógio do sistema no fuso America/Sao_Paulo.
 * <p>Testes: a propriedade {@code agendafacil.clock.fixed} fixa o "agora" (ex.: 2027-03-01T09:00).
 */
@Configuration
public class ClockConfig {

    public static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");

    @Bean
    public Clock clock(@Value("${agendafacil.clock.fixed:}") String fixo) {
        if (StringUtils.hasText(fixo)) {
            return Clock.fixed(LocalDateTime.parse(fixo).atZone(ZONA).toInstant(), ZONA);
        }
        return Clock.system(ZONA);
    }
}
