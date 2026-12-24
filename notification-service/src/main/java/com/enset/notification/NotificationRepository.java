package com.enset.notification;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    boolean existsByEventId(UUID eventId);
    Optional<Notification> findByEventIdAndClient(UUID eventId, String client);
    List<Notification> findByClientOrderByDecisionDateDescIdDesc(String client);
    long countByClientAndLueFalse(String client);
}
