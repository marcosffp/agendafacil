package com.agendafacil.agenda;

import java.time.LocalDate;
import java.util.List;

/** Resultado da consulta de disponibilidade (RF05). */
public record Disponibilidade(Long serviceId, LocalDate data, int duracaoMinutos, List<Periodo> horariosLivres) {
}
