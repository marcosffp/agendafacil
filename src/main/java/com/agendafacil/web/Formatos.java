package com.agendafacil.web;

/** Formatos de data do contrato: ISO-8601 sem fuso e sem segundos. */
public final class Formatos {

    public static final String DATA_HORA = "yyyy-MM-dd'T'HH:mm";
    public static final String DATA = "yyyy-MM-dd";

    /**
     * Leitura do corpo (POST /appointments), com validação estrita: data inexistente (2027-02-29,
     * 2027-04-31, 24:00) é rejeitada em vez de ajustada para outro dia. Na validação estrita o ano
     * precisa ser {@code uuuu}: com {@code yyyy} (ano da era) toda data seria rejeitada.
     */
    public static final String DATA_HORA_ENTRADA = "uuuu-MM-dd'T'HH:mm";

    private Formatos() {
    }
}
