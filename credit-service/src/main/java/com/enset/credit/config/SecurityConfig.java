package com.enset.credit.config;

import java.util.*;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authorization.AuthorizationDecision;

@Configuration
class SecurityConfig {
    @Bean
    SecurityFilterChain chain(
            HttpSecurity http,
            @Value("${TELEGRAM_LINK_SECRET:}") String secret
    ) throws Exception {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String,Object> realm = jwt.getClaimAsMap("realm_access");
            if (realm == null || !(realm.get("roles") instanceof List<?> roles)) return List.of();
            return roles.stream().filter(r -> "CLIENT".equals(r) || "CONSEILLER".equals(r))
                    .<org.springframework.security.core.GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
        });
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/internal/telegram/link"
                        )
                        .access((auth, ctx) -> new AuthorizationDecision(
                                secret.length() >= 32 &&
                                        secret.equals(
                                                ctx.getRequest().getHeader("X-Bot-Secret")
                                        )
                        ))
                        .requestMatchers("/mcp", "/mcp/**")
                        .access((auth, ctx) -> new AuthorizationDecision(
                                secret.length() >= 32 &&
                                        secret.equals(
                                                ctx.getRequest().getHeader("X-Bot-Secret")
                                        )
                        ))
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers("/credits/conseiller/**").hasRole("CONSEILLER")
                        .requestMatchers("/credits", "/credits/moi", "/credits/moi/**").hasRole("CLIENT")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter)))
                .build();
    }
}