package com.enset.ebankbot;

import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import java.net.http.HttpRequest;
import org.springframework.ai.mcp.customizer.McpClientCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class McpSecretConfig {
    @Bean
    McpClientCustomizer<HttpClientStreamableHttpTransport.Builder> mcpSecret(
            @Value("${TELEGRAM_LINK_SECRET:}") String secret) {
        return (name, builder) -> builder.requestBuilder(
                HttpRequest.newBuilder().header("X-Bot-Secret", secret));
    }
}
