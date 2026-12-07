package com.agendafacil.bdd;

import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.agendafacil.support.RelogioDeTesteConfig;

import io.cucumber.spring.CucumberContextConfiguration;

/** Mesma configuração da IntegrationTestBase, para reaproveitar o contexto Spring em cache. */
@CucumberContextConfiguration
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Import(RelogioDeTesteConfig.class)
public class CucumberSpringConfiguration {
}
