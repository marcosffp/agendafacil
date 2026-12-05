package com.agendafacil.agenda;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Datas nas mensagens de erro no mesmo formato do contrato (yyyy-MM-dd'T'HH:mm). */
final class Formatacao {

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private Formatacao() {
    }

    static String dataHora(LocalDateTime valor) {
        return DATA_HORA.format(valor);
    }
}
