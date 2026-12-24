package com.enset.credit.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.util.UUID;

@Entity
public class TelegramReceipt {

    @Id
    String confirmation;

    @Column(nullable = false)
    public UUID reference;

    protected TelegramReceipt() {
    }

    public TelegramReceipt(String confirmation, UUID reference) {
        this.confirmation = confirmation;
        this.reference = reference;
    }
}
