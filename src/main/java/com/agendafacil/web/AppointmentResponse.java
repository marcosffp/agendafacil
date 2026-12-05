package com.agendafacil.web;

import java.time.LocalDateTime;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "Appointment", description = "Agendamento. endAt = startAt + duração do serviço.")
public record AppointmentResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Ana Souza") String clientName,
        @Schema(example = "ana@email.com") String clientContact,
        @Schema(example = "1") Long serviceId,
        @Schema(type = "string", example = "2027-03-10T10:00")
        @JsonFormat(pattern = Formatos.DATA_HORA) LocalDateTime startAt,
        @Schema(type = "string", example = "2027-03-10T11:00")
        @JsonFormat(pattern = Formatos.DATA_HORA) LocalDateTime endAt,
        @Schema(example = "CONFIRMED") AppointmentStatus status,
        @Schema(type = "string", example = "2027-03-01T09:00")
        @JsonFormat(pattern = Formatos.DATA_HORA) LocalDateTime createdAt,
        @Schema(type = "string", nullable = true, description = "Preenchido só quando o status é CANCELLED")
        @JsonFormat(pattern = Formatos.DATA_HORA) LocalDateTime cancelledAt) {

    public static AppointmentResponse of(Appointment a) {
        return new AppointmentResponse(a.getId(), a.getClientName(), a.getClientContact(), a.getServiceId(),
                a.getStartAt(), a.getEndAt(), a.getStatus(), a.getCreatedAt(), a.getCancelledAt());
    }
}
