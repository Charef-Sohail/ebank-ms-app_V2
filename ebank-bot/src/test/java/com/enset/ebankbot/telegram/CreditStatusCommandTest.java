package com.enset.ebankbot.telegram;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CreditStatusCommandTest {
    private static final String REF = "66ef1a68-3fcc-45f1-ac53-c82205c195cd";

    private String reply(String result) {
        return CreditStatusCommand.reply(1, "/statut " + REF, (user, ref) -> result);
    }

    @Test
    void rejectsMalformedReferenceWithoutCall() {
        String answer = CreditStatusCommand.reply(1, "/statut abc", (u, r) -> fail("appel inattendu"));
        assertTrue(answer.contains("Format"));
    }

    @Test
    void formatsEveryAnswer() {
        assertTrue(reply("NON_ASSOCIE").contains("/link"));
        assertEquals("Demande introuvable.", reply("INTROUVABLE"));
        assertTrue(reply("EN_ATTENTE;").contains("En attente"));
        assertTrue(reply("ACCEPTEE;2026-12-26T10:00:00Z").contains("Acceptée"));
        assertTrue(reply("REFUSEE;2026-12-26T10:00:00Z").contains("Refusée"));
    }

    @Test
    void reportsUnavailableService() {
        String answer = CreditStatusCommand.reply(1, "/statut " + REF, (u, r) -> {
            throw new IllegalStateException();
        });
        assertTrue(answer.contains("Impossible"));
    }
}
