package com.enset.credit.telegram;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class TelegramCodeController {

    private final EntityManager em;

    public TelegramCodeController(EntityManager em) {
        this.em = em;
    }

    public record CodeResponse(
            String code,
            Instant expiration
    ) {}

    @PostMapping("/credits/moi/telegram/code")
    @Transactional
    public ResponseEntity<CodeResponse> generate(
            @AuthenticationPrincipal Jwt jwt
    ) {

        if (jwt == null
                || jwt.getSubject() == null
                || jwt.getSubject().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED
            );
        }

        String code = UUID.randomUUID()
                .toString()
                .replace("-", "");

        Instant expiration = Instant.now()
                .plusSeconds(300);

        em.merge(
                new TelegramCode(
                        jwt.getSubject(),
                        code,
                        expiration
                )
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new CodeResponse(code, expiration));
    }
}