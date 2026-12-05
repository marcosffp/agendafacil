package com.agendafacil.config;

import java.math.BigDecimal;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.agendafacil.domain.Service;
import com.agendafacil.repository.ServiceRepository;

/**
 * Cadastra os serviços iniciais apenas se a tabela estiver vazia, para não duplicar
 * a cada reinício. Não roda no perfil de testes: cada teste cria os próprios dados.
 */
@Component
@Profile("!test")
@Order(0)
public class CargaInicialDeServicos implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CargaInicialDeServicos.class);

    private final ServiceRepository services;

    public CargaInicialDeServicos(ServiceRepository services) {
        this.services = services;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (services.count() > 0) {
            log.info("Serviços já cadastrados ({}); carga inicial ignorada.", services.count());
            return;
        }
        services.saveAll(List.of(
                new Service("Corte de cabelo", "Corte masculino ou feminino", new BigDecimal("50.00"), 60),
                new Service("Barba", "Barba com toalha quente", new BigDecimal("30.00"), 30),
                new Service("Manicure", "Cutilagem e esmaltação", new BigDecimal("40.00"), 60),
                new Service("Coloração", "Coloração completa", new BigDecimal("150.00"), 120)));
        log.info("Carga inicial: {} serviços cadastrados.", services.count());
    }
}
