package com.enset.credit.telegram;

import jakarta.persistence.*;

@Entity
class TelegramLink {

    @Id
    Long telegramId;

    @Column(nullable = false, unique = true)
    String client;

    protected TelegramLink() {
    }

    TelegramLink(long telegramId, String client) {
        this.telegramId = telegramId;
        this.client = client;
    }
}