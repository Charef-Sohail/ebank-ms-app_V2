package com.enset.credit.telegram;

import com.enset.credit.entities.Credit;
import com.enset.credit.entities.TelegramReceipt;
import jakarta.persistence.*;
import com.enset.credit.services.CreditEventService;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
public class TelegramDepositService {

    @PersistenceContext
    private EntityManager em;

    private final CreditEventService creditEventService;

    public TelegramDepositService(
            CreditEventService creditEventService
    ) {
        this.creditEventService = creditEventService;
    }

    @Transactional
    public String deposit(
            long telegramId,
            long messageId,
            String montant,
            int mois
    ) {

        // Validation des paramètres
        if (telegramId <= 0
                || messageId <= 0
                || montant == null
                || !montant.matches("[0-9]{1,17}([.][0-9]{1,2})?")) {

            throw new IllegalArgumentException(
                    "Données invalides"
            );
        }

        // Recherche du client associé
        var link = em.find(
                TelegramLink.class,
                telegramId,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (link == null) {
            throw new IllegalStateException(
                    "Compte non associé"
            );
        }

        // Identification unique de la confirmation
        String key = telegramId + ":" + messageId;

        // Protection contre les doublons
        var receipt = em.find(
                TelegramReceipt.class,
                key
        );

        if (receipt != null) {
            return receipt.reference.toString();
        }

        // Création de la demande
        var credit = Credit.deposer(
                link.client,
                new BigDecimal(montant),
                mois,
                Credit.Canal.TELEGRAM
        );

        em.persist(credit);
        creditEventService.creditCreated(credit);

        UUID ref = credit.vue().reference();

        // Enregistrement de la confirmation
        em.persist(
                new TelegramReceipt(key, ref)
        );

        return ref.toString();
    }
}