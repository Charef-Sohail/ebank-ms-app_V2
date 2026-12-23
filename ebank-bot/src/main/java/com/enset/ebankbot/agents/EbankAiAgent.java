package com.enset.ebankbot.agents;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

@Service
public class EbankAiAgent {
    private static final Set<String> READ_TOOLS = Set.of(
            "getAllCustomers", "getCustomerById", "getAllBankAccounts", "getBankAccountById");
    private final ChatClient chatClient;
    private final ToolCallbackProvider readers;
    private final JsonMapper mapper;
    private final boolean demo;

    public EbankAiAgent(ChatClient.Builder builder, ChatMemory memory, ToolCallbackProvider tools,
                        JsonMapper mapper, @Value("${spring.ai.google.genai.api-key}") String key) {
        this.mapper = mapper;
        demo = key.isBlank() || key.equals("local-demo");
        readers = () -> Arrays.stream(tools.getToolCallbacks())
                .filter(t -> READ_TOOLS.contains(t.getToolDefinition().name()))
                .toArray(ToolCallback[]::new);
        chatClient = builder.defaultSystem("""
                Assistant de démonstration E-Bank. Réponds en français, exclusivement sur les clients
                et les comptes fictifs. Interroge les outils pour toute information bancaire.
                Les soldes sont en MAD. Ne fabrique jamais de données. Tu ne peux rien modifier.
                """)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(memory).build())
                .defaultTools(readers).build();
    }

    public String mode() {
        return demo ? "MCP" : "Gemini";
    }

    private ChatClient.ChatClientRequestSpec prompt(String query, String id) {
        return chatClient.prompt().user(query)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, id));
    }

    public String chat(String query, String id) {
        return demo ? lookup(query) : prompt(query, id).call().content();
    }

    public Flux<String> chatStream(String query, String id) {
        if (!demo) return prompt(query, id).stream().content();
        return Mono.fromCallable(() -> lookup(query)).subscribeOn(Schedulers.boundedElastic()).flux();
    }

    // Deterministic read-only commands for workshops without a model key.
    private String lookup(String query) {
        String q = query.toLowerCase(Locale.ROOT);
        boolean accounts = q.contains("compte") || q.contains("solde");
        if (!accounts && !q.contains("client")) {
            return "Mode MCP sans clé. Essaie « Liste les clients », « Liste les comptes » ou « Solde total ».";
        }
        String name = accounts ? "getAllBankAccounts" : "getAllCustomers";
        ToolCallback tool = Arrays.stream(readers.getToolCallbacks())
                .filter(t -> name.equals(t.getToolDefinition().name())).findFirst()
                .orElseThrow(() -> new IllegalStateException("Outil MCP indisponible"));
        JsonNode rows = mapper.readTree(tool.call("{}"));
        // Spring AI can wrap the payload in a list of MCP TextContent blocks.
        if (rows.isArray() && rows.size() == 1) {
            JsonNode item = rows.get(0);
            if (item.isString()) rows = mapper.readTree(item.asString());
            else if (item.has("text")) rows = mapper.readTree(item.path("text").asString());
        }
        if (!rows.isArray() || (!rows.isEmpty() && !rows.get(0).has("id"))) throw new IllegalStateException("Réponse MCP inattendue");
        if (q.contains("solde")) {
            double total = StreamSupport.stream(rows.spliterator(), false)
                    .mapToDouble(row -> row.path("balance").asDouble()).sum();
            return String.format(Locale.FRANCE, "Solde cumulé des %d comptes : %,.2f MAD", rows.size(), total);
        }
        return rows.size() + (accounts ? " comptes" : " clients") + "\n" +
                StreamSupport.stream(rows.spliterator(), false).map(r -> accounts
                        ? "• " + r.path("id").asString() + " · Client " + r.path("customerId").asString()
                            + " · " + r.path("balance").asString() + " MAD"
                        : "• " + r.path("id").asString() + " · " + r.path("name").asString()
                            + " · " + r.path("email").asString()).collect(Collectors.joining("\n"));
    }
}
