package com.agendafacil.support;

import java.time.Clock;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.agendafacil.repository.AppointmentRepository;
import com.agendafacil.repository.ServiceRepository;

/**
 * Base dos testes de integração: aplicação real em porta aleatória, H2 em memória,
 * relógio fixo (2027-03-01T09:00, {@link RelogioDeTeste}) e banco limpo antes de cada teste.
 *
 * <p>Não usa @Transactional de propósito: a transação do teste esconderia commits e rollbacks reais.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Import(RelogioDeTesteConfig.class)
public abstract class IntegrationTestBase {

    @Autowired
    protected RestTestClient client;

    @Autowired
    protected Clock clock;

    @Autowired
    protected LimpezaDoBanco limpeza;

    @Autowired
    protected ServiceRepository serviceRepository;

    @Autowired
    protected AppointmentRepository appointmentRepository;

    @Autowired
    protected RelogioDeTeste relogio;

    @BeforeEach
    void limparBanco() {
        relogio.restaurar();
        limpeza.limpar();
    }
}
