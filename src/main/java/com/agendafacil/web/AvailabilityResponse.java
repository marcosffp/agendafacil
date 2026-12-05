package com.agendafacil.web;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.agendafacil.agenda.Disponibilidade;
import com.agendafacil.agenda.Periodo;
import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "Availability", description = "Horários livres de um serviço numa data (RF05)")
public record AvailabilityResponse(
        @Schema(example = "1") Long serviceId,
        @Schema(type = "string", example = "2027-03-10")
        @JsonFormat(pattern = Formatos.DATA) LocalDate date,
        @Schema(example = "60") int durationMinutes,
        List<Slot> slots) {

    @Schema(name = "Slot", description = "Horário livre")
    public record Slot(
            @Schema(type = "string", example = "2027-03-10T08:00")
            @JsonFormat(pattern = Formatos.DATA_HORA) LocalDateTime startAt,
            @Schema(type = "string", example = "2027-03-10T09:00")
            @JsonFormat(pattern = Formatos.DATA_HORA) LocalDateTime endAt) {

        static Slot of(Periodo p) {
            return new Slot(p.inicio(), p.fim());
        }
    }

    public static AvailabilityResponse of(Disponibilidade d) {
        return new AvailabilityResponse(d.serviceId(), d.data(), d.duracaoMinutos(),
                d.horariosLivres().stream().map(Slot::of).toList());
    }
}
