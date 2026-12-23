package com.enset.ebankbot.telegram;

import com.enset.ebankbot.agents.BotReplies;
import com.enset.ebankbot.agents.EbankAiAgent;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class TelegramBotTest {
    @Test void handlesPrivateMessagesAndAdvancesOffset() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var agent = mock(EbankAiAgent.class);
        when(agent.chat("clients", "telegram:42:42")).thenReturn("Trois clients");
        var bot = new TelegramBot(new BotReplies(agent), "test", builder);
        String base = "https://api.telegram.org/bottest/";
        server.expect(requestTo(base + "getUpdates?timeout=20&offset=0"))
                .andRespond(withSuccess("""
                    {"ok":true,"result":[
                    {"update_id":7,"message":{"chat":{"id":42,"type":"private"},"from":{"id":42},"text":"clients"}},
                    {"update_id":8,"message":{"chat":{"id":35,"type":"group"},"text":"ignore"}}
                    ]}
                    """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(base + "sendMessage"))
                .andExpect(content().json("{\"chat_id\":42,\"text\":\"Trois clients\"}"))
                .andRespond(withSuccess());
        server.expect(requestTo(base + "getUpdates?timeout=20&offset=9"))
                .andRespond(withSuccess("{\"ok\":true,\"result\":[]}", MediaType.APPLICATION_JSON));
        bot.poll();
        bot.poll();
        server.verify();
        verify(agent).chat("clients","telegram:42:42");
        verifyNoMoreInteractions(agent);
        bot.stop();
    }
}
