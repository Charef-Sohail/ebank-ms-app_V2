package com.enset.credit.events;

import com.enset.credit.entities.Credit;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreditEvent(

        UUID eventId,

        CreditEventType eventType,

        UUID reference,

        String client,

        BigDecimal montant,

        int dureeMois,

        Credit.Canal canal,

        Credit.Statut statut,

        String motif,

        Instant occurredAt

) {

    public static CreditEvent created(Credit credit) {

        Credit.Vue vue = credit.vue();

        return new CreditEvent(
                UUID.randomUUID(),
                CreditEventType.CREDIT_CREATED,
                vue.reference(),
                vue.client(),
                vue.montant(),
                vue.dureeMois(),
                vue.canal(),
                vue.statut(),
                null,
                vue.deposeLe()
        );
    }

    public static CreditEvent decided(Credit credit) {

        Credit.Vue vue = credit.vue();

        return new CreditEvent(
                UUID.randomUUID(),
                CreditEventType.CREDIT_DECIDED,
                vue.reference(),
                vue.client(),
                vue.montant(),
                vue.dureeMois(),
                vue.canal(),
                vue.statut(),
                vue.motif(),
                vue.traiteLe()
        );
    }
}