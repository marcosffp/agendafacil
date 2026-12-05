package com.agendafacil.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GradeDeHorariosTest {

    private static final LocalDate DIA = LocalDate.of(2027, 3, 10);
    /** "Agora" num dia anterior: não corta nenhum candidato. */
    private static final LocalDateTime ONTEM = DIA.minusDays(1).atTime(9, 0);

    @Test
    @DisplayName("Dia livre, serviço de 60 min: 19 candidatos de 08:00 a 17:00, a cada 30 min")
    void diaLivre60() {
        List<Periodo> livres = GradeDeHorarios.livres(DIA, 60, List.of(), ONTEM);

        assertThat(livres).hasSize(19);
        assertThat(inicios(livres)).startsWith("08:00", "08:30").endsWith("16:30", "17:00");
        assertThat(livres.getLast().fim()).isEqualTo(DIA.atTime(18, 0));
    }

    @Test
    @DisplayName("Serviço de 120 min: último início às 16:00 (fim exatamente às 18:00)")
    void ultimoInicioRespeitaFechamento() {
        List<Periodo> livres = GradeDeHorarios.livres(DIA, 120, List.of(), ONTEM);

        assertThat(inicios(livres)).hasSize(17).endsWith("16:00");
    }

    @Test
    @DisplayName("Serviço de 45 min: candidatos continuam a cada 30 min; último início 17:00")
    void duracaoQueNaoEhMultiploDe30() {
        List<Periodo> livres = GradeDeHorarios.livres(DIA, 45, List.of(), ONTEM);

        assertThat(inicios(livres)).contains("08:30", "17:00").doesNotContain("17:30");
    }

    @Test
    @DisplayName("Ocupado 10:00–11:00 tira 09:30, 10:00 e 10:30; 09:00 e 11:00 encostam e ficam (decisão 3)")
    void ocupadoRemoveSobrepostos() {
        List<Periodo> ocupados = List.of(periodo("10:00", "11:00"));

        List<String> inicios = inicios(GradeDeHorarios.livres(DIA, 60, ocupados, ONTEM));

        assertThat(inicios).doesNotContain("09:30", "10:00", "10:30").contains("09:00", "11:00");
        assertThat(inicios).hasSize(16);
    }

    @Test
    @DisplayName("Ocupados de vários tamanhos são todos considerados")
    void variosOcupados() {
        List<Periodo> ocupados = List.of(periodo("08:00", "09:00"), periodo("13:00", "15:00"));

        List<String> inicios = inicios(GradeDeHorarios.livres(DIA, 30, ocupados, ONTEM));

        assertThat(inicios).doesNotContain("08:00", "08:30", "13:00", "13:30", "14:00", "14:30")
                .contains("09:00", "12:30", "15:00");
    }

    @Test
    @DisplayName("Dia todo ocupado: nenhuma vaga")
    void diaCheio() {
        assertThat(GradeDeHorarios.livres(DIA, 30, List.of(periodo("08:00", "18:00")), ONTEM)).isEmpty();
    }

    @Test
    @DisplayName("Hoje às 09:10: só candidatos a partir de 09:30")
    void hojeCortaPassado() {
        List<String> inicios = inicios(GradeDeHorarios.livres(DIA, 60, List.of(), DIA.atTime(9, 10)));

        assertThat(inicios.getFirst()).isEqualTo("09:30");
    }

    @Test
    @DisplayName("Hoje exatamente às 09:00: o candidato das 09:00 ainda aparece (não está no passado)")
    void hojeNoHorarioExato() {
        List<String> inicios = inicios(GradeDeHorarios.livres(DIA, 60, List.of(), DIA.atTime(9, 0)));

        assertThat(inicios.getFirst()).isEqualTo("09:00");
    }

    @Test
    @DisplayName("Hoje depois das 17:00: nenhuma vaga para 60 min")
    void hojeDepoisDoUltimoInicio() {
        assertThat(GradeDeHorarios.livres(DIA, 60, List.of(), DIA.atTime(17, 1))).isEmpty();
    }

    @Test
    @DisplayName("Serviço mais longo que o expediente: nenhuma vaga")
    void servicoMaiorQueExpediente() {
        assertThat(GradeDeHorarios.livres(DIA, 11 * 60, List.of(), ONTEM)).isEmpty();
    }

    @Test
    void duracaoInvalida() {
        assertThatThrownBy(() -> GradeDeHorarios.livres(DIA, 0, List.of(), ONTEM))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void expedienteVaiDas8As18() {
        assertThat(GradeDeHorarios.expediente(DIA)).isEqualTo(new Periodo(DIA.atTime(8, 0), DIA.atTime(18, 0)));
    }

    private static Periodo periodo(String inicio, String fim) {
        return new Periodo(DIA.atTime(LocalTime.parse(inicio)), DIA.atTime(LocalTime.parse(fim)));
    }

    private static List<String> inicios(List<Periodo> periodos) {
        return periodos.stream().map(p -> p.inicio().toLocalTime().toString()).toList();
    }
}
