package com.enset.credit.entities;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Entity
public class Credit {
    public enum Statut { EN_ATTENTE, ACCEPTEE, REFUSEE }
    public enum Canal { ANGULAR, TELEGRAM }

    @Id UUID reference;
    @Version Long version;
    @Column(nullable=false) String client;
    @Column(nullable=false, precision=19, scale=2) BigDecimal montant;
    int dureeMois;
    @Enumerated(EnumType.STRING) Canal canal;
    @Enumerated(EnumType.STRING)
    public Statut statut;
    public Instant deposeLe;
    public Instant traiteLe;
    @Column(length=1000) String motif;
    String conseiller;

    protected Credit() {}

    public static Credit deposer(String client, BigDecimal montant, int mois, Canal canal) {
        if (client == null || client.isBlank() || canal == null || montant == null || montant.signum() <= 0
                || montant.scale() > 2 || montant.precision() - (long)montant.scale() > 17 || mois < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Demande invalide");
        }
        Credit c = new Credit();
        c.reference = UUID.randomUUID();
        c.client = client;
        c.montant = montant;
        c.dureeMois = mois;
        c.canal = canal;
        c.statut = Statut.EN_ATTENTE;
        c.deposeLe = Instant.now();
        return c;
    }

    public void decider(Statut decision, String motif, String conseiller) {
        if (statut != Statut.EN_ATTENTE)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Décision déjà enregistrée");
        if (decision == null || decision == Statut.EN_ATTENTE || motif == null || motif.isBlank()
                || motif.length() > 1000 || conseiller == null || conseiller.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Décision ou motif invalide");
        statut = decision;
        this.motif = motif.strip();
        this.conseiller = conseiller;
        traiteLe = Instant.now();
    }

    public record Vue(UUID reference, String client, BigDecimal montant, int dureeMois, Canal canal,
                      Statut statut, Instant deposeLe, Instant traiteLe, String motif) {}
    public Vue vue() {
        return new Vue(reference, client, montant, dureeMois, canal, statut, deposeLe, traiteLe, motif);
    }
}
