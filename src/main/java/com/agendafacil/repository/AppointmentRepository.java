package com.agendafacil.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    /**
     * Agendamentos ativos que se sobrepõem a [inicio, fim) - mesma regra de {@code Periodo.sobrepoe}.
     * Usada pelo componente ConsultaDeConflitos (disponibilidade e criação).
     */
    @Query("""
            select a from Appointment a
             where a.status <> :cancelado
               and a.startAt < :fim
               and a.endAt > :inicio
             order by a.startAt
            """)
    List<Appointment> findAtivosQueSobrepoem(@Param("inicio") LocalDateTime inicio,
                                             @Param("fim") LocalDateTime fim,
                                             @Param("cancelado") AppointmentStatus cancelado);

    long countByStatusNot(AppointmentStatus status);

    long countByStatus(AppointmentStatus status);

    /**
     * Busca pelo id com bloqueio pessimista ({@code SELECT ... FOR UPDATE}) até o fim da transação.
     * Usada pelo cancelamento para serializar cancelamentos simultâneos do mesmo agendamento.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Appointment> findParaAtualizarById(Long id);
}
