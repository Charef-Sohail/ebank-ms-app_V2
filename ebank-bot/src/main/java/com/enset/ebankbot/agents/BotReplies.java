package com.enset.ebankbot.agents;

import org.springframework.stereotype.Component;
import java.util.function.Consumer;

@Component
public class BotReplies {
    private final EbankAiAgent agent;

    public BotReplies(EbankAiAgent agent) {
        this.agent = agent;
    }

    public void answer(String text, String conversation, Consumer<String> send) {
        if (text == null || text.isBlank()) return;
        String result;
        try {
            result = agent.chat(text, conversation);
            if (result == null || result.isBlank()) result = "Aucune réponse disponible.";
        } catch (RuntimeException e) {
            result = "Service indisponible. Réessaie dans quelques instants.";
        }
        for (int start = 0; start < result.length();) {
            int end = Math.min(result.length(), start + 1900);
            if (Character.isHighSurrogate(result.charAt(end - 1)) && end < result.length()) end--;
            send.accept(result.substring(start, end));
            start = end;
        }
    }
}
