package com.agendafacil.agenda;

import java.time.LocalDateTime;

/** Dados de entrada da criação de um agendamento (RF02), já validados quanto à presença (RN01). */
public record NovoAgendamento(String clientName, String clientContact, Long serviceId, LocalDateTime startAt) {
}
