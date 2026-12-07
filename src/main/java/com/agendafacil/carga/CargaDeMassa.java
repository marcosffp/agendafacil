package com.agendafacil.carga;

import java.time.Clock;
import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.agendafacil.domain.Service;
import com.agendafacil.repository.ServiceRepository;

/**
 * Perfil {@code carga} (M7): gera a massa dos testes de desempenho a cada subida.
 *
 * <p>O perfil usa {@code ddl-auto=create}, então o banco é zerado antes; roda depois da carga inicial dos
 * serviços ({@code @Order(1)}). Padrão: 63 dias a partir de 2027-03-01, serviço "Corte de cabelo" (60 min),
 * 567 registros (504 CONFIRMED e 63 CANCELLED). Ao terminar, escreve no log {@code MASSA PRONTA: 567 registros},
 * que é o sinal para começar a medir.
 *
 * <p>A RN03 impede criar agendamentos no passado: se a data de início já passou, a subida falha com uma
 * mensagem clara em vez de gerar uma massa incompleta. Nesse caso, avançar {@code agendafacil.massa.inicio}
 * (e a data consultada no script k6).
 */
@Component
@Profile("carga")
@Order(1)
public class CargaDeMassa implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CargaDeMassa.class);

    private final GeradorDeMassa gerador;
    private final ServiceRepository services;
    private final Clock clock;
    private final LocalDate inicio;
    private final int dias;
    private final String nomeDoServico;

    public CargaDeMassa(GeradorDeMassa gerador, ServiceRepository services, Clock clock,
                        @Value("${agendafacil.massa.inicio}") String inicio,
                        @Value("${agendafacil.massa.dias}") int dias,
                        @Value("${agendafacil.massa.servico}") String nomeDoServico) {
        this.gerador = gerador;
        this.services = services;
        this.clock = clock;
        this.inicio = LocalDate.parse(inicio);
        this.dias = dias;
        this.nomeDoServico = nomeDoServico;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!inicio.isAfter(LocalDate.now(clock))) {
            throw new IllegalStateException("A massa começa em " + inicio + ", que não está no futuro (RN03). "
                    + "Avance agendafacil.massa.inicio e a data consultada no script k6.");
        }
        Service servico = services.findAll().stream()
                .filter(s -> s.getName().equals(nomeDoServico))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Serviço da massa não encontrado: " + nomeDoServico));
        if (servico.getDurationMinutes() != 60) {
            throw new IllegalStateException("A massa supõe um serviço de 60 min; " + nomeDoServico
                    + " tem " + servico.getDurationMinutes());
        }

        log.info("Gerando a massa: {} dias a partir de {}, serviço {} (id {})", dias, inicio, nomeDoServico, servico.getId());
        long t0 = System.nanoTime();
        GeradorDeMassa.Resumo resumo = gerador.gerar(inicio, dias, servico.getId());
        log.info("MASSA PRONTA: {} registros ({} CONFIRMED, {} CANCELLED) em {} ms", resumo.total(),
                resumo.confirmados(), resumo.cancelados(), (System.nanoTime() - t0) / 1_000_000);
    }
}
