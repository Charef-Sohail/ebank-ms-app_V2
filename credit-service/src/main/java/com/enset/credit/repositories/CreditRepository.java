package com.enset.credit.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.enset.credit.entities.Credit;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;

public interface CreditRepository extends JpaRepository<Credit, UUID> {
    List<Credit> findByClientOrderByDeposeLeDesc(String client);
    Optional<Credit> findByReferenceAndClient(UUID reference, String client);
    List<Credit> findAllByOrderByDeposeLeDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Credit> findByReference(UUID reference);
}