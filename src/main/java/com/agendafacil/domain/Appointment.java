package com.agendafacil.domain;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.agendafacil.agenda.Periodo;

/** Agendamento (RF02 a RF04). endAt é calculado: startAt + duração do serviço. */
@Entity
@Table(name = "appointments")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_name", nullable = false, length = 120)
    private String clientName;

    @Column(name = "client_contact", nullable = false, length = 120)
    private String clientContact;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private Service service;

    @Column(name = "service_id", insertable = false, updatable = false)
    private Long serviceId;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    protected Appointment() {
        // JPA
    }

    public Appointment(String clientName, String clientContact, Service service,
                       LocalDateTime startAt, AppointmentStatus status, LocalDateTime createdAt) {
        this.clientName = clientName;
        this.clientContact = clientContact;
        this.service = service;
        this.serviceId = service.getId();
        this.startAt = startAt;
        this.endAt = startAt.plusMinutes(service.getDurationMinutes());
        this.status = status;
        this.createdAt = createdAt;
    }

    public Periodo getPeriodo() {
        return new Periodo(startAt, endAt);
    }

    public void confirmar() {
        this.status = AppointmentStatus.CONFIRMED;
    }

    public void cancelar(LocalDateTime agora) {
        this.status = AppointmentStatus.CANCELLED;
        this.cancelledAt = agora;
    }

    public Long getId() { return id; }
    public String getClientName() { return clientName; }
    public String getClientContact() { return clientContact; }
    public Service getService() { return service; }
    public Long getServiceId() { return serviceId; }
    public LocalDateTime getStartAt() { return startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public AppointmentStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
}
