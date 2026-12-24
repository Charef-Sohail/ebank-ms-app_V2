package com.enset.notification;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="notifications", indexes=@Index(name="idx_client_date", columnList="client, decision_date"))
public class Notification {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(name="event_id", nullable=false, unique=true, updatable=false)
    private UUID eventId;
    @Column(nullable=false)
    private UUID reference;
    @Column(nullable=false)
    private String client;
    private String statut;
    @Column(length=1000)
    private String motif;
    @Column(name="decision_date", nullable=false)
    private Instant decisionDate;
    private boolean lue;

    protected Notification() {}

    Notification(CreditDecision event) {
        eventId = event.eventId();
        reference = event.reference();
        client = event.client();
        statut = event.statut();
        motif = event.motif();
        decisionDate = event.occurredAt();
    }

    void markRead() { lue = true; }

    public record Vue(UUID eventId, UUID reference, String statut, String message,
                      String motif, Instant decisionDate, boolean lue) {}

    Vue view() {
        String decision = "ACCEPTEE".equals(statut) ? "acceptée" : "refusée";
        return new Vue(eventId, reference, statut, "Votre demande de crédit a été " + decision + ".",
                motif, decisionDate, lue);
    }
}
