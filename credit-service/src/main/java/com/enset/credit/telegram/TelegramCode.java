package com.enset.credit.telegram;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.HexFormat;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import static java.nio.charset.StandardCharsets.UTF_8;

@Entity
class TelegramCode {

    @Id
    String client;

    @Column(nullable = false, unique = true, length = 64)
    String empreinte;

    @Column(nullable = false)
    Instant expiration;

    protected TelegramCode() {
    }

    TelegramCode(String client, String code, Instant expiration) {
        this.client = client;
        this.empreinte = hash(code);
        this.expiration = expiration;
    }

    static String hash(String code) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");

            return HexFormat.of()
                    .formatHex(digest.digest(code.getBytes(UTF_8)));

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}