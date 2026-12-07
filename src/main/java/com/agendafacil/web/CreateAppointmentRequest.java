package com.agendafacil.web;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.agendafacil.agenda.NovoAgendamento;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo de POST /appointments (RF02). RN01: nome e contato obrigatórios.
 * O limite de 120 caracteres é o tamanho da coluna: sem ele, um texto maior viraria erro de banco (503).
 * Nome e contato precisam de ao menos uma letra ou um número: só caracteres invisíveis (espaço não
 * separável, espaço de largura zero), que passam pelo {@code @NotBlank}, também são rejeitados.
 * Em branco ou ausente continua respondendo só "é obrigatório" (a expressão aceita texto em branco).
 */
@Schema(name = "CreateAppointment", description = "Dados para criar um agendamento (RF02)")
public record CreateAppointmentRequest(
        @Schema(example = "Ana Souza", maxLength = 120, requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "é obrigatório") @Size(max = 120, message = "deve ter no máximo 120 caracteres")
        @Pattern(regexp = VISIVEL, message = "deve conter letras ou números")
        String clientName,

        @Schema(example = "ana@email.com", maxLength = 120, description = "Telefone ou e-mail",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "é obrigatório") @Size(max = 120, message = "deve ter no máximo 120 caracteres")
        @Pattern(regexp = VISIVEL, message = "deve conter letras ou números")
        String clientContact,

        @Schema(example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "é obrigatório")
        Long serviceId,

        @Schema(type = "string", example = "2027-03-10T10:00", description = "Início, no formato yyyy-MM-dd'T'HH:mm",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "é obrigatório")
        @JsonFormat(pattern = Formatos.DATA_HORA_ENTRADA, lenient = OptBoolean.FALSE)
        LocalDateTime startAt) {

    /**
     * O formato do contrato tem ano de 4 dígitos, mas o leitor de datas aceita anos maiores com sinal
     * ("+999999999-..."), que estouram no cálculo do fim (500). Recusar aqui faz o Jackson responder
     * como corpo ilegível (400 VALIDATION_ERROR).
     */
    public CreateAppointmentRequest {
        if (startAt != null && (startAt.getYear() < 1 || startAt.getYear() > 9999)) {
            throw new IllegalArgumentException("startAt fora do formato yyyy-MM-dd'T'HH:mm: " + startAt);
        }
    }

    /** Em branco (tratado pelo {@code @NotBlank}) ou com ao menos uma letra ou um número. */
    static final String VISIVEL = "(?s)\\s*|.*[\\p{L}\\p{N}].*";

    public NovoAgendamento toNovoAgendamento() {
        return new NovoAgendamento(clientName, clientContact, serviceId, startAt);
    }
}
