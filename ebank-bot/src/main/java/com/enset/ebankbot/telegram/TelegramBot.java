package com.enset.ebankbot.telegram;

import com.enset.ebankbot.agents.BotReplies;
import jakarta.annotation.PreDestroy;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import java.util.Map;
import java.util.concurrent.*;

@Component
public class TelegramBot {
    private final BotReplies replies;
    private final RestClient api;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private long offset;

    @Value("${TELEGRAM_LINK_SECRET:}")
    private String secret = "";

    @org.springframework.beans.factory.annotation.Autowired
    public TelegramBot(BotReplies replies, @Value("${TELEGRAM_BOT_TOKEN:}") String token) {
        this(replies, token, RestClient.builder());
    }

    TelegramBot(BotReplies replies, String token, RestClient.Builder builder) {
        this.replies = replies;
        api = token.isBlank() ? null : builder.baseUrl("https://api.telegram.org/bot" + token).build();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (api != null) worker.scheduleWithFixedDelay(this::poll, 0, 2, TimeUnit.SECONDS);
    }

    void poll() {
        try {
            JsonNode response = api.get().uri("/getUpdates?timeout=20&offset={offset}", offset)
                    .retrieve().body(JsonNode.class);
            if (response == null || !response.path("ok").asBoolean()) return;
            for (JsonNode update : response.path("result")) {
                offset = update.path("update_id").asLong() + 1;
                receive(update.path("message"));
            }
        } catch (RuntimeException ex) {
            // Exceptions may contain the token in the Telegram URL.
            LoggerFactory.getLogger(getClass()).warn("Telegram indisponible. Vérifier le jeton et le mode polling.");
        }
    }

    void receive(JsonNode message) {

        if (!"private".equals(
                message.path("chat").path("type").asString(""))
                || !message.has("text")
                || message.path("from").path("is_bot")
                .asBoolean(false)) {
            return;
        }

        long chat = message.path("chat")
                .path("id")
                .asLong();

        long user = message.path("from")
                .path("id")
                .asLong();

        if (user <= 0 || user != chat) {
            return;
        }

        String text = message.path("text")
                .asString()
                .strip();

        // Commande d'association Telegram
        if (text.regionMatches(true, 0, "/link", 0, 5)) {

            String result = link(user, text);

            api.post()
                    .uri("/sendMessage")
                    .body(Map.of(
                            "chat_id", chat,
                            "text", result
                    ))
                    .retrieve()
                    .toBodilessEntity();

            return;
        }

        // Conversation normale avec Gemini
        String id = "telegram:" + chat + ":" + user;

        replies.answer(text, id, part ->
                api.post()
                        .uri("/sendMessage")
                        .body(Map.of(
                                "chat_id", chat,
                                "text", part
                        ))
                        .retrieve()
                        .toBodilessEntity()
        );
    }

    private String link(long user, String text) {

        if (!text.matches("/link [a-f0-9]{32}")) {
            return "Utilise /link CODE";
        }

        if (secret.length() < 32) {
            return "Association non configurée.";
        }

        try {

            RestClient.create()
                    .post()
                    .uri("http://127.0.0.1:8059/internal/telegram/link")
                    .header("X-Bot-Secret", secret)
                    .body(Map.of(
                            "telegramId", user,
                            "code", text.substring(6)
                    ))
                    .retrieve()
                    .toBodilessEntity();

            return "Compte E-Bank associé.";

        } catch (
                org.springframework.web.client.HttpClientErrorException e
        ) {

            return switch (e.getStatusCode().value()) {

                case 400 ->
                        "Code invalide ou expiré.";

                case 409 ->
                        "Un des comptes est déjà associé.";

                default ->
                        "Association indisponible.";
            };

        } catch (
                org.springframework.web.client.RestClientException e
        ) {

            return "Service crédit indisponible.";
        }
    }

    @PreDestroy
    public void stop() { worker.shutdownNow(); }
}
