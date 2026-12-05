package com.agendafacil.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;
import com.agendafacil.domain.Service;
import com.agendafacil.support.IntegrationTestBase;
import com.agendafacil.support.MassaDeTeste;

/**
 * Decisão 7 - proteção contra requisições simultâneas.
 *
 * <p>10 threads são liberadas juntas por um {@link CountDownLatch} e fazem a mesma requisição pela API real
 * (porta aleatória). Cada teste roda 5 vezes seguidas ({@link RepeatedTest}) para mostrar que o resultado
 * é estável, e não sorte de escalonamento.
 */
class ConcorrenciaTest extends IntegrationTestBase {

    private static final int THREADS = 10;
    private static final int REPETICOES = 5;

    @Autowired
    private MassaDeTeste massa;

    private Service corte;

    @BeforeEach
    void criarServico() {
        corte = massa.servico("Corte de cabelo", 60);
    }

    @RepeatedTest(value = REPETICOES, name = "rodada {currentRepetition} de {totalRepetitions}")
    @DisplayName("RN04: 10 POSTs simultâneos no mesmo horário -> exatamente 1x201, 9x409 e 1 ativo no banco")
    void criacoesSimultaneasNoMesmoHorario() throws Exception {
        List<Integer> status = disparar(i -> client.post().uri("/appointments")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"clientName":"Cliente %d","clientContact":"c%d@email.com","serviceId":%d,"startAt":"2027-03-10T10:00"}"""
                        .formatted(i, i, corte.getId()))
                .exchange().returnResult().getStatus().value());

        assertThat(status).hasSize(THREADS);
        assertThat(status).filteredOn(s -> s == 201).hasSize(1);
        assertThat(status).filteredOn(s -> s == 409).hasSize(THREADS - 1);
        assertThat(appointmentRepository.countByStatusNot(AppointmentStatus.CANCELLED)).isEqualTo(1);
        assertThat(appointmentRepository.count()).isEqualTo(1);
    }

    @RepeatedTest(value = REPETICOES, name = "rodada {currentRepetition} de {totalRepetitions}")
    @DisplayName("RN04: 10 POSTs simultâneos em horários que se sobrepõem parcialmente -> só 1 é aceito")
    void criacoesSimultaneasSobrepostas() throws Exception {
        // 09:30, 09:35, ..., 10:15: todos se sobrepõem entre si (60 min cada, diferença máxima de 45 min).
        List<Integer> status = disparar(i -> client.post().uri("/appointments")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"clientName":"Cliente %d","clientContact":"c%d@email.com","serviceId":%d,"startAt":"%s"}"""
                        .formatted(i, i, corte.getId(), LocalDateTime.of(2027, 3, 10, 9, 30).plusMinutes(5L * i)
                                .toString()))
                .exchange().returnResult().getStatus().value());

        assertThat(status).filteredOn(s -> s == 201).hasSize(1);
        assertThat(status).filteredOn(s -> s == 409).hasSize(THREADS - 1);
        assertThat(appointmentRepository.countByStatusNot(AppointmentStatus.CANCELLED)).isEqualTo(1);
    }

    @RepeatedTest(value = REPETICOES, name = "rodada {currentRepetition} de {totalRepetitions}")
    @DisplayName("10 POSTs simultâneos em horários distintos e sem sobreposição -> todos aceitos")
    void criacoesSimultaneasSemConflito() throws Exception {
        // 08:00, 09:00, ..., 17:00: 10 horários de 60 min que só encostam.
        List<Integer> status = disparar(i -> client.post().uri("/appointments")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"clientName":"Cliente %d","clientContact":"c%d@email.com","serviceId":%d,"startAt":"%s"}"""
                        .formatted(i, i, corte.getId(), LocalDateTime.of(2027, 3, 10, 8 + i, 0).toString()))
                .exchange().returnResult().getStatus().value());

        assertThat(status).containsOnly(201);
        assertThat(appointmentRepository.countByStatusNot(AppointmentStatus.CANCELLED)).isEqualTo(THREADS);
    }

    @RepeatedTest(value = REPETICOES, name = "rodada {currentRepetition} de {totalRepetitions}")
    @DisplayName("RN05: 10 cancelamentos simultâneos do mesmo agendamento -> exatamente 1x200 e 9x409")
    void cancelamentosSimultaneos() throws Exception {
        Appointment a = massa.confirmado(corte, "Ana", LocalDateTime.of(2027, 3, 10, 10, 0));

        List<Integer> status = disparar(i -> client.patch().uri("/appointments/{id}/cancel", a.getId())
                .exchange().returnResult().getStatus().value());

        assertThat(status).filteredOn(s -> s == 200).hasSize(1);
        assertThat(status).filteredOn(s -> s == 409).hasSize(THREADS - 1);
        assertThat(appointmentRepository.findById(a.getId()).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.CANCELLED);
    }

    @FunctionalInterface
    private interface Requisicao {
        int executar(int indice) throws Exception;
    }

    /** Prepara {@value #THREADS} threads, solta todas ao mesmo tempo e devolve o status HTTP de cada uma. */
    private List<Integer> disparar(Requisicao requisicao) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch prontas = new CountDownLatch(THREADS);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<Integer>> futuros = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                int indice = i;
                Callable<Integer> tarefa = () -> {
                    prontas.countDown();
                    largada.await();
                    return requisicao.executar(indice);
                };
                futuros.add(pool.submit(tarefa));
            }
            assertThat(prontas.await(10, TimeUnit.SECONDS)).as("threads prontas").isTrue();
            largada.countDown();

            List<Integer> status = new ArrayList<>();
            for (Future<Integer> f : futuros) {
                status.add(f.get(30, TimeUnit.SECONDS));
            }
            return status;
        } finally {
            pool.shutdownNow();
        }
    }
}
