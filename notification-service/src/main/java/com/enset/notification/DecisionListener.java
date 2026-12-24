package com.enset.notification;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.databind.json.JsonMapper;

@Component
public class DecisionListener {
    private static final Logger log = LoggerFactory.getLogger(DecisionListener.class);
    private final NotificationRepository repository;
    private final JsonMapper mapper;

    public DecisionListener(NotificationRepository repository, JsonMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Bean
    static DefaultErrorHandler kafkaErrors() {
        return new DefaultErrorHandler(new FixedBackOff(3000L, FixedBackOff.UNLIMITED_ATTEMPTS));
    }

    @KafkaListener(topics = "${ebank.kafka.topics.decided}")
    public void receive(ConsumerRecord<String, String> record) {
        CreditDecision event;
        try {
            event = mapper.readValue(record.value(), CreditDecision.class);
        } catch (RuntimeException malformed) {
            reject(record);
            return;
        }
        if (event == null || !event.validFor(record.key())) {
            reject(record);
            return;
        }
        if (repository.existsByEventId(event.eventId())) {
            log.info("Rejeu ignoré eventId={}", event.eventId());
            return;
        }
        // saveAndFlush owns its transaction. A concurrent insert can win the unique constraint.
        try {
            repository.saveAndFlush(new Notification(event));
            log.info("Notification enregistrée eventId={}", event.eventId());
        } catch (DataIntegrityViolationException conflict) {
            if (!repository.existsByEventId(event.eventId())) throw conflict;
        }
    }

    private void reject(ConsumerRecord<?, ?> record) {
        log.warn("Événement invalide ignoré topic={} partition={} offset={}",
                record.topic(), record.partition(), record.offset());
    }
}
