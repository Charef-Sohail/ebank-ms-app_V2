package com.enset.ebankservice.feign;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class InternalFeignConfig {
    @Bean
    RequestInterceptor internalSecret(@Value("${TELEGRAM_LINK_SECRET:}") String secret) {
        return request -> request.header("X-Bot-Secret", secret);
    }
}
