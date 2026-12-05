package com.agendafacil.agenda;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.dao.CannotAcquireLockException;
import org.springframework.stereotype.Component;

import com.agendafacil.domain.Appointment;

/**
 * Decisão 7 - proteção contra requisições simultâneas na criação (RN04).
 *
 * <p>Sem esta proteção, duas requisições podem consultar conflitos ao mesmo tempo, não ver nada e gravar
 * as duas. Aqui, um único {@link ReentrantLock} (agenda única) serializa as criações:
 *
 * <ol>
 *   <li>adquire o lock;</li>
 *   <li>chama {@link CriacaoDeAgendamento#criar}, que é <b>outro bean</b> e por isso passa pelo proxy
 *       transacional: a consulta de conflitos, o INSERT, a confirmação e o commit acontecem lá dentro;</li>
 *   <li>libera o lock só depois que o método retornou, ou seja, depois do commit.</li>
 * </ol>
 *
 * <p>Esta classe <b>não</b> tem {@code @Transactional}: se tivesse, o commit aconteceria depois de liberar
 * o lock e a janela de corrida voltaria.
 *
 * <p>Se o lock não for obtido em {@value #ESPERA_MAXIMA_SEGUNDOS} s (ex.: banco travado segurando outra
 * criação), lança {@link CannotAcquireLockException}, que é uma {@code DataAccessException} e vira
 * 503 {@code SERVICE_UNAVAILABLE}: a operação pode ser repetida depois.
 *
 * <p>Vale para uma única instância da aplicação, que é o cenário do trabalho.
 */
@Component
public class ReservaDeHorario {

    static final long ESPERA_MAXIMA_SEGUNDOS = 10;

    private final ReentrantLock agenda = new ReentrantLock(true);
    private final CriacaoDeAgendamento criacao;

    public ReservaDeHorario(CriacaoDeAgendamento criacao) {
        this.criacao = criacao;
    }

    public Appointment reservar(NovoAgendamento novo) {
        adquirir();
        try {
            return criacao.criar(novo);
        } finally {
            agenda.unlock();
        }
    }

    private void adquirir() {
        try {
            if (!agenda.tryLock(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS)) {
                throw new CannotAcquireLockException("Agenda ocupada por outra criação por mais de "
                        + ESPERA_MAXIMA_SEGUNDOS + " s");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CannotAcquireLockException("Interrompido aguardando a agenda", e);
        }
    }
}
