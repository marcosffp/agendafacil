package com.agendafacil.web;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.agendafacil.agenda.NovoAgendamento;
import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo de POST /appointments (RF02). RN01: nome e contato obrigatórios.
 * O limite de 120 caracteres é o tamanho da coluna: sem ele, um texto maior viraria erro de banco (503).
 */
@Schema(name = "CreateAppointment", description = "Dados para criar um agendamento (RF02)")
public record CreateAppointmentRequest(
        @Schema(example = "Ana Souza", maxLength = 120, requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "é obrigatório") @Size(max = 120, message = "deve ter no máximo 120 caracteres")
        String clientName,

        @Schema(example = "ana@email.com", maxLength = 120, description = "Telefone ou e-mail",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "é obrigatório") @Size(max = 120, message = "deve ter no máximo 120 caracteres")
        String clientContact,

        @Schema(example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "é obrigatório")
        Long serviceId,

        @Schema(type = "string", example = "2027-03-10T10:00", description = "Início, no formato yyyy-MM-dd'T'HH:mm",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "é obrigatório")
        @JsonFormat(pattern = Formatos.DATA_HORA)
        LocalDateTime startAt) {

    public NovoAgendamento toNovoAgendamento() {
        return new NovoAgendamento(clientName, clientContact, serviceId, startAt);
    }
}
