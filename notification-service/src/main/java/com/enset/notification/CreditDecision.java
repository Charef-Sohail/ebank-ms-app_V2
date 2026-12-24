package com.enset.notification;

import java.time.Instant;
import java.util.UUID;
import java.math.BigDecimal;
import java.util.Set;

public record CreditDecision(UUID eventId, String eventType, UUID reference, String client,
                             BigDecimal montant, int dureeMois, String canal, String statut,
                             String motif, Instant occurredAt) {
    boolean validFor(String key) {
        return eventId != null && "CREDIT_DECIDED".equals(eventType)
                && reference != null && reference.toString().equals(key)
                && client != null && !client.isBlank() && client.length() <= 255
                && statut != null && Set.of("ACCEPTEE", "REFUSEE").contains(statut)
                && motif != null && !motif.isBlank() && motif.length() <= 1000
                && occurredAt != null;
    }
}
