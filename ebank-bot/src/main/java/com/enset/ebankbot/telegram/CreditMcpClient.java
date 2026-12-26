package com.enset.ebankbot.telegram;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;

import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

public class CreditMcpClient {

    private final String secret;

    public CreditMcpClient(String secret) {
        this.secret = secret;
    }

    public String submit(
            long telegramId,
            long messageId,
            String montant,
            int dureeMois
    ) {

        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException(
                    "Secret MCP non configuré"
            );
        }

        var transport = HttpClientStreamableHttpTransport
                .builder("http://127.0.0.1:8059")
                .requestBuilder(
                        HttpRequest.newBuilder()
                                .header("X-Bot-Secret", secret)
                )
                .build();

        var client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(15))
                .build();

        try {

            client.initialize();

            var request = new McpSchema.CallToolRequest(
                    "submitTelegramCredit",
                    Map.of(
                            "telegramId", telegramId,
                            "messageId", messageId,
                            "montant", montant,
                            "dureeMois", dureeMois
                    )
            );

            var result = client.callTool(request);

            if (Boolean.TRUE.equals(result.isError())) {
                throw new IllegalStateException(
                        "Le dépôt MCP a échoué"
                );
            }

            for (var content : result.content()) {

                if (content instanceof McpSchema.TextContent text) {

                    String reference = text.text()
                            .trim()
                            .replace("\"", "");

                    return UUID.fromString(reference).toString();
                }
            }

            throw new IllegalStateException(
                    "Référence de crédit introuvable"
            );

        } finally {
            client.closeGracefully();
        }
    }

    public String status(long telegramId, String reference) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("Secret MCP non configuré");
        }
        var transport = HttpClientStreamableHttpTransport
                .builder("http://127.0.0.1:8059")
                .requestBuilder(HttpRequest.newBuilder().header("X-Bot-Secret", secret))
                .build();
        var client = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(15)).build();
        try {
            client.initialize();
            var result = client.callTool(new McpSchema.CallToolRequest(
                    "getMyCreditStatus",
                    Map.of("telegramId", telegramId, "reference", reference)));
            if (!Boolean.TRUE.equals(result.isError())) {
                for (var content : result.content()) {
                    if (content instanceof McpSchema.TextContent text) {
                        return text.text().trim().replace("\"", "");
                    }
                }
            }
            throw new IllegalStateException("Statut indisponible");
        } finally {
            client.closeGracefully();
        }
    }
}
