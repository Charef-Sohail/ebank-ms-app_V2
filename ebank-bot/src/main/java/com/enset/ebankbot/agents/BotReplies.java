package com.enset.ebankbot.agents;

import java.util.function.Consumer;
import org.springframework.stereotype.Component;

@Component
public class BotReplies {
    public void answer(String text, String conversation, Consumer<String> send) {
        send.accept("La consultation des clients et des comptes est réservée aux conseillers, "
                + "dans l'application web. Envoyez /help pour les commandes disponibles.");
    }
}
