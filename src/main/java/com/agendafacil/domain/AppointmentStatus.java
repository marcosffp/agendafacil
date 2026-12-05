package com.agendafacil.domain;

/**
 * PENDING só existe dentro da transação de criação (RN07) e nunca fica visível após um commit.
 * "Ativo" = qualquer status diferente de CANCELLED.
 */
public enum AppointmentStatus {
    PENDING,
    CONFIRMED,
    CANCELLED;

    public boolean isAtivo() {
        return this != CANCELLED;
    }
}
