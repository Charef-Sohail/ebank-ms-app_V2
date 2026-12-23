package com.enset.ebankbot;

import com.enset.ebankbot.agents.BotReplies;
import com.enset.ebankbot.agents.EbankAiAgent;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EbankBotApplicationTests {
    @Test void splitLongRepliesWithoutSplittingEmoji() {
        var agent = mock(EbankAiAgent.class);
        String text = "a".repeat(1899) + "🌍" + "b".repeat(2000);
        when(agent.chat("test", "discord:1:2")).thenReturn(text);
        var chunks = new ArrayList<String>();
        new BotReplies(agent).answer("test", "discord:1:2", chunks::add);
        assertEquals(text, String.join("", chunks));
        assertTrue(chunks.stream().allMatch(s -> s.length() <= 1900
                && !Character.isHighSurrogate(s.charAt(s.length()-1))));
    }
}
