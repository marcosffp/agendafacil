package com.agendafacil.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI agendaFacilOpenApi() {
        return new OpenAPI().info(new Info()
                .title("AgendaFácil API")
                .version("1.2.1")
                .description("Agendamento de serviços. Contrato completo em docs/contrato.md."));
    }
}
