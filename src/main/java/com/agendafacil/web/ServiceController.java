package com.agendafacil.web;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.agendafacil.repository.ServiceRepository;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * RF01 - versão mínima criada no M1 para validar a pilha (Swagger, k6, persistência).
 * Testes completos e exemplos do Swagger entram no M2.
 */
@RestController
@RequestMapping("/services")
@Tag(name = "Serviços")
public class ServiceController {

    private final ServiceRepository services;

    public ServiceController(ServiceRepository services) {
        this.services = services;
    }

    @GetMapping
    @Operation(summary = "Lista os serviços oferecidos (RF01)")
    public List<ServiceResponse> listar() {
        return services.findAll(Sort.by("id")).stream().map(ServiceResponse::of).toList();
    }
}
