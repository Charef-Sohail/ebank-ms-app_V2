package com.enset.credit.repositories;

import com.enset.credit.entities.CreditOutbox;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CreditOutboxRepository
        extends JpaRepository<CreditOutbox, Long> {

    List<CreditOutbox> findTop50ByOrderByIdAsc();

    boolean existsByEventId(UUID eventId);
}