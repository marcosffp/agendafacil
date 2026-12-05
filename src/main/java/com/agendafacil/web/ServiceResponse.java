package com.agendafacil.web;

import java.math.BigDecimal;

import com.agendafacil.domain.Service;

public record ServiceResponse(Long id, String name, String description, BigDecimal price, int durationMinutes) {

    public static ServiceResponse of(Service s) {
        return new ServiceResponse(s.getId(), s.getName(), s.getDescription(), s.getPrice(), s.getDurationMinutes());
    }
}
