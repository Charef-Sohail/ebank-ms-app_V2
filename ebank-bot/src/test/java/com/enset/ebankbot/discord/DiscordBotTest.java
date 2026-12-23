package com.enset.ebankbot.discord;

import com.enset.ebankbot.agents.BotReplies;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;

class DiscordBotTest {
    @Test void filtersGuildMessagesAndIsolatesConversation() {
        var replies = mock(BotReplies.class);
        var bot = new DiscordBot(replies, "");
        try {
            var event = mock(MessageReceivedEvent.class, RETURNS_DEEP_STUBS);
            when(event.isFromGuild()).thenReturn(true);
            when(event.getChannel().getId()).thenReturn("5");
            when(event.getAuthor().getId()).thenReturn("42");
            when(event.getMessage().getContentRaw()).thenReturn("bonjour", "!bank clients");
            bot.onMessageReceived(event);
            bot.onMessageReceived(event);
            verify(replies, timeout(2000)).answer(eq("clients"), eq("discord:5:42"), any());
            verifyNoMoreInteractions(replies);
        } finally {
            bot.stop();
        }
    }
}
