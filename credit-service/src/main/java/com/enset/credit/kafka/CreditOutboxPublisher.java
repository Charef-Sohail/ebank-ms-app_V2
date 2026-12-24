package com.enset.credit.kafka;

import com.enset.credit.entities.CreditOutbox;
import com.enset.credit.repositories.CreditOutboxRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(
        name = "ebank.kafka.outbox.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class CreditOutboxPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(CreditOutboxPublisher.class);

    private final CreditOutboxRepository outboxRepository;

    private final KafkaTemplate<String, String> kafkaTemplate;

    public CreditOutboxPublisher(
            CreditOutboxRepository outboxRepository,
            KafkaTemplate<String, String> kafkaTemplate
    ) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(
            fixedDelayString = "${ebank.kafka.outbox.delay:3000}"
    )
    public void publishPendingEvents() {

        List<CreditOutbox> events =
                outboxRepository.findTop50ByOrderByIdAsc();

        if (events.isEmpty()) {
            return;
        }

        log.info(
                "Found {} pending Kafka events",
                events.size()
        );

        for (CreditOutbox event : events) {

            try {

                // Publication dans Kafka
                var result = kafkaTemplate.send(
                        event.getTopic(),
                        event.getEventKey(),
                        event.getPayload()
                ).get(35, TimeUnit.SECONDS);

                // Suppression après acquittement Kafka
                outboxRepository.deleteById(
                        event.getId()
                );

                log.info(
                        "Kafka event published | eventId={} | topic={} | key={} | partition={} | offset={}",
                        event.getEventId(),
                        event.getTopic(),
                        event.getEventKey(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset()
                );

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                log.warn(
                        "Kafka publication interrupted"
                );

                return;

            } catch (Exception e) {

                log.error(
                        "Kafka publication failed | eventId={} | topic={} | retry scheduled",
                        event.getEventId(),
                        event.getTopic(),
                        e
                );

                // L'événement reste dans la base
                // Une nouvelle tentative aura lieu plus tard
                return;
            }
        }
    }
}