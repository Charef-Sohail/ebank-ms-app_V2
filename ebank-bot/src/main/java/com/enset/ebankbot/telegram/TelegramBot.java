package com.enset.ebankbot.telegram;

import com.enset.ebankbot.agents.BotReplies;
import jakarta.annotation.PreDestroy;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.*;

@Component
public class TelegramBot {

    private final BotReplies replies;

    private final RestClient api;

    private final CreditConversation creditConversation =
            new CreditConversation();

    private final ScheduledExecutorService worker =
            Executors.newSingleThreadScheduledExecutor();

    private long offset;

    @Value("${TELEGRAM_LINK_SECRET:}")
    private String secret = "";

    @Autowired
    public TelegramBot(
            BotReplies replies,
            @Value("${TELEGRAM_BOT_TOKEN:}") String token
    ) {
        this(replies, token, RestClient.builder());
    }

    TelegramBot(
            BotReplies replies,
            String token,
            RestClient.Builder builder
    ) {

        this.replies = replies;

        this.api = token.isBlank()
                ? null
                : builder.baseUrl(
                "https://api.telegram.org/bot" + token
        ).build();
    }

    // Démarrage du bot Telegram
    @EventListener(ApplicationReadyEvent.class)
    public void start() {

        if (api != null) {

            worker.scheduleWithFixedDelay(
                    this::poll,
                    0,
                    2,
                    TimeUnit.SECONDS
            );

            LoggerFactory.getLogger(getClass())
                    .info("Telegram Bot démarré.");

        } else {

            LoggerFactory.getLogger(getClass())
                    .warn("Telegram Bot désactivé : token absent.");
        }
    }

    // Récupération des nouveaux messages
    void poll() {

        try {

            JsonNode response = api.get()
                    .uri(
                            "/getUpdates?timeout=20&offset={offset}",
                            offset
                    )
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null
                    || !response.path("ok").asBoolean()) {
                return;
            }

            for (JsonNode update : response.path("result")) {

                offset = update.path("update_id").asLong() + 1;

                receive(update.path("message"));
            }

        } catch (RuntimeException ex) {

            LoggerFactory.getLogger(getClass())
                    .warn(
                            "Telegram indisponible. Vérifier le token et le polling."
                    );
        }
    }

    // Traitement des messages reçus
    void receive(JsonNode message) {

        // Accepter uniquement les messages privés
        if (!"private".equals(
                message.path("chat")
                        .path("type")
                        .asString("")
        )
                || !message.has("text")
                || message.path("from")
                .path("is_bot")
                .asBoolean(false)) {

            return;
        }

        long chat = message.path("chat")
                .path("id")
                .asLong();

        long user = message.path("from")
                .path("id")
                .asLong();

        long messageId = message.path("message_id")
                .asLong();

        if (user <= 0 || user != chat) {
            return;
        }

        String text = message.path("text")
                .asString()
                .strip();

        // 1. Menu d'accueil et aide
        if (text.equalsIgnoreCase("/start")
                || text.equalsIgnoreCase("/help")) {

            sendMessage(chat, """
                    🏦 Bienvenue sur E-Bank !

                    Je suis votre assistant bancaire.

                    📋 Commandes disponibles :

                    🔗 /link CODE
                    Associer votre compte E-Bank.

                    💰 /credit
                    Déposer une demande de crédit.

                    ✅ /confirmer
                    Confirmer votre demande.

                    ❌ /annuler
                    Annuler votre demande en cours.

                    🔎 /statut REFERENCE
                    Consulter le statut d'une demande.

                    ❓ /help
                    Afficher les commandes disponibles.

                    Vous pouvez également me poser
                    des questions concernant E-Bank.
                    """);

            return;
        }

        // 2. Association du compte Telegram
        if (text.regionMatches(true, 0, "/link", 0, 5)) {

            String result = link(user, text);

            sendMessage(chat, result);

            return;
        }

        // Suivi en lecture seule : avant le brouillon et Gemini
        if (CreditStatusCommand.matches(text)) {
            sendMessage(chat, CreditStatusCommand.reply(
                    user, text, new CreditMcpClient(secret)::status));
            return;
        }

        // 3. Confirmation explicite du dépôt via MCP
        if (text.equalsIgnoreCase("/confirmer")) {

            CreditMcpClient creditMcpClient =
                    new CreditMcpClient(secret);

            String result = creditConversation.confirm(
                    user,
                    messageId,
                    Instant.now(),
                    creditMcpClient::submit
            );

            sendMessage(chat, result);

            return;
        }

        // 4. Gestion de la conversation de crédit
        String creditResponse = creditConversation.handle(
                user,
                text,
                Instant.now()
        );

        if (creditResponse != null) {

            sendMessage(chat, creditResponse);

            return;
        }

        // 5. Conversation normale avec Gemini
        String conversationId = "telegram:" + chat + ":" + user;

        replies.answer(
                text,
                conversationId,
                part -> sendMessage(chat, part)
        );
    }

    // Envoi d'un message Telegram
    private void sendMessage(long chat, String text) {

        api.post()
                .uri("/sendMessage")
                .body(
                        Map.of(
                                "chat_id", chat,
                                "text", text
                        )
                )
                .retrieve()
                .toBodilessEntity();
    }

    // Association Telegram avec Credit Service
    private String link(long user, String text) {

        if (!text.matches("/link [a-f0-9]{32}")) {

            return """
                    ⚠️ Format incorrect.

                    Utilisez /link CODE

                    Générez votre code depuis votre espace
                    E-Bank dans Crédits → Telegram.
                    """;
        }

        if (secret.length() < 32) {

            return "⚠️ Association non configurée.";
        }

        try {

            RestClient.create()
                    .post()
                    .uri(
                            "http://127.0.0.1:8059/internal/telegram/link"
                    )
                    .header("X-Bot-Secret", secret)
                    .body(
                            Map.of(
                                    "telegramId", user,
                                    "code", text.substring(6)
                            )
                    )
                    .retrieve()
                    .toBodilessEntity();

            return """
                    ✅ Compte E-Bank associé avec succès !

                    Vous pouvez désormais déposer une
                    demande de crédit avec /credit.
                    """;

        } catch (HttpClientErrorException e) {

            return switch (e.getStatusCode().value()) {

                case 400 ->
                        """
                        ⚠️ Code invalide ou expiré.

                        Générez un nouveau code depuis Angular.
                        """;

                case 409 ->
                        """
                        ⚠️ Un des comptes est déjà associé.
                        """;

                default ->
                        "⚠️ Association indisponible." + e.getStatusCode().value();
            };

        } catch (RestClientException e) {

            return """
                    ⚠️ Service crédit indisponible.

                    Veuillez réessayer ultérieurement.
                    """;
        }
    }

    // Arrêt du bot
    @PreDestroy
    public void stop() {

        worker.shutdownNow();
    }
}