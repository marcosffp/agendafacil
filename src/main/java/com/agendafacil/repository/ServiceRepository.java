package com.agendafacil.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.agendafacil.domain.Service;

public interface ServiceRepository extends JpaRepository<Service, Long> {
}
