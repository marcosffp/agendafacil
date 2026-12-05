package com.agendafacil.web;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.agendafacil.error.ErrorResponse;
import com.agendafacil.repository.ServiceRepository;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/** RF01 - consulta dos serviços disponíveis. */
@RestController
@RequestMapping("/services")
@Tag(name = "Serviços", description = "RF01")
public class ServiceController {

    private final ServiceRepository services;

    public ServiceController(ServiceRepository services) {
        this.services = services;
    }

    @GetMapping
    @Operation(summary = "Lista os serviços oferecidos (RF01)",
            description = "Nome, descrição, preço (reais, duas casas) e duração em minutos, ordenados pelo id.")
    @ApiResponse(responseCode = "200", description = "Lista de serviços (pode ser vazia)",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ServiceResponse.class)),
                    examples = @ExampleObject(value = ExemplosOpenApi.SERVICOS)))
    @ApiResponse(responseCode = "503", description = "Banco indisponível",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class),
                    examples = @ExampleObject(value = ExemplosOpenApi.ERRO_BANCO)))
    public List<ServiceResponse> listar() {
        return services.findAll(Sort.by("id")).stream().map(ServiceResponse::of).toList();
    }
}
