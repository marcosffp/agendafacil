package com.agendafacil.support;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import com.agendafacil.config.ClockConfig;

/**
 * Registra o {@link RelogioDeTeste} como o {@code Clock} usado por toda a aplicação nos testes ({@code @Primary}),
 * partindo do mesmo "agora" fixo de {@code application-test.properties} e no mesmo fuso da {@link ClockConfig}.
 *
 * <p>Importada pela {@link IntegrationTestBase} e pela configuração do Cucumber, que continuam com a mesma
 * configuração e por isso continuam compartilhando o contexto Spring em cache.
 */
@TestConfiguration(proxyBeanMethods = false)
public class RelogioDeTesteConfig {

    @Bean
    @Primary
    RelogioDeTeste relogioDeTeste(@Value("${agendafacil.clock.fixed}") String fixo) {
        return new RelogioDeTeste(LocalDateTime.parse(fixo).atZone(ClockConfig.ZONA).toInstant(), ClockConfig.ZONA);
    }
}
