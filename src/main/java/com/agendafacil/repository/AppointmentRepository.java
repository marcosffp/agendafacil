package com.agendafacil.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.agendafacil.domain.Appointment;
import com.agendafacil.domain.AppointmentStatus;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    /**
     * Agendamentos ativos que se sobrepõem a [inicio, fim) - mesma regra de {@code Periodo.sobrepoe}.
     * Será usada pelo componente ConsultaDeConflitos (M3).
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
}
