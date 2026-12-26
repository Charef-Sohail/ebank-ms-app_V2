package com.enset.credit.telegram;

import com.enset.credit.repositories.CreditRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TelegramStatusService {

    @PersistenceContext
    private EntityManager em;

    private final CreditRepository repository;

    public TelegramStatusService(CreditRepository repository) {
        this.repository = repository;
    }

    /** NON_ASSOCIE, INTROUVABLE, ou "STATUT;dateTraitement" (date vide si en attente). */
    @Transactional(readOnly = true)
    public String status(long telegramId, String reference) {
        var link = em.find(TelegramLink.class, telegramId);
        if (link == null) return "NON_ASSOCIE";
        return repository.findByReferenceAndClient(UUID.fromString(reference), link.client)
                .map(c -> c.statut + ";" + (c.traiteLe == null ? "" : c.traiteLe))
                .orElse("INTROUVABLE");
    }
}
