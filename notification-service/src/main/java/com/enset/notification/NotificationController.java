package com.enset.notification;

import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/notifications/moi")
public class NotificationController {
    private final NotificationRepository repository;

    public NotificationController(NotificationRepository repository) {
        this.repository = repository;
    }

    private String client(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return jwt.getSubject();
    }

    @GetMapping
    public List<Notification.Vue> list(@AuthenticationPrincipal Jwt jwt) {
        return repository.findByClientOrderByDecisionDateDescIdDesc(client(jwt))
                .stream().map(Notification::view).toList();
    }

    @GetMapping("/non-lues")
    public Map<String,Long> unread(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("count", repository.countByClientAndLueFalse(client(jwt)));
    }

    @PatchMapping("/{eventId}/lue")
    @Transactional
    public Notification.Vue read(@AuthenticationPrincipal Jwt jwt, @PathVariable("eventId") UUID eventId) {
        Notification row = repository.findByEventIdAndClient(eventId, client(jwt))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        row.markRead();
        return row.view();
    }
}
