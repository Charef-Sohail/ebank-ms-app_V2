package com.enset.ebankbot.telegram;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public final class CreditConversation {

    // Brouillon d'une demande de crédit
    record Draft(
            String amount,
            int months,
            Instant expires
    ) {}

    // Interface pour le dépôt via MCP
    @FunctionalInterface
    interface Deposit {

        String send(
                long user,
                long messageId,
                String amount,
                int months
        );
    }

    // Conversations indépendantes pour chaque utilisateur
    private final Map<Long, Draft> drafts = new HashMap<>();

    public synchronized String handle(
            long user,
            String text,
            Instant now
    ) {

        Draft draft = drafts.get(user);

        // Nettoyage des conversations expirées
        drafts.values().removeIf(
                value -> !now.isBefore(value.expires())
        );

        // Nouvelle demande de crédit
        if (text.equalsIgnoreCase("/credit")) {

            drafts.put(
                    user,
                    new Draft(
                            null,
                            0,
                            now.plusSeconds(300)
                    )
            );

            return """
                    🏦 Nouvelle demande de crédit

                    Quel montant souhaitez-vous emprunter en MAD ?

                    Exemple : 50000

                    Envoyez /annuler pour abandonner.
                    """;
        }

        // Annulation de la demande
        if (text.equalsIgnoreCase("/annuler")) {

            drafts.remove(user);

            return """
                    ❌ Demande annulée.

                    Aucun dépôt effectué.
                    """;
        }

        // Vérification de l'expiration
        if (draft != null && !now.isBefore(draft.expires())) {

            return """
                    ⏳ Session expirée.

                    Recommencez avec /credit.
                    """;
        }

        // Aucune demande en cours
        if (draft == null) {

            return text.equalsIgnoreCase("/confirmer")
                    ? "Aucune demande en cours."
                    : null;
        }

        // Étape 1 : récupération du montant
        if (draft.amount() == null) {

            String value = text.trim().replace(',', '.');

            if (!value.matches("[0-9]{1,17}([.][0-9]{1,2})?")
                    || new BigDecimal(value).signum() <= 0) {

                return """
                        ⚠️ Montant invalide.

                        Veuillez saisir un montant positif.

                        Exemple : 5000 ou 5000,50

                        Envoyez /annuler pour abandonner.
                        """;
            }

            drafts.put(
                    user,
                    new Draft(
                            value,
                            0,
                            draft.expires()
                    )
            );

            return """
                    📅 Quelle durée de remboursement souhaitez-vous en mois ?

                    Exemple : 36

                    Envoyez /annuler pour abandonner.
                    """;
        }

        // Étape 2 : récupération de la durée
        if (draft.months() == 0) {

            if (!text.matches("[1-9][0-9]{0,8}")) {

                return """
                        ⚠️ Durée invalide.

                        Veuillez saisir un nombre entier positif de mois.

                        Exemple : 36

                        Envoyez /annuler pour abandonner.
                        """;
            }

            draft = new Draft(
                    draft.amount(),
                    Integer.parseInt(text),
                    draft.expires()
            );

            drafts.put(user, draft);
        }

        // Étape 3 : récapitulatif avant confirmation
        return """
                📋 Récapitulatif de votre demande

                💰 Montant : %s MAD
                📅 Durée : %d mois
                📱 Canal : Telegram

                Aucun dépôt effectué pour le moment.

                ✅ /confirmer pour déposer votre demande

                ❌ /annuler pour abandonner

                🔄 /credit pour recommencer

                ⏳ La session expire après 5 minutes.
                """.formatted(
                draft.amount(),
                draft.months()
        );
    }

    // Étape 4 : confirmation et dépôt via MCP
    synchronized String confirm(
            long user,
            long messageId,
            Instant now,
            Deposit deposit
    ) {

        Draft draft = drafts.get(user);

        // Vérification de l'existence du brouillon
        if (draft == null) {

            return """
                    Aucune demande en cours.

                    Envoyez /credit pour commencer.
                    """;
        }

        // Vérification de l'expiration
        if (!now.isBefore(draft.expires())) {

            drafts.remove(user);

            return """
                    ⏳ Session expirée.

                    Recommencez avec /credit.
                    """;
        }

        // Vérification des données obligatoires
        if (messageId <= 0
                || draft.amount() == null
                || draft.months() <= 0) {

            return """
                    ⚠️ Complète la demande avant de confirmer.
                    """;
        }

        // Protection contre les doubles confirmations
        drafts.remove(user);

        try {

            // Appel du client MCP
            String reference = deposit.send(
                    user,
                    messageId,
                    draft.amount(),
                    draft.months()
            );

            return """
                    ✅ Demande enregistrée avec succès !

                    📋 Référence : %s

                    💰 Montant : %s MAD

                    📅 Durée : %d mois

                    📱 Canal : Telegram

                    🟠 Statut : En attente

                    Votre demande est désormais disponible
                    dans votre espace E-Bank.
                    """.formatted(
                    reference,
                    draft.amount(),
                    draft.months()
            );

        } catch (RuntimeException e) {

            return """
                    ⚠️ Impossible de vérifier le dépôt.

                    Vérifiez votre association Telegram
                    et consultez Mes demandes dans Angular
                    avant de réessayer.
                    """;
        }
    }
}
