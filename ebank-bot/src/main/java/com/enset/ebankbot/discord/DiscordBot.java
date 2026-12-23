package com.enset.ebankbot.discord;

import com.enset.ebankbot.agents.BotReplies;
import jakarta.annotation.PreDestroy;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.GatewayIntent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class DiscordBot extends ListenerAdapter {
    private final BotReplies replies;
    private final ExecutorService queue = Executors.newSingleThreadExecutor();
    private final JDA client;

    public DiscordBot(BotReplies replies, @Value("${DISCORD_BOT_TOKEN:}") String token) {
        this.replies = replies;
        client = token.isBlank() ? null : JDABuilder.createDefault(token)
                .enableIntents(GatewayIntent.MESSAGE_CONTENT)
                .addEventListeners(this).build();
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot() || event.isWebhookMessage()) return;
        String text = event.getMessage().getContentRaw().strip();
        if (event.isFromGuild() && !text.startsWith("!bank ")) return;
        String id = "discord:" + event.getChannel().getId() + ":" + event.getAuthor().getId();
        queue.execute(() -> replies.answer(text.replaceFirst("^!bank ", ""), id,
                part -> event.getChannel().sendMessage(part).setAllowedMentions(Set.of()).queue()));
    }

    @PreDestroy
    public void stop() {
        queue.shutdownNow();
        if (client != null) client.shutdown();
    }
}
