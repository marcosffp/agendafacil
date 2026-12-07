package com.agendafacil.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Relógio dos testes: parado no "agora" fixo ({@code agendafacil.clock.fixed}, 2027-03-01T09:00), mas que
 * pode ser avançado por um teste. Substitui o {@link Clock} da aplicação no contexto de teste
 * ({@link RelogioDeTesteConfig}).
 *
 * <p>Existe para que verificações de data consigam detectar uma regravação indevida: com o relógio sempre
 * parado, um segundo cancelamento gravaria o mesmo {@code cancelledAt} do primeiro, e comparar as datas não
 * provaria nada (C7 do BDD).
 *
 * <p>Volta ao instante inicial antes de cada teste ({@link IntegrationTestBase}) e de cada cenário do
 * Cucumber ({@code ServicoSteps}), então um teste nunca herda o relógio avançado por outro.
 */
public class RelogioDeTeste extends Clock {

    private final Instant inicial;
    private final ZoneId zona;
    private final AtomicReference<Instant> agora;

    public RelogioDeTeste(Instant inicial, ZoneId zona) {
        this.inicial = inicial;
        this.zona = zona;
        this.agora = new AtomicReference<>(inicial);
    }

    /** Avança o "agora" de todos os componentes que usam o {@link Clock}. */
    public void avancar(Duration tempo) {
        agora.updateAndGet(instante -> instante.plus(tempo));
    }

    /** Volta ao "agora" fixo dos testes. */
    public void restaurar() {
        agora.set(inicial);
    }

    @Override
    public Instant instant() {
        return agora.get();
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId outraZona) {
        return Clock.fixed(instant(), outraZona);
    }
}
