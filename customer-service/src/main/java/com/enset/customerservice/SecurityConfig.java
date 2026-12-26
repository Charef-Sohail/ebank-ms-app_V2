package com.enset.customerservice;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {
    @Bean
    SecurityFilterChain chain(HttpSecurity http, @Value("${TELEGRAM_LINK_SECRET:}") String secret) throws Exception {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
            if (realm != null && realm.get("roles") instanceof List<?> roles && roles.contains("CONSEILLER")) {
                return List.<GrantedAuthority>of(new SimpleGrantedAuthority("ROLE_CONSEILLER"));
            }
            return List.<GrantedAuthority>of();
        });
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR,
                                jakarta.servlet.DispatcherType.ASYNC).permitAll()
                        .requestMatchers("/mcp", "/mcp/**").access((auth, ctx) -> new AuthorizationDecision(
                                internal(secret, ctx.getRequest().getHeader("X-Bot-Secret"))))
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/customers/*")
                        .access((auth, ctx) -> new AuthorizationDecision(
                                internal(secret, ctx.getRequest().getHeader("X-Bot-Secret"))
                                        || auth.get().getAuthorities().stream()
                                        .anyMatch(r -> "ROLE_CONSEILLER".equals(r.getAuthority()))))
                        .requestMatchers("/customers", "/customers/**").hasRole("CONSEILLER")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter)))
                .build();
    }

    private static boolean internal(String secret, String header) {
        return secret.length() >= 32 && secret.equals(header);
    }
}
