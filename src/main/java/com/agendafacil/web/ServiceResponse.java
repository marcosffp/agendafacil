package com.agendafacil.web;

import java.math.BigDecimal;

import com.agendafacil.domain.Service;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "Service", description = "Serviço oferecido (RF01)")
public record ServiceResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Corte de cabelo") String name,
        @Schema(example = "Corte masculino ou feminino") String description,
        @Schema(example = "50.00", description = "Preço em reais, duas casas decimais") BigDecimal price,
        @Schema(example = "60") int durationMinutes) {

    public static ServiceResponse of(Service s) {
        return new ServiceResponse(s.getId(), s.getName(), s.getDescription(), s.getPrice(), s.getDurationMinutes());
    }
}
