package com.enset.credit.telegram;

import jakarta.persistence.*;
import java.time.Instant;

import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
public class TelegramLinkController {

    @PersistenceContext
    private EntityManager em;

    public record LinkRequest(
            long telegramId,
            String code
    ) {}

    @Transactional
    @PostMapping("/internal/telegram/link")
    public ResponseEntity<Void> link(
            @RequestBody LinkRequest req
    ) {

        // Vérification des données
        if (req.telegramId() <= 0
                || req.code() == null
                || !req.code().matches("[a-f0-9]{32}")) {

            return ResponseEntity.badRequest().build();
        }

        // Recherche du code avec verrouillage
        var codes = em.createQuery(
                        """
                        select c from TelegramCode c
                        where c.empreinte = :hash
                        """,
                        TelegramCode.class
                )
                .setParameter("hash", TelegramCode.hash(req.code()))
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();

        if (codes.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        var code = codes.get(0);

        // Consommation unique du code
        em.remove(code);

        // Vérification de l'expiration
        if (!code.expiration.isAfter(Instant.now())) {
            return ResponseEntity.badRequest().build();
        }

        // Vérification des associations existantes
        var existing = em.createQuery(
                        """
                        select l from TelegramLink l
                        where l.telegramId = :id
                        or l.client = :client
                        """,
                        TelegramLink.class
                )
                .setParameter("id", req.telegramId())
                .setParameter("client", code.client)
                .getResultList();

        if (!existing.isEmpty()) {
            return ResponseEntity.status(409).build();
        }

        // Enregistrement de l'association
        em.persist(
                new TelegramLink(
                        req.telegramId(),
                        code.client
                )
        );

        return ResponseEntity.noContent().build();
    }
}