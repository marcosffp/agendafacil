package com.agendafacil.agenda;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Intervalo semiaberto [inicio, fim). Base da RN04.
 *
 * <p>Há conflito se {@code novoInicio < fimExistente} e {@code novoFim > inicioExistente}.
 * Encostar um horário no outro não é conflito (decisão 3): 10:00–11:00 e 11:00–12:00 convivem.
 */
public record Periodo(LocalDateTime inicio, LocalDateTime fim) {

    public Periodo {
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fim, "fim");
        if (!inicio.isBefore(fim)) {
            throw new IllegalArgumentException("inicio deve ser anterior a fim: " + inicio + " / " + fim);
        }
    }

    public static Periodo de(LocalDateTime inicio, int duracaoMinutos) {
        return new Periodo(inicio, inicio.plusMinutes(duracaoMinutos));
    }

    public boolean sobrepoe(Periodo outro) {
        return inicio.isBefore(outro.fim) && fim.isAfter(outro.inicio);
    }
}
